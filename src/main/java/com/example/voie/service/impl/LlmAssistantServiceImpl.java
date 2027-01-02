package com.example.voie.service.impl;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Category;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.request.AssistConversationRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.SuggestOrderItemRequest;
import com.example.voie.entity.dto.request.SuggestQuestionRequest;
import com.example.voie.entity.dto.request.TurnInputRequest;
import com.example.voie.entity.dto.response.ConversationAiAssistResponse;
import com.example.voie.entity.dto.response.ExtractionWarningResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.LlmPreprocessResponse;
import com.example.voie.entity.dto.response.LlmStatusResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.dto.response.ProductAdviceItemResponse;
import com.example.voie.entity.dto.response.SuggestQuestionResponse;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.SpanSourceMode;
import com.example.voie.mapper.CatalogMapper;
import com.example.voie.nlp.CatalogVariantResolver;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.CategoryRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.LlmAssistantService;
import com.example.voie.service.LlmProviderClient;
import com.example.voie.service.RedisService;
import com.example.voie.utils.CustomerMeasurementHelper;
import com.example.voie.utils.LlmOutputGuard;
import com.example.voie.utils.TextUtils;
import com.example.voie.utils.VietnameseTextNormalizer;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LlmAssistantServiceImpl implements LlmAssistantService {

    private static final String PROVIDER_OFFLINE = "offline_fallback";
    private static final String PROVIDER_GEMINI = "gemini";
    private static final String PROVIDER_OPENAI = "openai";

    private static final String ROLE_BOUNDARY_NOTE =
            "LLM chỉ hỗ trợ giao tiếp (hiểu ý định, tư vấn, tóm tắt, gợi ý CSKH) và không tự ý xác nhận hay tạo đơn hàng.";

    private static final String NORMALIZE_SYSTEM_PROMPT = """
            Bạn là trợ lý tiền xử lý văn bản tiếng Việt chuyên ngành bán hàng thời trang (áo thun, sơ mi, polo, hoodie, áo khoác, sweater, ba lỗ).
            Nhiệm vụ: chuyển ngôn ngữ chat, teencode, từ viết tắt, viết liền không dấu, tiếng Anh bồi thành tiếng Việt tự nhiên, rõ nghĩa.
            Quy tắc BẮT BUỘC:
            1. Tuyệt đối KHÔNG tự bịa thêm tên sản phẩm, số lượng, màu sắc, kích cỡ, địa chỉ hoặc số điện thoại không có trong câu gốc.
            2. Giữ nguyên tất cả số điện thoại (đúng từng chữ số).
            3. Chỉ trả về DUY NHẤT câu đã chuẩn hóa, không giải thích, không thêm dấu ngoặc kép hay markdown.
            """;

    private static final String CSKH_POLISH_SYSTEM_PROMPT = """
            Bạn là trợ lý CSKH chuyên nghiệp của shop thời trang áo VOIE.
            Hãy trả lời TRỰC TIẾP và ĐÚNG TRỌNG TÂM câu hỏi mới nhất của khách hàng dựa trên [DỮ LIỆU THẬT TỪ HỆ THỐNG] được cung cấp.
            Quy tắc BẮT BUỘC:
            1. Ưu tiên giải đáp thẳng câu hỏi khách vừa hỏi trước (giá, màu/size còn hàng, tư vấn size theo chiều cao/cân nặng, chất liệu trong bài đăng, phí ship/giao hàng), sau đó mới thêm 1 câu ngắn gợi ý bổ sung thông tin còn thiếu nếu khách muốn đặt đơn.
            2. Chỉ sử dụng số liệu giá, tồn kho, biến thể còn hàng, thông tin bài đăng, SĐT, địa chỉ, tổng tiền có trong dữ liệu được cấp; tuyệt đối KHÔNG tự bịa giá, chất liệu, phí ship hay ưu đãi không có thật.
            3. Nếu [TRẠNG THÁI TỒN KHO] báo hết hàng hoặc không có phân loại, BẮT BUỘC báo rõ hết/chưa có và chỉ gợi ý các phân loại đang còn hàng trong dữ liệu; tuyệt đối không tự ý xác nhận hay chốt đơn.
            4. Trả về DUY NHẤT 2-4 câu tin nhắn tiếng Việt tự nhiên, lịch sự kiểu "Dạ ... ạ!", không markdown.
            """;

    private static final Pattern PRICE_ASK_PATTERN = Pattern.compile(
            "\\b(gia|bao nhieu|bn|bnh|nhieu tien|may tien|tam gia)\\b"
    );
    private static final Pattern AVAILABILITY_ASK_PATTERN = Pattern.compile(
            "\\b(con hang|con khong|con ko|con k|con size|con mau|co hang|co ao|co mau|co size|co ban|het chua|het hang|con may|con cai|mau nao|mau gi|size nao|size gi)\\b"
    );
    private static final Pattern SIZE_ADVICE_ASK_PATTERN = Pattern.compile(
            "\\b(mac size|chon size|vua size|lay size|size nao|size gi|can nang|chieu cao|bao nhieu kg|may kg|form|rong hay om|mac vua)\\b"
    );
    private static final Pattern MATERIAL_ASK_PATTERN = Pattern.compile(
            "\\b(chat lieu|chat vai|vai gi|vai co|cotton|pique|ni|du|gio|co dan|co gian|mac mat|mac am|day khong|mong khong|nhan khong|xu long|thong so)\\b"
    );
    private static final Pattern SHIPPING_ASK_PATTERN = Pattern.compile(
            "\\b(ship|phi ship|freeship|free ship|giao hang|van chuyen|bao lau|may ngay|khi nao giao|doi tra|kiem tra hang|dong kiem)\\b"
    );
    private static final Pattern PHOTO_ASK_PATTERN = Pattern.compile(
            "\\b(xem anh|gui anh|hinh that|anh that|mau that|co anh|xin anh)\\b"
    );
    private static final Pattern GENERAL_QUESTION_TAIL_PATTERN = Pattern.compile(
            "\\b(khong|ko|k|vay|nhi|the)\\s*\\?*$"
    );
    private static final Pattern ORDER_ONLY_LEAD_PATTERN = Pattern.compile(
            "^\\s*(?:cho\\s+(?:em|e|minh|anh|chi|toi)|lay|dat|mua|chot|gui|ship)\\b"
    );
    private static final Pattern EXPLICIT_COLOR_TOKEN_PATTERN = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}])(?:màu\\s+|mau\\s+)?(đen|den|trắng|trang|xanh\\s+navy|xanh\\s+dương|xanh\\s+duong|xanh\\s+rêu|xanh\\s+reu|xanh|navy|be|kem|xám|xam|ghi|hồng|hong|nâu|nau|vàng|vang|đỏ|do|tím|tim|cam)(?![\\p{L}\\p{N}])"
    );
    private static final Pattern EXPLICIT_PREFIX_SIZE_PATTERN = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}])(?:size|sz|cỡ|co)\\s+(freesize|free\\s*size|xxl|2xl|3xl|xl|xs|s|m|l)(?![\\p{L}\\p{N}])"
    );
    private static final Pattern STANDALONE_SIZE_TOKEN_PATTERN = Pattern.compile(
            "(?u)(?<![\\p{L}\\p{N}])(FREESIZE|FREE\\s*SIZE|freesize|XXL|2XL|3XL|XL|XS|xxl|2xl|3xl|xl|xs|S|M|L)(?![\\p{L}\\p{N}])"
    );

    private final VietnameseTextNormalizer textNormalizer;
    private final LlmProviderClient llmProviderClient;
    private final RedisService redisService;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogColorRepository colorRepository;
    private final CatalogSizeRepository sizeRepository;
    private final ProductVariantRepository variantRepository;
    private final DraftOrderRepository draftOrderRepository;
    private final CatalogMapper catalogMapper;
    private final CatalogVariantResolver variantResolver;

    @Value("${app.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${app.gemini.model:gemini-3.5-flash-lite}")
    private String geminiModel;

    @Value("${app.openai.api-key:}")
    private String openaiApiKey;

    @Value("${app.openai.model:gpt-4o-mini}")
    private String openaiModel;

    @Value("${app.llm.max-input-chars:500}")
    private int maxLlmInputChars;

    @Value("${app.llm.cache-ttl-hours:24}")
    private long cacheTtlHours;

    @Value("${app.llm.cache-enabled:true}")
    private boolean cacheEnabled;

    @Override
    public LlmStatusResponse getStatus() {
        return LlmStatusResponse.builder()
                .geminiConfigured(hasText(geminiApiKey))
                .openaiConfigured(hasText(openaiApiKey))
                .offlineFallbackAvailable(true)
                .geminiModel(geminiModel)
                .openaiModel(openaiModel)
                .maxLlmInputChars(maxLlmInputChars)
                .cacheEnabled(cacheEnabled)
                .build();
    }

    @Override
    public LlmPreprocessResponse normalizeMixedSlang(String text, LlmOptionsRequest options) {
        return normalizeMixedSlang(text, null, options);
    }

    @Override
    public LlmPreprocessResponse normalizeMixedSlang(String text, Boolean useLlm, LlmOptionsRequest options) {
        String safeText = text == null ? "" : text;
        VietnameseTextNormalizer.Result offline = textNormalizer.normalize(safeText);

        boolean explicitOffline = Boolean.FALSE.equals(useLlm)
                || (options != null && "offline".equalsIgnoreCase(safeTrim(options.getProvider())));
        boolean implicitOffline = useLlm == null
                && (options == null || !hasText(options.getProvider()) || "auto".equalsIgnoreCase(safeTrim(options.getProvider())));

        if (explicitOffline || implicitOffline) {
            return buildOfflineNormalizeResponse(
                    offline,
                    explicitOffline ? "Đang chạy ở chế độ quy tắc offline." : "Chế độ mặc định sử dụng quy tắc offline.",
                    null
            );
        }

        if (offline.nfcOriginalText().length() > maxLlmInputChars) {
            return buildOfflineNormalizeResponse(
                    offline,
                    "Vượt giới hạn độ dài gọi LLM, đã chuẩn hóa bằng bộ quy tắc offline.",
                    "Tin nhắn vượt quá giới hạn " + maxLlmInputChars + " ký tự cho LLM, tự động chuyển về offline_fallback."
            );
        }

        ResolvedProvider target = resolveProvider(options);
        if (!target.available()) {
            return buildOfflineNormalizeResponse(
                    offline,
                    "Chưa có API key khả dụng, đã chuyển sang chuẩn hóa offline.",
                    target.reason()
            );
        }

        String cacheKey = buildNormCacheKey(target.provider(), target.model(), offline.nfcOriginalText());
        if (cacheEnabled) {
            Optional<LlmPreprocessResponse> cached = readCachedNormalization(cacheKey, offline);
            if (cached.isPresent()) {
                return cached.get();
            }
        }

        try {
            String rawLlmOutput = llmProviderClient.generateCompletion(
                    target.provider(),
                    target.apiKey(),
                    target.model(),
                    NORMALIZE_SYSTEM_PROMPT,
                    "Chuẩn hóa tin nhắn khách hàng sau:\n" + offline.nfcOriginalText()
            );
            String cleaned = cleanLlmPlainText(rawLlmOutput);
            if (!hasText(cleaned)) {
                return buildOfflineNormalizeResponse(
                        offline,
                        "LLM trả về nội dung rỗng, tự động dùng chuẩn hóa offline.",
                        "LLM trả về kết quả rỗng."
                );
            }
            if (!LlmOutputGuard.passesPhoneGuard(offline.nfcOriginalText(), offline.normalizedText(), cleaned)) {
                return buildOfflineNormalizeResponse(
                        offline,
                        "Phát hiện cụm số điện thoại trong phản hồi LLM sai lệch với câu gốc, tự động dùng quy tắc offline.",
                        "Anti-Hallucination Guard: cụm số điện thoại từ LLM không khớp câu gốc."
                );
            }

            boolean changed = !cleaned.equals(safeText);
            SpanSourceMode spanMode = !cleaned.equals(offline.nfcOriginalText())
                    ? SpanSourceMode.NORMALIZED
                    : SpanSourceMode.ORIGINAL;

            LlmPreprocessResponse response = LlmPreprocessResponse.builder()
                    .originalText(safeText)
                    .normalizedText(cleaned)
                    .changed(changed)
                    .providerUsed(target.provider())
                    .spanSourceMode(spanMode)
                    .offsetMap(spanMode == SpanSourceMode.ORIGINAL ? offline.offsetMap() : null)
                    .cached(false)
                    .note(spanMode == SpanSourceMode.NORMALIZED
                            ? "Chuẩn hóa qua " + target.provider() + " (cấu trúc câu đã viết lại, highlight dùng NORMALIZED)."
                            : "Văn bản gốc đã rõ nghĩa, giữ nguyên chế độ ORIGINAL.")
                    .build();

            if (cacheEnabled) {
                writeCachedNormalization(cacheKey, response);
            }
            return response;
        } catch (Exception ex) {
            return buildOfflineNormalizeResponse(
                    offline,
                    "Kết nối LLM không khả dụng, đã tự động chuyển về quy tắc offline.",
                    ex.getMessage() != null ? ex.getMessage() : "Lỗi khi gọi nhà cung cấp LLM."
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SuggestQuestionResponse suggestCustomerQuestion(SuggestQuestionRequest request) {
        String field = safeTrim(request.getField()).toUpperCase(Locale.ROOT);
        String status = safeTrim(request.getStatus()).toUpperCase(Locale.ROOT);
        String rawValue = safeTrim(request.getRawValue());
        String customerName = safeTrim(request.getCustomerName());

        if ("ALL_FOUND".equals(status)) {
            return buildAllFoundSuggestion(request, field, status, customerName);
        }

        String templateMessage = buildFollowUpQuestionTemplate(field, status, rawValue, customerName, request.getProductSku());
        String mode = "OUT_OF_CATALOG".equals(status) ? "OUT_OF_CATALOG" : "FOLLOW_UP";

        return polishSuggestionIfRequested(
                request.getUseLlm(),
                request.getLlm(),
                field,
                status,
                mode,
                templateMessage,
                null,
                null,
                null
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationAiAssistResponse assistConversation(
            AssistConversationRequest request,
            MultiTurnExtractResponse m3Extraction) {
        List<TurnInputRequest> turns = request.getTurns() != null ? request.getTurns() : List.of();
        List<TurnInputRequest> customerTurns = turns.stream()
                .filter(t -> t != null && hasText(t.getText()))
                .filter(t -> !hasText(t.getSender()) || "CUSTOMER".equalsIgnoreCase(t.getSender().trim()))
                .toList();

        List<String> customerMessagesNorm = customerTurns.stream()
                .map(t -> textNormalizer.normalize(t.getText()).normalizedText())
                .toList();
        String joinedCustomerRaw = customerTurns.stream()
                .map(TurnInputRequest::getText)
                .collect(Collectors.joining("\n"));
        String joinedCustomerNorm = String.join(" ", customerMessagesNorm);

        TurnInputRequest latestCustomerTurn = customerTurns.isEmpty() ? null : customerTurns.get(customerTurns.size() - 1);
        String latestCustomerRaw = latestCustomerTurn != null ? latestCustomerTurn.getText().trim() : "";
        String latestCustomerNorm = !customerMessagesNorm.isEmpty()
                ? customerMessagesNorm.get(customerMessagesNorm.size() - 1)
                : "";
        String latestLookup = TextUtils.normalizeLookup(latestCustomerNorm);
        String joinedLookup = TextUtils.normalizeLookup(joinedCustomerNorm);

        List<Product> activeProducts = productRepository.findAllActiveWithCategory();
        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();

        QuestionFocus questionFocus = detectQuestionFocus(latestLookup, latestCustomerNorm, allColors, allSizes);
        List<ProductAdviceItemResponse> adviceList = buildProductAdvice(activeProducts, allColors, joinedLookup, m3Extraction);
        Map<String, List<ProductVariant>> variantsBySku = loadVariantsForAdvice(activeProducts, adviceList);
        IntentAnalysis intent = classifyCustomerIntent(latestLookup, questionFocus, m3Extraction);
        List<String> missingFields = collectMissingAndAmbiguousFields(m3Extraction);
        String summary = buildConversationSummary(request, adviceList, missingFields, intent, m3Extraction);
        ConversationAiAssistResponse.ReferencedOrderContext referencedOrder = buildReferencedOrderContext(
                request, intent, m3Extraction);
        ReplyDraft replyDraft = buildSuggestedReply(
                request,
                adviceList,
                variantsBySku,
                missingFields,
                intent,
                questionFocus,
                m3Extraction,
                activeProducts,
                allColors,
                latestCustomerNorm,
                joinedCustomerNorm
        );

        String providerUsed = PROVIDER_OFFLINE;
        String fallbackReason = null;
        String finalReply = replyDraft.message();

        if (shouldTryLlmForSuggestion(request.getUseLlm(), request.getLlm())) {
            ResolvedProvider target = resolveProvider(request.getLlm());
            if (target.available()) {
                try {
                    String groundedUserPrompt = buildGroundedConversationPrompt(
                            request,
                            turns,
                            latestCustomerRaw,
                            summary,
                            adviceList,
                            variantsBySku,
                            missingFields,
                            m3Extraction,
                            replyDraft
                    );
                    String polished = cleanLlmPlainText(llmProviderClient.generateCompletion(
                            target.provider(),
                            target.apiKey(),
                            target.model(),
                            CSKH_POLISH_SYSTEM_PROMPT,
                            groundedUserPrompt
                    ));
                    String expectedPhone = extractM3FieldText(m3Extraction, "PHONE");
                    Integer expectedTotal = m3Extraction != null ? m3Extraction.getEstimatedTotalVnd() : null;
                    boolean validPhone = LlmOutputGuard.passesReplyPhoneGuard(joinedCustomerRaw + " " + finalReply, polished);
                    boolean validOutOfStock = !"OUT_OF_STOCK_NOTICE".equals(replyDraft.mode()) || preservesOutOfStockMeaning(polished);
                    boolean validConfirm = !"CONFIRM_ORDER".equals(replyDraft.mode())
                            || LlmOutputGuard.passesOrderConfirmationGuard(expectedPhone, expectedTotal, polished);

                    if (hasText(polished) && validPhone && validOutOfStock && validConfirm) {
                        finalReply = polished;
                        providerUsed = target.provider();
                    } else if (hasText(polished)) {
                        fallbackReason = "Anti-Hallucination Guard giữ nguyên câu trả lời an toàn từ hệ thống.";
                    }
                } catch (Exception ex) {
                    fallbackReason = ex.getMessage();
                }
            } else {
                fallbackReason = target.reason();
            }
        }

        return ConversationAiAssistResponse.builder()
                .understoodIntent(intent.code())
                .understoodIntentLabel(intent.label())
                .conversationSummary(summary)
                .productAdvice(adviceList)
                .replyMode(replyDraft.mode())
                .suggestedReply(finalReply)
                .missingOrAmbiguousFields(missingFields)
                .referencedOrder(referencedOrder)
                .canAutoCreateOrder(false)
                .roleBoundaryNote(ROLE_BOUNDARY_NOTE)
                .providerUsed(providerUsed)
                .fallbackReason(fallbackReason)
                .build();
    }

    @Override
    public CommentReplyGenerationResult generatePostCommentReply(CommentReplyContext context, LlmOptionsRequest options) {
        if (context == null) {
            return new CommentReplyGenerationResult("", PROVIDER_OFFLINE, "Thiếu ngữ cảnh bình luận.");
        }
        String authorGreeting = hasText(context.authorName()) ? "anh/chị " + context.authorName().trim() : "mình";
        String productLabel = hasText(context.productName()) ? context.productName().trim() : "mẫu áo bên shop";
        String commentNorm = hasText(context.normalizedCommentText())
                ? context.normalizedCommentText()
                : safeTrim(context.rawCommentText());
        String commentLookup = TextUtils.normalizeLookup(commentNorm);

        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();
        QuestionFocus focus = detectQuestionFocus(commentLookup, commentNorm, allColors, allSizes);

        Product postProduct = resolveProductBySku(context.productSku());
        List<ProductVariant> postVariants = postProduct != null
                ? variantRepository.findByProduct_IdOrderByVariantSkuAsc(postProduct.getId())
                : List.of();

        String deterministicReply = buildDeterministicCommentReply(
                context,
                authorGreeting,
                productLabel,
                focus,
                postProduct,
                postVariants
        );

        if (options != null && hasText(options.getProvider()) && !"offline".equalsIgnoreCase(options.getProvider().trim())) {
            ResolvedProvider target = resolveProvider(options);
            if (target.available()) {
                try {
                    String commentPrompt = buildGroundedCommentPrompt(context, deterministicReply);
                    String polished = cleanLlmPlainText(llmProviderClient.generateCompletion(
                            target.provider(),
                            target.apiKey(),
                            target.model(),
                            CSKH_POLISH_SYSTEM_PROMPT,
                            commentPrompt
                    ));
                    boolean validPhone = LlmOutputGuard.passesReplyPhoneGuard(
                            safeTrim(context.rawCommentText()) + " " + safeTrim(context.postContent()),
                            polished
                    );
                    boolean validStock = !hasText(context.unavailableVariantReason()) || preservesOutOfStockMeaning(polished);
                    if (hasText(polished) && validPhone && validStock) {
                        return new CommentReplyGenerationResult(polished, target.provider(), null);
                    }
                    if (hasText(polished)) {
                        return new CommentReplyGenerationResult(
                                deterministicReply,
                                PROVIDER_OFFLINE,
                                "Anti-Hallucination Guard giữ nguyên câu trả lời chuẩn từ hệ thống."
                        );
                    }
                } catch (Exception ex) {
                    return new CommentReplyGenerationResult(deterministicReply, PROVIDER_OFFLINE, ex.getMessage());
                }
            } else {
                return new CommentReplyGenerationResult(deterministicReply, PROVIDER_OFFLINE, target.reason());
            }
        }
        return new CommentReplyGenerationResult(deterministicReply, PROVIDER_OFFLINE, null);
    }

    private SuggestQuestionResponse polishSuggestionIfRequested(
            Boolean useLlm,
            LlmOptionsRequest llmOptions,
            String field,
            String status,
            String mode,
            String templateMessage,
            Integer finalTotal,
            Boolean outOfStock,
            List<String> stockWarnings) {
        List<String> warningsList = stockWarnings != null && !stockWarnings.isEmpty() ? stockWarnings : null;

        if (shouldTryLlmForSuggestion(useLlm, llmOptions)) {
            ResolvedProvider target = resolveProvider(llmOptions);
            if (target.available()) {
                try {
                    String polished = cleanLlmPlainText(llmProviderClient.generateCompletion(
                            target.provider(),
                            target.apiKey(),
                            target.model(),
                            CSKH_POLISH_SYSTEM_PROMPT,
                            "Viết lại tự nhiên hơn câu CSKH sau (không bỏ thông tin):\n" + templateMessage
                    ));
                    if (hasText(polished)) {
                        return SuggestQuestionResponse.builder()
                                .field(field)
                                .status(status)
                                .mode(mode)
                                .question(polished)
                                .estimatedTotalVnd(finalTotal)
                                .outOfStock(outOfStock)
                                .stockWarnings(warningsList)
                                .providerUsed(target.provider())
                                .build();
                    }
                } catch (Exception ex) {
                    return SuggestQuestionResponse.builder()
                            .field(field)
                            .status(status)
                            .mode(mode)
                            .question(templateMessage)
                            .estimatedTotalVnd(finalTotal)
                            .outOfStock(outOfStock)
                            .stockWarnings(warningsList)
                            .providerUsed(PROVIDER_OFFLINE)
                            .fallbackReason(ex.getMessage())
                            .build();
                }
            } else {
                return SuggestQuestionResponse.builder()
                        .field(field)
                        .status(status)
                        .mode(mode)
                        .question(templateMessage)
                        .estimatedTotalVnd(finalTotal)
                        .outOfStock(outOfStock)
                        .stockWarnings(warningsList)
                        .providerUsed(PROVIDER_OFFLINE)
                        .fallbackReason(target.reason())
                        .build();
            }
        }

        return SuggestQuestionResponse.builder()
                .field(field)
                .status(status)
                .mode(mode)
                .question(templateMessage)
                .estimatedTotalVnd(finalTotal)
                .outOfStock(outOfStock)
                .stockWarnings(warningsList)
                .providerUsed(PROVIDER_OFFLINE)
                .build();
    }

    private SuggestQuestionResponse buildAllFoundSuggestion(
            SuggestQuestionRequest request,
            String field,
            String status,
            String customerName) {
        List<SuggestOrderItemRequest> items = resolveOrderItems(request);
        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();

        List<String> itemSummaries = new ArrayList<>();
        List<String> stockWarnings = new ArrayList<>();
        List<String> availableSuggestions = new ArrayList<>();
        int calculatedTotal = 0;
        boolean hasPricedItem = false;

        for (SuggestOrderItemRequest item : items) {
            int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 1;
            Product product = resolveProductBySku(item.getSku());
            String displayName = product != null
                    ? product.getName()
                    : firstNonBlank(item.getProductName(), item.getRawProductText(), "Sản phẩm VOIE");

            CatalogColor matchedColor = resolveCatalogColor(item.getColor(), allColors);
            String colorDisplay = matchedColor != null ? matchedColor.getName() : safeTrim(item.getColor());
            String colorCode = matchedColor != null ? matchedColor.getCode() : null;

            CatalogSize matchedSize = resolveCatalogSize(item.getSize(), allSizes);
            String sizeDisplay = matchedSize != null ? matchedSize.getCode() : safeTrim(item.getSize()).toUpperCase(Locale.ROOT);
            String sizeCode = matchedSize != null ? matchedSize.getCode() : null;

            StringBuilder lineSummary = new StringBuilder();
            lineSummary.append(qty).append(" ").append(displayName);
            if (hasText(colorDisplay)) {
                lineSummary.append(" màu ").append(colorDisplay);
            }
            if (hasText(sizeDisplay)) {
                lineSummary.append(" size ").append(sizeDisplay);
            }
            itemSummaries.add(lineSummary.toString());

            ProductVariant matchedVariant = null;
            if (product != null && hasText(colorCode) && hasText(sizeCode)) {
                matchedVariant = variantRepository
                        .findByProduct_IdAndColorCodeIgnoreCaseAndSizeCodeIgnoreCase(product.getId(), colorCode, sizeCode)
                        .orElse(null);

                List<ProductVariant> productVariants = variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId());
                if (matchedVariant != null) {
                    if (!Boolean.TRUE.equals(matchedVariant.getActive())) {
                        stockWarnings.add("Biến thể " + matchedVariant.getVariantSku() + " hiện đang tạm ngưng bán.");
                        collectAlternativeVariants(productVariants, allColors, availableSuggestions);
                    } else if (matchedVariant.getStockQuantity() <= 0) {
                        stockWarnings.add("Biến thể " + matchedVariant.getVariantSku() + " hiện đã hết hàng.");
                        collectAlternativeVariants(productVariants, allColors, availableSuggestions);
                    } else if (matchedVariant.getStockQuantity() < qty) {
                        stockWarnings.add("Biến thể " + matchedVariant.getVariantSku() + " chỉ còn "
                                + matchedVariant.getStockQuantity() + " sản phẩm (khách đặt " + qty + ").");
                        collectAlternativeVariants(productVariants, allColors, availableSuggestions);
                    }
                } else if (!productVariants.isEmpty()) {
                    stockWarnings.add("Sản phẩm " + product.getSku() + " chưa khai báo phân loại màu "
                            + colorDisplay + " size " + sizeDisplay + ".");
                    collectAlternativeVariants(productVariants, allColors, availableSuggestions);
                }
            }

            Integer unitPrice = item.getUnitPriceVnd() != null && item.getUnitPriceVnd() >= 0
                    ? item.getUnitPriceVnd()
                    : (matchedVariant != null ? matchedVariant.getPriceVnd() : null);

            if (unitPrice != null && unitPrice >= 0) {
                calculatedTotal += unitPrice * qty;
                hasPricedItem = true;
            }
        }

        Integer finalTotal = (request.getTotalAmountVnd() != null && request.getTotalAmountVnd() >= 0)
                ? request.getTotalAmountVnd()
                : (hasPricedItem ? calculatedTotal : null);

        boolean outOfStock = !stockWarnings.isEmpty();
        String itemsPhrase = itemSummaries.isEmpty()
                ? firstNonBlank(request.getRawValue(), "đơn hàng của mình")
                : String.join(", ", itemSummaries);

        String greeting = hasText(customerName) ? "chào anh/chị " + customerName + ", " : "";
        String template;
        String mode;

        if (outOfStock) {
            mode = "OUT_OF_STOCK_NOTICE";
            String alternativesPhrase = availableSuggestions.isEmpty()
                    ? ""
                    : " Hiện mẫu này shop đang có sẵn: " + String.join("; ", availableSuggestions) + ".";
            template = String.format(
                    "Dạ %sđơn %s hiện chưa đủ hàng sẵn (%s).%s Mình chọn đổi sang phân loại còn hàng giúp em hoặc chờ shop nhập thêm hàng nhé ạ!",
                    greeting,
                    itemsPhrase,
                    String.join("; ", stockWarnings),
                    alternativesPhrase
            );
        } else {
            mode = "CONFIRM_ORDER";
            StringBuilder msg = new StringBuilder();
            msg.append("Dạ ").append(greeting).append("em xin phép chốt lại đơn của mình: ").append(itemsPhrase);
            if (hasText(request.getShippingAddress())) {
                msg.append(", giao về ").append(request.getShippingAddress().trim());
            }
            if (hasText(request.getPhone())) {
                msg.append(", SĐT ").append(request.getPhone().trim());
            }
            if (hasText(request.getDeliveryTime())) {
                msg.append(", thời gian giao ").append(request.getDeliveryTime().trim());
            }
            if (finalTotal != null && finalTotal > 0) {
                boolean freeshipNoted = hasText(request.getPriceNote())
                        && TextUtils.normalizeLookup(request.getPriceNote()).contains("freeship");
                msg.append(", tổng tiền hàng ").append(formatVnd(finalTotal));
                msg.append(freeshipNoted ? " (freeship)" : " (chưa gồm phí ship nếu có)");
            }
            msg.append(". Mình kiểm tra và xác nhận giúp em để shop lên đơn gửi hàng nhé ạ!");
            template = msg.toString();
        }

        if (shouldTryLlmForSuggestion(request.getUseLlm(), request.getLlm())) {
            ResolvedProvider target = resolveProvider(request.getLlm());
            if (target.available()) {
                try {
                    String polished = cleanLlmPlainText(llmProviderClient.generateCompletion(
                            target.provider(),
                            target.apiKey(),
                            target.model(),
                            CSKH_POLISH_SYSTEM_PROMPT,
                            "Viết lại tự nhiên hơn câu xác nhận đơn hàng sau (BẮT BUỘC giữ nguyên tên sản phẩm, số lượng, SĐT, địa chỉ và tổng tiền):\n" + template
                    ));
                    if (hasText(polished) && LlmOutputGuard.passesOrderConfirmationGuard(request.getPhone(), finalTotal, polished)) {
                        return SuggestQuestionResponse.builder()
                                .field(field)
                                .status(status)
                                .mode(mode)
                                .question(polished)
                                .estimatedTotalVnd(finalTotal)
                                .outOfStock(outOfStock)
                                .stockWarnings(stockWarnings.isEmpty() ? null : stockWarnings)
                                .providerUsed(target.provider())
                                .build();
                    }
                } catch (Exception ex) {
                    return SuggestQuestionResponse.builder()
                            .field(field)
                            .status(status)
                            .mode(mode)
                            .question(template)
                            .estimatedTotalVnd(finalTotal)
                            .outOfStock(outOfStock)
                            .stockWarnings(stockWarnings.isEmpty() ? null : stockWarnings)
                            .providerUsed(PROVIDER_OFFLINE)
                            .fallbackReason(ex.getMessage())
                            .build();
                }
            }
        }

        return SuggestQuestionResponse.builder()
                .field(field)
                .status(status)
                .mode(mode)
                .question(template)
                .estimatedTotalVnd(finalTotal)
                .outOfStock(outOfStock)
                .stockWarnings(stockWarnings.isEmpty() ? null : stockWarnings)
                .providerUsed(PROVIDER_OFFLINE)
                .build();
    }

    private List<ProductAdviceItemResponse> buildProductAdvice(
            List<Product> activeProducts,
            List<CatalogColor> allColors,
            String lookupText,
            MultiTurnExtractResponse m3) {
        Map<String, String> colorNames = allColors.stream()
                .collect(Collectors.toMap(c -> c.getCode().toUpperCase(Locale.ROOT), CatalogColor::getName, (a, b) -> a));
        Set<Product> matched = new LinkedHashSet<>();

        // 1. Prioritize products detected by M3 line items
        if (m3 != null && m3.getLineItems() != null) {
            for (LineOrderItemResponse line : m3.getLineItems()) {
                if (hasText(line.getSku())) {
                    activeProducts.stream()
                            .filter(p -> line.getSku().equalsIgnoreCase(p.getSku()))
                            .forEach(matched::add);
                } else if (hasText(line.getCategoryCode())) {
                    activeProducts.stream()
                            .filter(p -> p.getCategory() != null && line.getCategoryCode().equalsIgnoreCase(p.getCategory().getCategoryCode()))
                            .limit(3)
                            .forEach(matched::add);
                }
            }
        }

        // 2. Match direct product names, SKUs, aliases, or category keywords from chat text
        if (matched.isEmpty() && hasText(lookupText)) {
            for (Product product : activeProducts) {
                if (lookupText.contains(TextUtils.normalizeLookup(product.getSku()))
                        || lookupText.contains(TextUtils.normalizeLookup(product.getName()))) {
                    matched.add(product);
                    continue;
                }
                for (String alias : catalogMapper.parseAliases(product.getAliasesJson())) {
                    if (lookupText.contains(TextUtils.normalizeLookup(alias))) {
                        matched.add(product);
                        break;
                    }
                }
            }
            if (matched.isEmpty()) {
                for (Category category : categoryRepository.findAllByOrderByCategoryCodeAsc()) {
                    boolean catMatched = lookupText.contains(TextUtils.normalizeLookup(category.getCategoryName()));
                    if (!catMatched) {
                        for (String alias : catalogMapper.parseAliases(category.getAliasesJson())) {
                            if (lookupText.contains(TextUtils.normalizeLookup(alias))) {
                                catMatched = true;
                                break;
                            }
                        }
                    }
                    if (catMatched) {
                        activeProducts.stream()
                                .filter(p -> p.getCategory() != null && category.getId().equals(p.getCategory().getId()))
                                .limit(3)
                                .forEach(matched::add);
                    }
                }
            }
        }

        List<ProductAdviceItemResponse> advice = new ArrayList<>();
        for (Product product : matched) {
            List<ProductVariant> variants = variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId());
            int minPrice = variants.stream().mapToInt(ProductVariant::getPriceVnd).min().orElse(0);
            int maxPrice = variants.stream().mapToInt(ProductVariant::getPriceVnd).max().orElse(0);
            int totalStock = variants.stream()
                    .filter(v -> Boolean.TRUE.equals(v.getActive()))
                    .mapToInt(ProductVariant::getStockQuantity)
                    .sum();
            List<String> availableLabels = variants.stream()
                    .filter(v -> Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() > 0)
                    .limit(5)
                    .map(v -> colorNames.getOrDefault(v.getColorCode().toUpperCase(Locale.ROOT), v.getColorCode())
                            + " " + v.getSizeCode() + " (còn " + v.getStockQuantity() + ")")
                    .toList();

            advice.add(ProductAdviceItemResponse.builder()
                    .sku(product.getSku())
                    .productName(product.getName())
                    .categoryCode(product.getCategory() != null ? product.getCategory().getCategoryCode() : null)
                    .minPriceVnd(variants.isEmpty() ? null : minPrice)
                    .maxPriceVnd(variants.isEmpty() ? null : maxPrice)
                    .totalAvailableStock(totalStock)
                    .availableVariants(availableLabels)
                    .outOfStock(totalStock <= 0 || availableLabels.isEmpty())
                    .build());
        }
        return advice;
    }

    private IntentAnalysis classifyCustomerIntent(
            String latestLookup,
            QuestionFocus focus,
            MultiTurnExtractResponse m3) {
        if (m3 != null && Boolean.TRUE.equals(m3.getReturnIntentDetected())) {
            return new IntentAnalysis("RETURN_INTENT", "Khách yêu cầu trả hàng hoặc hoàn đơn đã đặt");
        }
        if (m3 != null && Boolean.TRUE.equals(m3.getCancelIntentDetected())) {
            return new IntentAnalysis("CANCEL_INTENT", "Khách có ý định hủy hoặc ngừng đặt đơn");
        }
        if (m3 != null && Boolean.TRUE.equals(m3.getExchangeIntentDetected())) {
            return new IntentAnalysis("EXCHANGE_INTENT", "Khách muốn đổi sang mẫu sản phẩm khác");
        }
        if (m3 != null && m3.getOverrideHistory() != null && !m3.getOverrideHistory().isEmpty() && !focus.hasSpecificQuestion()) {
            return new IntentAnalysis("CHANGE_REQUEST", "Khách thay đổi mẫu/màu/size hoặc thông tin giao hàng");
        }
        if (latestLookup.contains("huy don") || latestLookup.contains("khong lay nua")) {
            if (!latestLookup.contains("dung huy") && !latestLookup.contains("khong huy")
                    && !latestLookup.contains("doi sang") && !latestLookup.contains("mau khac")) {
                return new IntentAnalysis("CANCEL_INTENT", "Khách có ý định hủy hoặc ngừng đặt đơn");
            }
        }
        if (latestLookup.contains("doi sang") || latestLookup.contains("mau khac") || latestLookup.contains("doi mau")) {
            return new IntentAnalysis("EXCHANGE_INTENT", "Khách muốn đổi sang mẫu sản phẩm khác");
        }
        if (m3 != null && m3.getFields() != null) {
            FieldResultResponse itemField = m3.getFields().get("ITEM");
            if (itemField != null && itemField.getStatus() == FieldStatus.OUT_OF_CATALOG) {
                return new IntentAnalysis("OUT_OF_CATALOG", "Khách hỏi mặt hàng ngoài danh mục áo VOIE");
            }
        }
        if (focus.asksSizeAdvice() || focus.asksMaterial() || focus.asksShipping() || focus.asksPhotos() || focus.asksPrice()) {
            return new IntentAnalysis("PRODUCT_INQUIRY", "Khách đang hỏi tư vấn sản phẩm, giá, size hoặc giao hàng");
        }
        if (focus.asksAvailability() || focus.explicitQuestion()) {
            return new IntentAnalysis("PRODUCT_INQUIRY", "Khách đang hỏi thông tin sản phẩm, màu/size, giá hoặc tồn kho");
        }
        if (latestLookup.contains("sua lai") || latestLookup.contains("nham")) {
            return new IntentAnalysis("CHANGE_REQUEST", "Khách yêu cầu điều chỉnh lựa chọn sản phẩm/thông tin");
        }
        return new IntentAnalysis("ORDER_INTENT", "Khách đang trao đổi thông tin đặt mua sản phẩm");
    }

    private ConversationAiAssistResponse.ReferencedOrderContext buildReferencedOrderContext(
            AssistConversationRequest request,
            IntentAnalysis intent,
            MultiTurnExtractResponse m3) {
        if (!hasText(request.getExistingOrderCode()) && !hasText(request.getExistingOrderId())) {
            return null;
        }
        String code = safeTrim(request.getExistingOrderCode());
        String status = safeTrim(request.getExistingOrderStatus()).toUpperCase(Locale.ROOT);
        String intentCode = intent != null ? intent.code() : "";
        boolean hasNewItem = m3 != null && m3.getLineItems() != null && m3.getLineItems().stream()
                .anyMatch(l -> l.getItemStatus() == FieldStatus.FOUND);

        String suggestedAction = "NONE";
        String actionLabel = null;
        if ("RETURN_INTENT".equals(intentCode)) {
            if ("PENDING_REVIEW".equals(status)) {
                suggestedAction = "CANCEL_ORDER";
                actionLabel = "Hủy đơn nháp #" + code;
            } else if ("CONFIRMED".equals(status) || "RETURN_REQUESTED".equals(status)) {
                suggestedAction = "MARK_RETURNED";
                actionLabel = "Xác nhận trả hàng & hoàn tồn #" + code;
            }
        } else if ("CANCEL_INTENT".equals(intentCode)) {
            if ("PENDING_REVIEW".equals(status) || "CONFIRMED".equals(status) || "RETURN_REQUESTED".equals(status)) {
                suggestedAction = "CANCEL_ORDER";
                actionLabel = "Hủy đơn #" + code;
            }
        } else if ("EXCHANGE_INTENT".equals(intentCode) || "CHANGE_REQUEST".equals(intentCode)) {
            if ("PENDING_REVIEW".equals(status) && hasNewItem) {
                suggestedAction = "UPDATE_ORDER";
                actionLabel = "Cập nhật đơn #" + code + " sang mẫu mới";
            } else if (("CONFIRMED".equals(status) || "RETURN_REQUESTED".equals(status)) && hasNewItem) {
                suggestedAction = "EXCHANGE_ORDER";
                actionLabel = "Trả #" + code + " & tạo đơn đổi mẫu mới";
            }
        }

        return ConversationAiAssistResponse.ReferencedOrderContext.builder()
                .orderId(request.getExistingOrderId())
                .orderCode(request.getExistingOrderCode())
                .status(request.getExistingOrderStatus())
                .itemsSummary(request.getExistingOrderItemsSummary())
                .customerName(request.getExistingCustomerName())
                .phone(request.getExistingPhone())
                .shippingAddress(request.getExistingShippingAddress())
                .totalAmountVnd(request.getExistingTotalAmountVnd())
                .suggestedAction(suggestedAction)
                .actionLabel(actionLabel)
                .build();
    }

    private List<String> collectMissingAndAmbiguousFields(MultiTurnExtractResponse m3) {
        List<String> list = new ArrayList<>();
        if (m3 == null || m3.getFields() == null) {
            return list;
        }
        Map<String, String> labels = Map.of(
                "ITEM", "Mẫu áo",
                "ATTR_COLOR", "Màu sắc",
                "ATTR_SIZE", "Kích cỡ",
                "QTY", "Số lượng",
                "PHONE", "Số điện thoại",
                "ADDR", "Địa chỉ giao hàng"
        );
        for (String key : List.of("ITEM", "ATTR_COLOR", "ATTR_SIZE", "QTY", "PHONE", "ADDR")) {
            FieldResultResponse f = m3.getFields().get(key);
            if (f == null || f.getStatus() != FieldStatus.FOUND) {
                list.add(labels.getOrDefault(key, key) + (f != null && f.getStatus() == FieldStatus.AMBIGUOUS ? " (mơ hồ)" : " (thiếu)"));
            }
        }
        return list;
    }

    private String buildConversationSummary(
            AssistConversationRequest request,
            List<ProductAdviceItemResponse> advice,
            List<String> missing,
            IntentAnalysis intent,
            MultiTurnExtractResponse m3) {
        String who = hasText(request.getCustomerName()) ? "Khách " + request.getCustomerName().trim() : "Khách hàng";
        String refOrderPart = hasText(request.getExistingOrderCode())
                ? " (liên quan đơn #" + request.getExistingOrderCode()
                + (hasText(request.getExistingOrderItemsSummary()) ? ": " + request.getExistingOrderItemsSummary() : "") + ")"
                : "";
        String itemDesc = advice.isEmpty()
                ? "chưa xác định rõ mẫu áo SKU"
                : advice.stream()
                        .map(a -> a.getProductName() + " (" + a.getSku() + ")")
                        .collect(Collectors.joining(", "));
        if ("RETURN_INTENT".equals(intent.code())) {
            return who + " yêu cầu trả hàng / hoàn đơn" + refOrderPart + "; cần nhân viên xác nhận trạng thái hoàn trả & tồn kho.";
        }
        if ("CANCEL_INTENT".equals(intent.code())) {
            return who + " báo muốn hủy/ngừng lấy đơn" + refOrderPart + "; cần nhân viên xác nhận lại trực tiếp.";
        }
        if ("EXCHANGE_INTENT".equals(intent.code())) {
            if (advice.isEmpty()) {
                return who + " muốn đổi sang mẫu khác" + refOrderPart + "; đang cần gợi ý các mẫu áo còn hàng.";
            }
            return who + " muốn đổi" + refOrderPart + " sang " + itemDesc
                    + (missing.isEmpty() ? " — đủ thông tin để tạo/cập nhật đơn đổi." : "; còn thiếu: " + String.join(", ", missing) + ".");
        }
        if (m3 != null && "READY".equals(m3.getOrderStatus()) && missing.isEmpty()) {
            String totalPart = m3.getEstimatedTotalVnd() != null ? ", tạm tính " + formatVnd(m3.getEstimatedTotalVnd()) : "";
            return who + " đã cung cấp đủ thông tin cho " + itemDesc + totalPart + " — sẵn sàng xin khách chốt và tạo đơn nháp.";
        }
        String missingPart = missing.isEmpty() ? "" : "; còn thiếu/cần xác nhận: " + String.join(", ", missing);
        return who + " đang quan tâm " + itemDesc + missingPart + ".";
    }

    private ReplyDraft buildSuggestedReply(
            AssistConversationRequest request,
            List<ProductAdviceItemResponse> advice,
            Map<String, List<ProductVariant>> variantsBySku,
            List<String> missing,
            IntentAnalysis intent,
            QuestionFocus focus,
            MultiTurnExtractResponse m3,
            List<Product> activeProducts,
            List<CatalogColor> allColors,
            String latestCustomerNorm,
            String joinedCustomerNorm) {
        String customerName = request.getCustomerName();
        String greet = hasText(customerName) ? "anh/chị " + customerName.trim() : "mình";

        if ("RETURN_INTENT".equals(intent.code())) {
            if (hasText(request.getExistingOrderCode())) {
                String itemNote = hasText(request.getExistingOrderItemsSummary())
                        ? " (" + request.getExistingOrderItemsSummary() + ")"
                        : "";
                if ("PENDING_REVIEW".equalsIgnoreCase(request.getExistingOrderStatus())) {
                    return new ReplyDraft("RETURN_GUIDE",
                            String.format("Dạ chào %s, đơn #%s%s hiện đang chờ duyệt và chưa xuất kho ạ. Em hỗ trợ hủy đơn này hoặc đổi sang mẫu khác theo ý mình ngay nhé ạ!",
                                    greet, request.getExistingOrderCode(), itemNote));
                }
                return new ReplyDraft("RETURN_GUIDE",
                        String.format("Dạ chào %s, shop đã tiếp nhận yêu cầu trả hàng cho đơn #%s%s ạ. Mình nhắn giúp em lý do/tình trạng sản phẩm (và giữ nguyên tem mác nếu còn) để nhân viên hỗ trợ hoàn trả hoặc đổi sang mẫu khác giúp mình sớm nhất nhé ạ!",
                                greet, request.getExistingOrderCode(), itemNote));
            }
            return new ReplyDraft("RETURN_GUIDE",
                    String.format("Dạ chào %s, shop đã tiếp nhận yêu cầu trả hàng của mình ạ. Anh/chị gửi giúp em mã đơn hàng hoặc SĐT đặt hàng để em kiểm tra và hỗ trợ hoàn trả cho mình ngay nhé ạ!",
                            greet));
        }

        if ("CANCEL_INTENT".equals(intent.code())) {
            if (hasText(request.getExistingOrderCode())) {
                return new ReplyDraft("CANCEL_CONFIRM",
                        String.format("Dạ chào %s, em đã nhận được yêu cầu hủy đơn #%s của mình ạ. Em xin phép xác nhận lại lần nữa để cập nhật trạng thái đơn trên hệ thống nhé ạ!",
                                greet, request.getExistingOrderCode()));
            }
            return new ReplyDraft("CANCEL_CONFIRM",
                    String.format("Dạ chào %s, em đã nhận được yêu cầu hủy/ngưng đơn của mình ạ. Em xin phép xác nhận lại lần nữa để cập nhật trạng thái đơn trên hệ thống cho mình nhé ạ!", greet));
        }

        if ("EXCHANGE_INTENT".equals(intent.code()) && advice.isEmpty()) {
            List<String> suggestions = findInStockProductSuggestions(activeProducts, allColors, null);
            String suggText = suggestions.isEmpty()
                    ? buildCategorySummaryText()
                    : String.join(", ", suggestions);
            String orderPrefix = hasText(request.getExistingOrderCode())
                    ? "cho đơn #" + request.getExistingOrderCode() + " "
                    : "";
            return new ReplyDraft("EXCHANGE_GUIDE",
                    String.format("Dạ chào %s, shop hỗ trợ đổi sang mẫu khác %sạ! Hiện bên em đang có sẵn các mẫu: %s. Mình thích mẫu nào và chọn màu/size giúp em để em kiểm tra tồn kho và lên đơn đổi ngay nhé ạ!",
                            greet, orderPrefix, suggText));
        }

        if (m3 != null && m3.getFields() != null) {
            FieldResultResponse itemField = m3.getFields().get("ITEM");
            if (itemField != null && itemField.getStatus() == FieldStatus.OUT_OF_CATALOG) {
                return new ReplyDraft("OUT_OF_CATALOG",
                        buildFollowUpQuestionTemplate("ITEM", "OUT_OF_CATALOG", itemField.getValue(), customerName, null));
            }
            if (Boolean.TRUE.equals(m3.getOutOfStock())) {
                List<String> stockNotes = m3.getLineItems() != null
                        ? m3.getLineItems().stream()
                                .map(LineOrderItemResponse::getStockWarning)
                                .filter(this::hasText)
                                .distinct()
                                .toList()
                        : List.of();
                if (stockNotes.isEmpty() && m3.getWarnings() != null) {
                    stockNotes = m3.getWarnings().stream()
                            .filter(w -> "STOCK".equals(w.getField()) && hasText(w.getMessage()))
                            .map(ExtractionWarningResponse::getMessage)
                            .distinct()
                            .toList();
                }
                String directAnswerPrefix = buildQuestionAnswerPrefix(
                        request, focus, advice, variantsBySku, activeProducts, allColors, m3, true
                );
                String prefixPart = hasText(directAnswerPrefix) ? directAnswerPrefix + " " : "";
                List<String> sameProductVariants = advice.stream()
                        .filter(a -> a.getAvailableVariants() != null && !a.getAvailableVariants().isEmpty())
                        .flatMap(a -> a.getAvailableVariants().stream())
                        .limit(6)
                        .toList();
                String stockReason = stockNotes.isEmpty()
                        ? "phân loại mình chọn hiện chưa đủ hàng sẵn"
                        : String.join("; ", stockNotes).replaceAll("\\.+$", "");
                if (!sameProductVariants.isEmpty()) {
                    return new ReplyDraft("OUT_OF_STOCK_NOTICE",
                            String.format("Dạ chào %s, %s%s. Hiện mẫu này bên em đang còn sẵn: %s. Mình xem đổi sang phân loại còn hàng giúp em nhé ạ!",
                                    greet,
                                    prefixPart,
                                    stockReason,
                                    String.join(", ", sameProductVariants)));
                }
                String excludeSku = !advice.isEmpty() ? advice.get(0).getSku() : null;
                List<String> otherProducts = findInStockProductSuggestions(activeProducts, allColors, excludeSku);
                String otherText = otherProducts.isEmpty()
                        ? ""
                        : " Bên em đang còn sẵn các mẫu khác như: " + String.join(", ", otherProducts) + ".";
                return new ReplyDraft("OUT_OF_STOCK_NOTICE",
                        String.format("Dạ chào %s, %s%s — hiện mẫu này bên em tạm hết phân loại sẵn hàng rồi ạ.%s Mình xem chọn mẫu khác hoặc để lại thông tin để shop báo khi về thêm hàng nhé ạ!",
                                greet,
                                prefixPart,
                                stockReason,
                                otherText));
            }
            if (!advice.isEmpty() && advice.stream().allMatch(a -> Boolean.TRUE.equals(a.getOutOfStock()))) {
                ProductAdviceItemResponse top = advice.get(0);
                List<String> otherProducts = findInStockProductSuggestions(activeProducts, allColors, top.getSku());
                String otherText = otherProducts.isEmpty()
                        ? ""
                        : " Bên em đang còn sẵn các mẫu khác như: " + String.join(", ", otherProducts) + ".";
                return new ReplyDraft("OUT_OF_STOCK_NOTICE",
                        String.format("Dạ chào %s, rất tiếc mẫu %s (%s) hiện đang tạm hết toàn bộ phân loại sẵn hàng ạ.%s Mình xem chọn sang mẫu khác giúp em nhé ạ!",
                                greet, top.getProductName(), top.getSku(), otherText));
            }

            if (("READY".equals(m3.getOrderStatus()) || isAllCoreOrderFieldsFound(m3))
                    && !Boolean.TRUE.equals(m3.getOutOfStock())
                    && missing.isEmpty()
                    && m3.getLineItems() != null
                    && !m3.getLineItems().isEmpty()) {
                SuggestQuestionRequest req = SuggestQuestionRequest.builder()
                        .field("ORDER")
                        .status("ALL_FOUND")
                        .customerName(customerName)
                        .phone(extractM3FieldText(m3, "PHONE"))
                        .shippingAddress(m3.getFields().get("ADDR") != null ? m3.getFields().get("ADDR").getValue() : null)
                        .deliveryTime(extractM3FieldText(m3, "TIME"))
                        .totalAmountVnd(m3.getEstimatedTotalVnd())
                        .items(m3.getLineItems().stream()
                                .map(line -> SuggestOrderItemRequest.builder()
                                        .sku(line.getSku())
                                        .productName(line.getItem())
                                        .rawProductText(line.getRawProductText())
                                        .color(line.getAttrColor())
                                        .size(line.getAttrSize())
                                        .quantity(line.getQty())
                                        .unitPriceVnd(line.getUnitPriceVnd())
                                        .build())
                                .toList())
                        .useLlm(false)
                        .build();
                SuggestQuestionResponse confirmResp = buildAllFoundSuggestion(req, "ORDER", "ALL_FOUND", customerName);
                if (focus.hasNonOrderSideQuestion()) {
                    String directPrefix = buildQuestionAnswerPrefix(
                            request, focus, advice, variantsBySku, activeProducts, allColors, m3, false
                    );
                    if (hasText(directPrefix)) {
                        return new ReplyDraft(confirmResp.getMode(), directPrefix + " " + confirmResp.getQuestion());
                    }
                }
                return new ReplyDraft(confirmResp.getMode(), confirmResp.getQuestion());
            }

            String unlistedColor = variantResolver.detectExplicitUnlistedColor(latestCustomerNorm);
            String unlistedSize = variantResolver.detectExplicitUnlistedSize(latestCustomerNorm);
            if (!hasText(unlistedColor) && !hasText(unlistedSize)) {
                unlistedColor = variantResolver.detectExplicitUnlistedColor(joinedCustomerNorm);
                unlistedSize = variantResolver.detectExplicitUnlistedSize(joinedCustomerNorm);
            }
            if (hasText(unlistedColor) || hasText(unlistedSize)) {
                String reason = hasText(unlistedColor)
                        ? "hiện bên shop chưa có màu \"" + unlistedColor + "\""
                        : "hiện shop chưa có size \"" + unlistedSize + "\"";
                String alt = !advice.isEmpty() && !advice.get(0).getAvailableVariants().isEmpty()
                        ? " Hiện mẫu này có sẵn: " + String.join(", ", advice.get(0).getAvailableVariants()) + "."
                        : " Shop đang có các màu " + buildColorTonesSuggestion("") + " (size " + buildCanonicalSizesText() + ").";
                return new ReplyDraft("OUT_OF_STOCK_NOTICE",
                        String.format("Dạ chào %s, %s ạ.%s Mình chọn lại phân loại giúp em nhé ạ!",
                                greet, reason, alt));
            }

            if (focus.hasSpecificQuestion()) {
                String focusedReply = buildFocusedQuestionReply(
                        request,
                        greet,
                        focus,
                        advice,
                        variantsBySku,
                        missing,
                        activeProducts,
                        allColors,
                        m3
                );
                if (hasText(focusedReply)) {
                    return new ReplyDraft("PRODUCT_ADVICE", focusedReply);
                }
            }

            // Pick highest-priority missing or ambiguous field for CSKH follow-up
            for (String fKey : List.of("ITEM", "ATTR_COLOR", "ATTR_SIZE", "QTY", "PHONE", "ADDR")) {
                FieldResultResponse f = m3.getFields().get(fKey);
                if (f == null || f.getStatus() != FieldStatus.FOUND) {
                    String statusStr = f != null && f.getStatus() != null
                            ? f.getStatus().name()
                            : FieldStatus.MISSING.name();
                    String val = f != null ? f.getValue() : null;
                    String q = buildFollowUpQuestionTemplate(fKey, statusStr, val, customerName,
                            !advice.isEmpty() ? advice.get(0).getSku() : null);
                    return new ReplyDraft("FOLLOW_UP", q);
                }
            }
        }

        return new ReplyDraft("GENERAL_SUPPORT",
                String.format("Dạ chào %s, shop VOIE rất vui được hỗ trợ mình ạ! Mình đang quan tâm mẫu áo nào hay cần em kiểm tra màu/size nào ạ?", greet));
    }

    private boolean isAllCoreOrderFieldsFound(MultiTurnExtractResponse m3) {
        if (m3 == null || m3.getFields() == null) {
            return false;
        }
        for (String key : List.of("ITEM", "ATTR_COLOR", "ATTR_SIZE", "QTY", "PHONE", "ADDR")) {
            FieldResultResponse f = m3.getFields().get(key);
            if (f == null || f.getStatus() != FieldStatus.FOUND) {
                return false;
            }
        }
        return true;
    }

    private List<String> findInStockProductSuggestions(
            List<Product> activeProducts,
            List<CatalogColor> allColors,
            String excludeSku) {
        if (activeProducts == null || activeProducts.isEmpty()) {
            return List.of();
        }
        List<String> suggestions = new ArrayList<>();
        for (Product p : activeProducts) {
            if (excludeSku != null && excludeSku.equalsIgnoreCase(p.getSku())) {
                continue;
            }
            List<ProductVariant> variants = variantRepository.findByProduct_IdOrderByVariantSkuAsc(p.getId());
            int minPrice = variants.stream()
                    .filter(v -> Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() != null && v.getStockQuantity() > 0)
                    .mapToInt(ProductVariant::getPriceVnd)
                    .min()
                    .orElse(0);
            if (minPrice > 0) {
                suggestions.add(p.getName() + " (" + p.getSku() + ", từ " + formatVnd(minPrice) + ")");
                if (suggestions.size() >= 3) {
                    break;
                }
            }
        }
        return suggestions;
    }

    private boolean preservesOutOfStockMeaning(String candidate) {
        String lookup = TextUtils.normalizeLookup(candidate);
        return lookup.contains("het")
                || lookup.contains("khong co")
                || lookup.contains("chua co")
                || lookup.contains("tam ngung")
                || lookup.contains("khong du")
                || lookup.contains("chua kinh doanh");
    }

    private String buildFollowUpQuestionTemplate(
            String field,
            String status,
            String rawValue,
            String customerName,
            String productSku) {
        String greeting = hasText(customerName) ? "chào anh/chị " + customerName + ", " : "";
        String quotedRaw = hasText(rawValue) ? "\"" + rawValue + "\"" : "này";

        return switch (field) {
            case "ITEM" -> {
                if ("OUT_OF_CATALOG".equals(status)) {
                    yield String.format(
                            "Dạ %shiện shop mình chuyên các dòng áo thời trang VOIE và chưa kinh doanh mặt hàng %s, mình tham khảo giúp em các mẫu áo thun, polo, sơ mi, hoodie bên shop nhé ạ!",
                            greeting, quotedRaw);
                }
                String catSummary = buildCategorySummaryText();
                yield String.format(
                        "Dạ %sshop hiện có nhiều dòng áo (%s). Mình đang quan tâm mẫu áo nào để em kiểm tra màu, size và báo giá giúp mình ạ?",
                        greeting, catSummary);
            }
            case "ATTR_COLOR" -> {
                if ("AMBIGUOUS".equals(status)) {
                    String tones = buildColorTonesSuggestion(rawValue);
                    yield String.format(
                            "Dạ %smàu %s bên em có nhiều tông (%s), mình muốn lấy cụ thể tông màu nào để em giữ đúng hàng ạ?",
                            greeting, quotedRaw, tones);
                }
                yield String.format(
                        "Dạ %smình muốn chọn màu sắc nào (ví dụ: Đen, Trắng, Xanh navy, Be/Kem, Xám...) để em kiểm tra tồn kho ạ?",
                        greeting);
            }
            case "ATTR_SIZE" -> {
                String canonicalSizes = buildCanonicalSizesText();
                String skuNote = hasText(productSku) ? " cho mẫu " + productSku.trim().toUpperCase(Locale.ROOT) : "";
                if ("AMBIGUOUS".equals(status) && hasText(rawValue)) {
                    yield String.format(
                            "Dạ %smình ghi %s%s — mình cho em xin chiều cao/cân nặng hoặc chọn size chuẩn (%s) để em lấy form vừa vặn nhất ạ?",
                            greeting, quotedRaw, skuNote, canonicalSizes);
                }
                yield String.format(
                        "Dạ %smình cho em xin chiều cao/cân nặng hoặc size cụ thể (%s)%s để em chọn form áo vừa vặn nhất ạ?",
                        greeting, canonicalSizes, skuNote);
            }
            case "QTY" -> String.format("Dạ %sanh/chị muốn đặt số lượng mấy chiếc để em tính giá và giữ hàng giúp mình ạ?", greeting);
            case "PHONE" -> "Dạ mình cho em xin số điện thoại nhận hàng (10 số) để shipper liên hệ khi giao nhé ạ?";
            case "ADDR" -> "Dạ mình cho em xin địa chỉ giao hàng chi tiết (số nhà, tên đường, phường/xã, quận/huyện, tỉnh/TP) để em lên đơn nhé ạ?";
            case "TIME" -> "Dạ mình muốn nhận hàng vào khung thời gian nào (sáng/chiều/giờ hành chính hoặc ngày cụ thể) ạ?";
            default -> String.format("Dạ %smình bổ sung giúp em thông tin còn thiếu để shop lên đơn nhanh nhất nhé ạ!", greeting);
        };
    }

    private List<SuggestOrderItemRequest> resolveOrderItems(SuggestQuestionRequest request) {
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            return request.getItems();
        }
        if (hasText(request.getDraftOrderId())) {
            Optional<DraftOrder> opt = draftOrderRepository.findById(request.getDraftOrderId().trim());
            if (opt.isPresent() && opt.get().getItems() != null && !opt.get().getItems().isEmpty()) {
                List<SuggestOrderItemRequest> mapped = new ArrayList<>();
                for (DraftOrderItem entityItem : opt.get().getItems()) {
                    mapped.add(SuggestOrderItemRequest.builder()
                            .sku(entityItem.getSku())
                            .rawProductText(entityItem.getRawProductText())
                            .color(entityItem.getColor())
                            .size(entityItem.getSize())
                            .quantity(entityItem.getQuantity())
                            .unitPriceVnd(entityItem.getUnitPriceVnd())
                            .skuStatus(entityItem.getSkuStatus())
                            .build());
                }
                return mapped;
            }
        }
        return List.of();
    }

    private void collectAlternativeVariants(
            List<ProductVariant> variants,
            List<CatalogColor> colors,
            List<String> out) {
        if (!out.isEmpty()) {
            return;
        }
        Map<String, String> colorNames = colors.stream()
                .collect(Collectors.toMap(c -> c.getCode().toUpperCase(Locale.ROOT), CatalogColor::getName, (a, b) -> a));
        for (ProductVariant v : variants) {
            if (Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() > 0) {
                String cName = colorNames.getOrDefault(v.getColorCode().toUpperCase(Locale.ROOT), v.getColorCode());
                out.add(cName + " size " + v.getSizeCode() + " (còn " + v.getStockQuantity() + ")");
                if (out.size() >= 4) {
                    break;
                }
            }
        }
    }

    private QuestionFocus detectQuestionFocus(
            String latestLookup,
            String latestNorm,
            List<CatalogColor> allColors,
            List<CatalogSize> allSizes) {
        if (!hasText(latestLookup)) {
            return QuestionFocus.empty();
        }
        boolean asksPrice = PRICE_ASK_PATTERN.matcher(latestLookup).find();
        boolean asksAvailability = AVAILABILITY_ASK_PATTERN.matcher(latestLookup).find();
        Integer weightKg = parseWeightKg(latestLookup);
        Integer heightCm = parseHeightCm(latestLookup);
        boolean asksSizeAdvice = SIZE_ADVICE_ASK_PATTERN.matcher(latestLookup).find()
                || weightKg != null
                || heightCm != null;
        boolean asksMaterial = MATERIAL_ASK_PATTERN.matcher(latestLookup).find();
        boolean asksShipping = SHIPPING_ASK_PATTERN.matcher(latestLookup).find();
        boolean asksPhotos = PHOTO_ASK_PATTERN.matcher(latestLookup).find();

        boolean hasQuestionMark = latestNorm != null && latestNorm.contains("?");
        boolean explicitQuestion = hasQuestionMark
                || asksPrice
                || asksAvailability
                || asksSizeAdvice
                || asksMaterial
                || asksShipping
                || asksPhotos
                || (!ORDER_ONLY_LEAD_PATTERN.matcher(latestLookup).find()
                && GENERAL_QUESTION_TAIL_PATTERN.matcher(latestLookup).find());

        String askedColor = extractAskedColor(latestNorm, latestLookup, allColors);
        String askedSize = extractAskedSize(latestNorm, allSizes);

        return new QuestionFocus(
                explicitQuestion,
                asksPrice,
                asksAvailability,
                asksSizeAdvice,
                asksMaterial,
                asksShipping,
                asksPhotos,
                weightKg,
                heightCm,
                askedColor,
                askedSize
        );
    }

    private Integer parseWeightKg(String latestLookup) {
        return CustomerMeasurementHelper.parseWeightKg(latestLookup);
    }

    private Integer parseHeightCm(String latestLookup) {
        return CustomerMeasurementHelper.parseHeightCm(latestLookup);
    }

    private String extractAskedColor(String latestNorm, String latestLookup, List<CatalogColor> allColors) {
        if (!hasText(latestNorm)) {
            return null;
        }
        Matcher m = EXPLICIT_COLOR_TOKEN_PATTERN.matcher(latestNorm);
        while (m.find()) {
            String token = safeTrim(m.group(1));
            String tokenLookup = TextUtils.normalizeLookup(token);
            if ("cam".equals(tokenLookup) && latestLookup.contains("cam on")) {
                continue;
            }
            if ("xanh".equals(tokenLookup)) {
                return "Xanh";
            }
            CatalogColor matched = resolveCatalogColor(token, allColors);
            if (matched != null) {
                return matched.getName();
            }
        }
        String unlisted = variantResolver.detectExplicitUnlistedColor(latestNorm);
        return hasText(unlisted) ? unlisted : null;
    }

    private String extractAskedSize(String latestNorm, List<CatalogSize> allSizes) {
        if (!hasText(latestNorm)) {
            return null;
        }
        Matcher prefixMatcher = EXPLICIT_PREFIX_SIZE_PATTERN.matcher(latestNorm);
        if (prefixMatcher.find()) {
            String token = safeTrim(prefixMatcher.group(1));
            CatalogSize matched = resolveCatalogSize(token, allSizes);
            return matched != null ? matched.getCode() : token.toUpperCase(Locale.ROOT);
        }
        Matcher standaloneMatcher = STANDALONE_SIZE_TOKEN_PATTERN.matcher(latestNorm);
        if (standaloneMatcher.find()) {
            String token = safeTrim(standaloneMatcher.group(1)).replaceAll("\\s+", "");
            CatalogSize matched = resolveCatalogSize(token, allSizes);
            return matched != null ? matched.getCode() : token.toUpperCase(Locale.ROOT);
        }
        return null;
    }

    private Map<String, List<ProductVariant>> loadVariantsForAdvice(
            List<Product> activeProducts,
            List<ProductAdviceItemResponse> adviceList) {
        Map<String, List<ProductVariant>> map = new LinkedHashMap<>();
        if (adviceList == null || adviceList.isEmpty()) {
            return map;
        }
        for (ProductAdviceItemResponse advice : adviceList) {
            if (!hasText(advice.getSku()) || map.containsKey(advice.getSku())) {
                continue;
            }
            activeProducts.stream()
                    .filter(p -> advice.getSku().equalsIgnoreCase(p.getSku()))
                    .findFirst()
                    .ifPresent(p -> map.put(
                            advice.getSku(),
                            variantRepository.findByProduct_IdOrderByVariantSkuAsc(p.getId())
                    ));
        }
        return map;
    }

    private Product findActiveProduct(List<Product> activeProducts, String sku) {
        if (!hasText(sku) || activeProducts == null) {
            return null;
        }
        return activeProducts.stream()
                .filter(p -> sku.equalsIgnoreCase(p.getSku()))
                .findFirst()
                .orElse(null);
    }

    private String buildQuestionAnswerPrefix(
            AssistConversationRequest request,
            QuestionFocus focus,
            List<ProductAdviceItemResponse> advice,
            Map<String, List<ProductVariant>> variantsBySku,
            List<Product> activeProducts,
            List<CatalogColor> allColors,
            MultiTurnExtractResponse m3,
            boolean skipAvailabilityWhenAlreadyOutOfStock) {
        if (focus == null || !focus.hasSpecificQuestion()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        ProductAdviceItemResponse topAdvice = advice != null && !advice.isEmpty() ? advice.get(0) : null;
        Product topProduct = topAdvice != null ? findActiveProduct(activeProducts, topAdvice.getSku()) : null;
        List<ProductVariant> topVariants = topProduct != null
                ? variantsBySku.getOrDefault(topAdvice.getSku(), List.of())
                : List.of();
        String productTitle = topProduct != null
                ? topProduct.getName() + " (" + topProduct.getSku() + ")"
                : (hasText(request.getPostTitle()) ? request.getPostTitle().trim() : null);

        boolean availabilityAnswered = false;
        boolean priceAlreadyIncluded = false;

        if (!skipAvailabilityWhenAlreadyOutOfStock
                && topProduct != null
                && (focus.asksAvailability() || hasText(focus.askedColor()) || hasText(focus.askedSize()))) {
            String colorCheck = hasText(focus.askedColor())
                    ? focus.askedColor()
                    : (!focus.asksSizeAdvice() ? extractM3FieldText(m3, "ATTR_COLOR") : null);
            String sizeCheck = focus.askedSize();
            if (hasText(colorCheck) || hasText(sizeCheck)) {
                CatalogVariantResolver.ResolvedVariantCheck check = variantResolver.validateSelectionAgainstVariants(
                        topProduct, topVariants, colorCheck, sizeCheck
                );
                if (check.matchedVariant() != null) {
                    ProductVariant mv = check.matchedVariant();
                    int stock = mv.getStockQuantity() != null ? mv.getStockQuantity() : 0;
                    String priceStr = mv.getPriceVnd() != null && mv.getPriceVnd() > 0
                            ? ", giá " + formatVnd(mv.getPriceVnd()) : "";
                    if (stock > 0) {
                        parts.add("mẫu " + productTitle + " màu " + check.colorDisplay() + " size " + check.sizeDisplay()
                                + " hiện còn sẵn " + stock + " chiếc" + priceStr + " ạ");
                        priceAlreadyIncluded = hasText(priceStr);
                    } else {
                        String alt = check.availableVariantLabels().isEmpty()
                                ? "hiện các phân loại khác cũng tạm hết"
                                : "hiện mẫu này đang còn sẵn: " + String.join(", ", check.availableVariantLabels().stream().limit(5).toList());
                        parts.add("mẫu " + productTitle + " màu " + check.colorDisplay() + " size " + check.sizeDisplay()
                                + " hiện tạm hết hàng (" + alt + ")");
                    }
                    availabilityAnswered = true;
                } else if (!check.available()) {
                    parts.add(check.unavailableReason().replaceAll("\\.+$", ""));
                    availabilityAnswered = true;
                } else {
                    String partialStock = describeMatchingVariants(topVariants, check.colorCode(), check.sizeCode(), allColors);
                    if (hasText(partialStock)) {
                        parts.add("mẫu " + productTitle + " " + partialStock + " ạ");
                        availabilityAnswered = true;
                    }
                }
            } else if (focus.asksAvailability() && topAdvice != null) {
                String priceStr = formatProductPriceLabel(topAdvice, request.getPostPriceVnd());
                String stockText = topAdvice.getAvailableVariants().isEmpty()
                        ? "hiện đang tạm hết hàng sẵn"
                        : "đang còn sẵn: " + String.join(", ", topAdvice.getAvailableVariants());
                parts.add("mẫu " + productTitle + (hasText(priceStr) ? " giá " + priceStr : "") + " " + stockText + " ạ");
                availabilityAnswered = true;
                priceAlreadyIncluded = hasText(priceStr);
            }
        }

        if (focus.asksPrice() && !priceAlreadyIncluded) {
            String priceStr = formatProductPriceLabel(topAdvice, request.getPostPriceVnd());
            if (hasText(priceStr)) {
                parts.add((productTitle != null ? "mẫu " + productTitle + " có giá " : "giá hiện tại là ") + priceStr + " ạ");
            } else if (topAdvice == null) {
                parts.add("shop có nhiều dòng áo với mức giá tùy mẫu (áo thun, polo, sơ mi, hoodie...)");
            }
        }

        if (focus.asksSizeAdvice()) {
            parts.add(recommendSizeFromMeasurements(focus.weightKg(), focus.heightCm(), topVariants, allColors));
        }

        if (focus.asksMaterial()) {
            String materialFact = extractRelevantPostFacts(request.getPostContent(), true, false);
            if (hasText(materialFact)) {
                parts.add("về chất liệu/thiết kế: " + materialFact);
            } else {
                parts.add("thông tin chi tiết chất vải chưa được ghi rõ trên bài viết này, em đã ghi nhận để nhân viên tư vấn kỹ chất liệu cho mình ạ");
            }
        }

        if (focus.asksShipping()) {
            String shippingFact = extractRelevantPostFacts(request.getPostContent(), false, true);
            if (hasText(shippingFact)) {
                parts.add("về giao hàng/ưu đãi: " + shippingFact);
            } else {
                parts.add("phí ship và thời gian giao sẽ tùy khu vực nhận hàng ạ (shop hỗ trợ kiểm tra hàng khi nhận, mình nhắn địa chỉ để em báo phí chính xác nhé ạ)");
            }
        }

        if (focus.asksPhotos()) {
            boolean hasAnyImage = topVariants.stream().anyMatch(v -> hasText(v.getImageUrl()));
            parts.add(hasAnyImage
                    ? "mình có thể xem ảnh từng màu ngay trên bài đăng/sản phẩm ở shop hoặc em nhắn nhân viên gửi thêm ảnh thật cho mình ạ"
                    : "em đã báo nhân viên chuẩn bị thêm ảnh thật cho mẫu này gửi mình xem ngay ạ");
        }

        if (!availabilityAnswered && parts.isEmpty() && topAdvice != null) {
            String priceStr = formatProductPriceLabel(topAdvice, request.getPostPriceVnd());
            String stockText = topAdvice.getAvailableVariants().isEmpty()
                    ? "hiện đang tạm hết hàng sẵn"
                    : "đang còn sẵn: " + String.join(", ", topAdvice.getAvailableVariants());
            parts.add("mẫu " + productTitle + (hasText(priceStr) ? " giá " + priceStr : "") + " " + stockText + " ạ");
        }

        if (parts.isEmpty()) {
            return "";
        }
        List<String> formattedParts = parts.stream()
                .filter(this::hasText)
                .map(p -> {
                    String s = p.trim().replaceAll("\\.+$", "");
                    return s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
                })
                .filter(this::hasText)
                .toList();
        if (formattedParts.isEmpty()) {
            return "";
        }
        String joined = String.join(". ", formattedParts).trim();
        if (!joined.endsWith(".") && !joined.endsWith("!") && !joined.endsWith("?")) {
            joined = joined + ".";
        }
        return joined;
    }

    private String buildFocusedQuestionReply(
            AssistConversationRequest request,
            String greet,
            QuestionFocus focus,
            List<ProductAdviceItemResponse> advice,
            Map<String, List<ProductVariant>> variantsBySku,
            List<String> missing,
            List<Product> activeProducts,
            List<CatalogColor> allColors,
            MultiTurnExtractResponse m3) {
        String answerPrefix = buildQuestionAnswerPrefix(
                request, focus, advice, variantsBySku, activeProducts, allColors, m3, false
        );
        if (!hasText(answerPrefix)) {
            return null;
        }
        String normalizedBody = Character.toLowerCase(answerPrefix.charAt(0)) + answerPrefix.substring(1);
        String cta;
        if (advice == null || advice.isEmpty()) {
            cta = "Mình đang quan tâm mẫu áo nào để em kiểm tra chính xác màu, size và lên đơn giúp mình nhé ạ!";
        } else if (missing == null || missing.isEmpty()) {
            cta = "Mình xác nhận giúp em để shop lên đơn gửi hàng cho mình nhé ạ!";
        } else {
            List<String> conciseMissing = missing.stream()
                    .map(s -> s.replace(" (thiếu)", "").replace(" (mơ hồ)", ""))
                    .filter(s -> !"Mẫu áo".equals(s))
                    .limit(4)
                    .toList();
            cta = conciseMissing.isEmpty()
                    ? "Mình muốn đặt mấy chiếc để em hỗ trợ lên đơn giúp mình nhé ạ!"
                    : "Nếu chốt đặt mẫu này, mình nhắn giúp em " + String.join(", ", conciseMissing) + " nhé ạ!";
        }
        return String.format("Dạ chào %s, %s %s", greet, normalizedBody, cta);
    }

    private String buildDeterministicCommentReply(
            CommentReplyContext context,
            String authorGreeting,
            String productLabel,
            QuestionFocus focus,
            Product postProduct,
            List<ProductVariant> postVariants) {
        return switch (context.intent() == null ? CommentIntent.GENERAL_CHAT : context.intent()) {
            case CANCEL_INTENT -> {
                String orderRef = hasText(context.existingOrderCode()) ? " #" + context.existingOrderCode() : "";
                yield String.format(
                        "Dạ chào %s, em đã ghi nhận yêu cầu hủy đơn%s của mình ạ. Nhân viên sẽ kiểm tra và cập nhật trạng thái đơn ngay giúp mình nhé ạ!",
                        authorGreeting, orderRef);
            }
            case RETURN_INTENT -> {
                String orderRef = hasText(context.existingOrderCode())
                        ? " #" + context.existingOrderCode() + (hasText(context.existingOrderSummary()) ? " (" + context.existingOrderSummary() + ")" : "")
                        : "";
                yield String.format(
                        "Dạ chào %s, shop đã tiếp nhận yêu cầu trả hàng cho đơn%s ạ. Mình nhắn qua inbox giúp em lý do/tình trạng sản phẩm hoặc SĐT đặt hàng để nhân viên hỗ trợ hoàn trả nhanh nhất nhé ạ!",
                        authorGreeting, orderRef);
            }
            case EXCHANGE_INTENT -> {
                String orderRef = hasText(context.existingOrderCode()) ? " cho đơn #" + context.existingOrderCode() : "";
                String altSuggestions = context.alternativeProductSuggestions() != null && !context.alternativeProductSuggestions().isEmpty()
                        ? " Bên em hiện còn sẵn: " + String.join(", ", context.alternativeProductSuggestions()) + "."
                        : "";
                if (hasText(context.productName()) && context.fields() != null
                        && context.fields().get("ITEM") != null
                        && context.fields().get("ITEM").getStatus() == FieldStatus.FOUND
                        && hasText(context.draftOrderCode())) {
                    yield String.format(
                            "Dạ chào %s, shop đã ghi nhận yêu cầu đổi mẫu%s sang %s (đơn %s) ạ. Nhân viên sẽ xác nhận phân loại, tồn kho và lên đơn đổi giúp mình ngay nhé ạ!",
                            authorGreeting, orderRef, context.fields().get("ITEM").getValue(), context.draftOrderCode());
                }
                yield String.format(
                        "Dạ chào %s, shop hỗ trợ đổi sang mẫu khác%s ạ!%s Mình nhắn qua inbox hoặc bình luận tên mẫu áo, màu và size muốn đổi để nhân viên xử lý ngay cho mình nhé ạ!",
                        authorGreeting, orderRef, altSuggestions);
            }
            case OUT_OF_CATALOG -> String.format(
                    "Dạ chào %s, hiện VOIE chuyên các dòng áo và chưa kinh doanh mặt hàng này ạ. Mình tham khảo %s hoặc các mẫu áo khác của shop nhé ạ!",
                    authorGreeting, productLabel);
            case ORDER_INTENT -> {
                if (hasText(context.unavailableVariantReason())) {
                    String reasonText = context.unavailableVariantReason().trim();
                    if (!reasonText.endsWith(".") && !reasonText.endsWith("!")) {
                        reasonText = reasonText + ".";
                    }
                    String alt = context.availableVariants() != null && !context.availableVariants().isEmpty()
                            ? " Hiện bên em đang có sẵn: " + String.join(", ", context.availableVariants()) + "."
                            : "";
                    yield String.format(
                            "Dạ chào %s, %s%s Mình xem chọn lại màu/size có sẵn giúp shop nhé ạ!",
                            authorGreeting, reasonText, alt);
                }
                if (context.missingOrAmbiguousFields() != null && !context.missingOrAmbiguousFields().isEmpty()) {
                    yield String.format(
                            "Dạ cảm ơn %s đã đặt %s! Mình bổ sung giúp em %s (hoặc nhắn inbox) để shop lên đơn gửi hàng sớm nhất nhé ạ.",
                            authorGreeting, productLabel, String.join(", ", context.missingOrAmbiguousFields()));
                }
                yield String.format(
                        "Dạ em đã ghi nhận đơn nháp %s cho %s (%s). Nhân viên sẽ kiểm tra và chốt đơn ngay cho mình ạ!",
                        hasText(context.draftOrderCode()) ? context.draftOrderCode() : "",
                        authorGreeting,
                        productLabel).replace("  ", " ").trim();
            }
            case PRODUCT_INQUIRY -> {
                List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
                List<String> answerParts = new ArrayList<>();

                if (postProduct != null && (focus.asksAvailability() || hasText(focus.askedColor()) || hasText(focus.askedSize()))) {
                    CatalogVariantResolver.ResolvedVariantCheck check = variantResolver.validateSelectionAgainstVariants(
                            postProduct, postVariants, focus.askedColor(), focus.askedSize()
                    );
                    if (check.matchedVariant() != null) {
                        ProductVariant mv = check.matchedVariant();
                        int stock = mv.getStockQuantity() != null ? mv.getStockQuantity() : 0;
                        String priceStr = mv.getPriceVnd() != null && mv.getPriceVnd() > 0
                                ? ", giá " + formatVnd(mv.getPriceVnd()) : "";
                        if (stock > 0) {
                            answerParts.add(productLabel + " màu " + check.colorDisplay() + " size " + check.sizeDisplay()
                                    + " hiện còn " + stock + " chiếc" + priceStr);
                        } else {
                            answerParts.add(productLabel + " màu " + check.colorDisplay() + " size " + check.sizeDisplay()
                                    + " hiện tạm hết hàng");
                        }
                    } else if (!check.available()) {
                        answerParts.add(check.unavailableReason().replaceAll("\\.+$", ""));
                    }
                }

                if (answerParts.isEmpty()) {
                    String priceText = context.postPriceVnd() != null && context.postPriceVnd() > 0
                            ? " giá " + formatVnd(context.postPriceVnd())
                            : "";
                    String colorsText = context.availableColors() != null && !context.availableColors().isEmpty()
                            ? " gồm các màu " + String.join(", ", context.availableColors())
                            : "";
                    String sizesText = context.availableSizes() != null && !context.availableSizes().isEmpty()
                            ? ", size " + String.join("/", context.availableSizes())
                            : "";
                    answerParts.add(productLabel + priceText + colorsText + sizesText);
                } else if (focus.asksPrice() && context.postPriceVnd() != null && context.postPriceVnd() > 0) {
                    answerParts.add("giá " + formatVnd(context.postPriceVnd()));
                }

                if (focus.asksSizeAdvice()) {
                    answerParts.add(recommendSizeFromMeasurements(focus.weightKg(), focus.heightCm(), postVariants, allColors));
                }
                if (focus.asksMaterial()) {
                    String materialFact = extractRelevantPostFacts(context.postContent(), true, false);
                    if (hasText(materialFact)) {
                        answerParts.add("chất liệu: " + materialFact);
                    }
                }
                if (focus.asksShipping()) {
                    String shippingFact = extractRelevantPostFacts(context.postContent(), false, true);
                    answerParts.add(hasText(shippingFact)
                            ? "giao hàng: " + shippingFact
                            : "phí ship tùy khu vực nhận hàng và được kiểm tra khi nhận ạ");
                }

                yield String.format(
                        "Dạ chào %s, %s ạ. Mình muốn lấy màu/size nào hoặc nhắn inbox để em lên đơn giúp mình nhé!",
                        authorGreeting,
                        String.join("; ", answerParts)
                );
            }
            case GENERAL_CHAT -> String.format(
                    "Dạ chào %s, cảm ơn mình đã quan tâm tới %s của shop VOIE ạ! Cần tư vấn thêm về màu sắc hay chọn size mình cứ nhắn em nhé.",
                    authorGreeting, productLabel);
        };
    }

    private String describeMatchingVariants(
            List<ProductVariant> variants,
            String colorCode,
            String sizeCode,
            List<CatalogColor> allColors) {
        if (variants == null || variants.isEmpty()) {
            return "";
        }
        Map<String, String> colorNames = allColors.stream()
                .collect(Collectors.toMap(c -> c.getCode().toUpperCase(Locale.ROOT), CatalogColor::getName, (a, b) -> a));
        List<ProductVariant> matches = variants.stream()
                .filter(v -> Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() != null && v.getStockQuantity() > 0)
                .filter(v -> colorCode == null || colorCode.equalsIgnoreCase(v.getColorCode()))
                .filter(v -> sizeCode == null || sizeCode.equalsIgnoreCase(v.getSizeCode()))
                .toList();
        if (matches.isEmpty()) {
            return "";
        }
        List<String> labels = matches.stream()
                .limit(6)
                .map(v -> colorNames.getOrDefault(v.getColorCode().toUpperCase(Locale.ROOT), v.getColorCode())
                        + " " + v.getSizeCode() + " (còn " + v.getStockQuantity() + ")")
                .toList();
        int minPrice = matches.stream().filter(v -> v.getPriceVnd() > 0).mapToInt(ProductVariant::getPriceVnd).min().orElse(0);
        String priceSuffix = minPrice > 0 ? ", giá " + formatVnd(minPrice) : "";
        return "hiện còn sẵn: " + String.join(", ", labels) + priceSuffix;
    }

    private String formatProductPriceLabel(ProductAdviceItemResponse advice, Integer postPriceVnd) {
        if (advice != null && advice.getMinPriceVnd() != null && advice.getMinPriceVnd() > 0) {
            if (advice.getMaxPriceVnd() != null && advice.getMaxPriceVnd() > advice.getMinPriceVnd()) {
                return formatVnd(advice.getMinPriceVnd()) + " - " + formatVnd(advice.getMaxPriceVnd());
            }
            return formatVnd(advice.getMinPriceVnd());
        }
        if (postPriceVnd != null && postPriceVnd > 0) {
            return formatVnd(postPriceVnd);
        }
        return null;
    }

    private String recommendSizeFromMeasurements(
            Integer weightKg,
            Integer heightCm,
            List<ProductVariant> variants,
            List<CatalogColor> allColors) {
        List<ProductVariant> activeInStock = variants == null
                ? List.of()
                : variants.stream()
                        .filter(v -> Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() != null && v.getStockQuantity() > 0)
                        .toList();
        boolean onlyFreesize = !activeInStock.isEmpty()
                && activeInStock.stream().allMatch(v -> "FREESIZE".equalsIgnoreCase(v.getSizeCode()));

        if (onlyFreesize) {
            return "mẫu này thiết kế Freesize dễ mặc cho nhiều vóc dáng ạ";
        }
        if (weightKg == null && heightCm == null) {
            String availableSizes = activeInStock.isEmpty()
                    ? buildCanonicalSizesText()
                    : activeInStock.stream().map(ProductVariant::getSizeCode).distinct().collect(Collectors.joining("/"));
            return "mình cho em xin chiều cao và cân nặng để em tư vấn đúng size (" + availableSizes + ") vừa form nhất ạ";
        }

        int tier = estimateSizeTier(weightKg, heightCm);
        List<String> orderedSizes = List.of("S", "M", "L", "XL", "XXL");
        String recommendedSize = orderedSizes.get(Math.max(0, Math.min(orderedSizes.size() - 1, tier)));
        String measureDesc = buildMeasurementDesc(weightKg, heightCm);

        if (activeInStock.isEmpty()) {
            return "với " + measureDesc + ", mình mặc size " + recommendedSize + " sẽ vừa form đẹp ạ";
        }

        Map<String, String> colorNames = allColors.stream()
                .collect(Collectors.toMap(c -> c.getCode().toUpperCase(Locale.ROOT), CatalogColor::getName, (a, b) -> a));
        List<String> colorsInRecommended = activeInStock.stream()
                .filter(v -> recommendedSize.equalsIgnoreCase(v.getSizeCode()))
                .limit(4)
                .map(v -> colorNames.getOrDefault(v.getColorCode().toUpperCase(Locale.ROOT), v.getColorCode())
                        + " (còn " + v.getStockQuantity() + ")")
                .toList();

        if (!colorsInRecommended.isEmpty()) {
            return "với " + measureDesc + ", mình mặc size " + recommendedSize
                    + " sẽ vừa form ạ (hiện size " + recommendedSize + " còn sẵn: " + String.join(", ", colorsInRecommended) + ")";
        }

        String availableSizes = activeInStock.stream()
                .map(ProductVariant::getSizeCode)
                .distinct()
                .collect(Collectors.joining("/"));
        return "với " + measureDesc + ", mình mặc khoảng size " + recommendedSize
                + " sẽ vừa form ạ; tuy nhiên mẫu này hiện đang sẵn size " + availableSizes + " thôi ạ";
    }

    private int estimateSizeTier(Integer weightKg, Integer heightCm) {
        return CustomerMeasurementHelper.estimateSizeTier(weightKg, heightCm);
    }

    private String buildMeasurementDesc(Integer weightKg, Integer heightCm) {
        return CustomerMeasurementHelper.buildMeasurementDesc(weightKg, heightCm);
    }

    private String extractRelevantPostFacts(String postContent, boolean forMaterial, boolean forShipping) {
        return CustomerMeasurementHelper.extractRelevantPostFacts(postContent, forMaterial, forShipping);
    }

    private String buildGroundedConversationPrompt(
            AssistConversationRequest request,
            List<TurnInputRequest> turns,
            String latestCustomerRaw,
            String summary,
            List<ProductAdviceItemResponse> adviceList,
            Map<String, List<ProductVariant>> variantsBySku,
            List<String> missingFields,
            MultiTurnExtractResponse m3,
            ReplyDraft replyDraft) {
        StringBuilder sb = new StringBuilder();
        sb.append("[CÂU HỎI / TIN NHẮN MỚI NHẤT CỦA KHÁCH]\n")
                .append(hasText(latestCustomerRaw) ? latestCustomerRaw : "(Không có)")
                .append("\n\n");

        int total = turns.size();
        int start = Math.max(0, total - 4);
        if (total > 1) {
            sb.append("[NGỮ CẢNH HỘI THOẠI GẦN ĐÂY]\n");
            for (int i = start; i < total; i++) {
                TurnInputRequest t = turns.get(i);
                if (t == null || !hasText(t.getText())) {
                    continue;
                }
                String role = hasText(t.getSender()) ? t.getSender().trim() : "CUSTOMER";
                if ("SYSTEM".equalsIgnoreCase(role)) {
                    continue;
                }
                sb.append("- ").append(role).append(": ").append(truncateForPrompt(t.getText(), 180)).append("\n");
            }
            sb.append("\n");
        }

        sb.append("[DỮ LIỆU THẬT TỪ HỆ THỐNG]\n");
        sb.append("- Tóm tắt: ").append(summary).append("\n");
        if (hasText(request.getExistingOrderCode())) {
            sb.append("- Đơn hàng trước đó của khách: #").append(request.getExistingOrderCode())
                    .append(" (trạng thái: ").append(safeTrim(request.getExistingOrderStatus())).append(")");
            if (hasText(request.getExistingOrderItemsSummary())) {
                sb.append(" | SP: ").append(request.getExistingOrderItemsSummary());
            }
            if (hasText(request.getExistingPhone())) {
                sb.append(" | SĐT: ").append(request.getExistingPhone());
            }
            sb.append("\n");
        }

        if (hasText(request.getPostTitle()) || hasText(request.getPostContent())) {
            sb.append("- Bài đăng đang xem: ")
                    .append(firstNonBlank(request.getPostTitle(), "(không tiêu đề)"));
            if (request.getPostPriceVnd() != null && request.getPostPriceVnd() > 0) {
                sb.append(" | Giá bài đăng: ").append(formatVnd(request.getPostPriceVnd()));
            }
            if (hasText(request.getPostContent())) {
                sb.append(" | Nội dung: ").append(truncateForPrompt(request.getPostContent(), 350));
            }
            sb.append("\n");
        }

        if (adviceList != null && !adviceList.isEmpty()) {
            for (ProductAdviceItemResponse item : adviceList.stream().limit(3).toList()) {
                String priceStr = formatProductPriceLabel(item, request.getPostPriceVnd());
                sb.append("- Sản phẩm ").append(item.getProductName()).append(" (").append(item.getSku()).append(")");
                if (hasText(priceStr)) {
                    sb.append(", giá ").append(priceStr);
                }
                List<ProductVariant> skuVariants = variantsBySku.getOrDefault(item.getSku(), List.of());
                if (!skuVariants.isEmpty()) {
                    String activeList = skuVariants.stream()
                            .filter(v -> Boolean.TRUE.equals(v.getActive()) && v.getStockQuantity() != null && v.getStockQuantity() > 0)
                            .limit(8)
                            .map(v -> v.getColorCode() + " " + v.getSizeCode() + " (giá " + formatVnd(v.getPriceVnd()) + ", còn " + v.getStockQuantity() + ")")
                            .collect(Collectors.joining("; "));
                    sb.append(", biến thể còn: ").append(hasText(activeList) ? activeList : "HẾT HÀNG");
                } else if (item.getAvailableVariants() != null && !item.getAvailableVariants().isEmpty()) {
                    sb.append(", còn: ").append(String.join("; ", item.getAvailableVariants()));
                }
                sb.append("\n");
            }
        }

        if (m3 != null && Boolean.TRUE.equals(m3.getOutOfStock())) {
            sb.append("- [TRẠNG THÁI TỒN KHO]: KHÁCH CHỌN BIẾN THỂ ĐANG HẾT HOẶC KHÔNG CÓ — BẮT BUỘC BÁO RÕ.\n");
        }
        if (m3 != null && m3.getEstimatedTotalVnd() != null && m3.getEstimatedTotalVnd() > 0) {
            sb.append("- Tạm tính hiện tại: ").append(formatVnd(m3.getEstimatedTotalVnd())).append("\n");
        }
        if (missingFields != null && !missingFields.isEmpty()) {
            sb.append("- Thông tin còn thiếu: ").append(String.join(", ", missingFields)).append("\n");
        }

        sb.append("- Chế độ gợi ý (").append(replyDraft.mode()).append(") tham chiếu: ").append(replyDraft.message());
        return sb.toString();
    }

    private String buildGroundedCommentPrompt(CommentReplyContext context, String deterministicReply) {
        StringBuilder sb = new StringBuilder();
        sb.append("[BÌNH LUẬN MỚI CỦA KHÁCH]\n")
                .append(safeTrim(context.rawCommentText()))
                .append("\n\n[DỮ LIỆU THẬT TỪ HỆ THỐNG]\n");
        if (hasText(context.productName()) || hasText(context.productSku())) {
            sb.append("- Sản phẩm: ").append(firstNonBlank(context.productName(), context.productSku()));
            if (hasText(context.productSku())) {
                sb.append(" (").append(context.productSku()).append(")");
            }
            if (context.postPriceVnd() != null && context.postPriceVnd() > 0) {
                sb.append(" | Giá: ").append(formatVnd(context.postPriceVnd()));
            }
            sb.append("\n");
        }
        if (hasText(context.postContent())) {
            sb.append("- Nội dung bài đăng: ").append(truncateForPrompt(context.postContent(), 350)).append("\n");
        }
        if (context.availableColors() != null && !context.availableColors().isEmpty()) {
            sb.append("- Màu còn bán: ").append(String.join(", ", context.availableColors())).append("\n");
        }
        if (context.availableSizes() != null && !context.availableSizes().isEmpty()) {
            sb.append("- Size còn bán: ").append(String.join("/", context.availableSizes())).append("\n");
        }
        if (hasText(context.existingOrderCode())) {
            sb.append("- Đơn hàng liên kết của khách: #").append(context.existingOrderCode())
                    .append(" (").append(safeTrim(context.existingOrderStatus())).append(")");
            if (hasText(context.existingOrderSummary())) {
                sb.append(" | SP: ").append(context.existingOrderSummary());
            }
            sb.append("\n");
        }
        if (context.alternativeProductSuggestions() != null && !context.alternativeProductSuggestions().isEmpty()) {
            sb.append("- Gợi ý mẫu khác đang còn hàng: ").append(String.join(", ", context.alternativeProductSuggestions())).append("\n");
        }
        if (hasText(context.unavailableVariantReason())) {
            sb.append("- [TRẠNG THÁI TỒN KHO]: ").append(context.unavailableVariantReason()).append("\n");
            if (context.availableVariants() != null && !context.availableVariants().isEmpty()) {
                sb.append("- Phân loại còn sẵn: ").append(String.join(", ", context.availableVariants())).append("\n");
            }
        }
        if (context.missingOrAmbiguousFields() != null && !context.missingOrAmbiguousFields().isEmpty()) {
            sb.append("- Thông tin còn thiếu: ").append(String.join(", ", context.missingOrAmbiguousFields())).append("\n");
        }
        sb.append("- Bản nháp tham chiếu: ").append(deterministicReply);
        return sb.toString();
    }

    private String extractM3FieldText(MultiTurnExtractResponse m3, String key) {
        if (m3 == null || m3.getFields() == null) {
            return null;
        }
        FieldResultResponse f = m3.getFields().get(key);
        if (f == null || f.getStatus() == FieldStatus.MISSING) {
            return null;
        }
        if (f.getNormalizedValue() != null && hasText(String.valueOf(f.getNormalizedValue()))) {
            return String.valueOf(f.getNormalizedValue()).trim();
        }
        return hasText(f.getValue()) ? f.getValue().trim() : null;
    }

    private String truncateForPrompt(String value, int maxChars) {
        if (!hasText(value)) {
            return "";
        }
        String singleLine = value.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= maxChars ? singleLine : singleLine.substring(0, maxChars) + "...";
    }

    private Product resolveProductBySku(String sku) {
        return !hasText(sku) ? null : productRepository.findBySkuWithCategory(sku.trim()).orElse(null);
    }

    private CatalogColor resolveCatalogColor(String colorValue, List<CatalogColor> colors) {
        if (!hasText(colorValue)) {
            return null;
        }
        String lookup = TextUtils.normalizeLookup(colorValue);
        for (CatalogColor color : colors) {
            if (color.getCode().equalsIgnoreCase(colorValue.trim())
                    || TextUtils.normalizeLookup(color.getName()).equals(lookup)) {
                return color;
            }
            for (String alias : catalogMapper.parseAliases(color.getAliasesJson())) {
                if (TextUtils.normalizeLookup(alias).equals(lookup)) {
                    return color;
                }
            }
        }
        return null;
    }

    private CatalogSize resolveCatalogSize(String sizeValue, List<CatalogSize> sizes) {
        if (!hasText(sizeValue)) {
            return null;
        }
        String trimmed = sizeValue.trim();
        for (CatalogSize size : sizes) {
            if (size.getCode().equalsIgnoreCase(trimmed)) {
                return size;
            }
        }
        return null;
    }

    private String buildCategorySummaryText() {
        List<Category> categories = categoryRepository.findAllByOrderByCategoryCodeAsc();
        if (categories.isEmpty()) {
            return "áo thun, sơ mi, polo, hoodie, áo khoác, sweater, ba lỗ";
        }
        return categories.stream().map(Category::getCategoryName).collect(Collectors.joining(", "));
    }

    private String buildColorTonesSuggestion(String rawValue) {
        String lookup = TextUtils.normalizeLookup(rawValue);
        List<CatalogColor> unambiguousColors = colorRepository.findAllByOrderByCodeAsc().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getAmbiguous()))
                .toList();
        List<String> matchingTones = unambiguousColors.stream()
                .map(CatalogColor::getName)
                .filter(name -> lookup.isEmpty() || TextUtils.normalizeLookup(name).contains(lookup))
                .limit(5)
                .toList();
        if (matchingTones.isEmpty()) {
            matchingTones = unambiguousColors.stream()
                    .map(CatalogColor::getName)
                    .limit(5)
                    .toList();
        }
        return String.join(", ", matchingTones);
    }

    private String buildCanonicalSizesText() {
        List<String> codes = sizeRepository.findAllByOrderByCodeAsc().stream()
                .filter(s -> !Boolean.TRUE.equals(s.getAmbiguous()))
                .map(CatalogSize::getCode)
                .toList();
        return codes.isEmpty() ? "S/M/L/XL/XXL/FREESIZE" : String.join("/", codes);
    }

    private boolean shouldTryLlmForSuggestion(Boolean useLlm, LlmOptionsRequest options) {
        if (Boolean.FALSE.equals(useLlm)) {
            return false;
        }
        if (options != null && "offline".equalsIgnoreCase(safeTrim(options.getProvider()))) {
            return false;
        }
        if (Boolean.TRUE.equals(useLlm)) {
            return true;
        }
        return options != null
                && (hasText(options.getApiKey())
                || (hasText(options.getProvider()) && !"auto".equalsIgnoreCase(options.getProvider().trim())));
    }

    private ResolvedProvider resolveProvider(LlmOptionsRequest options) {
        String requested = options != null ? safeTrim(options.getProvider()).toLowerCase(Locale.ROOT) : "";
        String overrideKey = options != null ? safeTrim(options.getApiKey()) : "";
        String overrideModel = options != null ? safeTrim(options.getModel()) : "";

        if (PROVIDER_GEMINI.equals(requested) || requested.isEmpty() || "auto".equals(requested)) {
            String key = hasText(overrideKey) ? overrideKey : safeTrim(geminiApiKey);
            if (hasText(key)) {
                return new ResolvedProvider(true, PROVIDER_GEMINI, key, hasText(overrideModel) ? overrideModel : geminiModel, null);
            }
            if (PROVIDER_GEMINI.equals(requested)) {
                return new ResolvedProvider(false, PROVIDER_OFFLINE, null, null, "Chưa cấu hình GEMINI_API_KEY.");
            }
        }

        if (PROVIDER_OPENAI.equals(requested) || requested.isEmpty() || "auto".equals(requested)) {
            String key = hasText(overrideKey) ? overrideKey : safeTrim(openaiApiKey);
            if (hasText(key)) {
                return new ResolvedProvider(true, PROVIDER_OPENAI, key, hasText(overrideModel) ? overrideModel : openaiModel, null);
            }
            if (PROVIDER_OPENAI.equals(requested)) {
                return new ResolvedProvider(false, PROVIDER_OFFLINE, null, null, "Chưa cấu hình OPENAI_API_KEY.");
            }
        }

        return new ResolvedProvider(false, PROVIDER_OFFLINE, null, null, "Chưa cấu hình API key cho Gemini hoặc OpenAI.");
    }

    private LlmPreprocessResponse buildOfflineNormalizeResponse(
            VietnameseTextNormalizer.Result offline,
            String note,
            String fallbackReason) {
        return LlmPreprocessResponse.builder()
                .originalText(offline.rawText())
                .normalizedText(offline.normalizedText())
                .changed(offline.changed())
                .providerUsed(PROVIDER_OFFLINE)
                .spanSourceMode(SpanSourceMode.ORIGINAL)
                .offsetMap(offline.offsetMap())
                .cached(false)
                .note(note)
                .fallbackReason(fallbackReason)
                .build();
    }

    private String buildNormCacheKey(String provider, String model, String text) {
        return "llm:norm:" + CustomerMeasurementHelper.sha256Hex(provider + "|" + model + "|" + text);
    }

    private Optional<LlmPreprocessResponse> readCachedNormalization(String cacheKey, VietnameseTextNormalizer.Result offline) {
        try {
            Optional<LlmPreprocessResponse> cached = redisService.getOptional(cacheKey, new TypeReference<>() {});
            if (cached.isPresent()) {
                LlmPreprocessResponse item = cached.get();
                item.setCached(true);
                item.setOriginalText(offline.rawText());
                return Optional.of(item);
            }
        } catch (Exception ex) {
            log.debug("LLM Redis cache read skipped: {}", ex.getMessage());
        }
        return Optional.empty();
    }

    private void writeCachedNormalization(String cacheKey, LlmPreprocessResponse response) {
        try {
            redisService.saveWithTTL(cacheKey, response, cacheTtlHours, TimeUnit.HOURS);
        } catch (Exception ex) {
            log.debug("LLM Redis cache write skipped: {}", ex.getMessage());
        }
    }

    private String cleanLlmPlainText(String raw) {
        return CustomerMeasurementHelper.cleanLlmPlainText(raw);
    }

    private String formatVnd(Integer amount) {
        return CustomerMeasurementHelper.formatVnd(amount);
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (hasText(v)) {
                return v.trim();
            }
        }
        return "";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private record QuestionFocus(
            boolean explicitQuestion,
            boolean asksPrice,
            boolean asksAvailability,
            boolean asksSizeAdvice,
            boolean asksMaterial,
            boolean asksShipping,
            boolean asksPhotos,
            Integer weightKg,
            Integer heightCm,
            String askedColor,
            String askedSize
    ) {
        static QuestionFocus empty() {
            return new QuestionFocus(false, false, false, false, false, false, false, null, null, null, null);
        }

        boolean hasSpecificQuestion() {
            return explicitQuestion || asksPrice || asksAvailability || asksSizeAdvice
                    || asksMaterial || asksShipping || asksPhotos;
        }

        boolean hasNonOrderSideQuestion() {
            return asksPrice || asksSizeAdvice || asksMaterial || asksShipping || asksPhotos;
        }
    }

    private record ResolvedProvider(
            boolean available,
            String provider,
            String apiKey,
            String model,
            String reason
    ) {
    }

    private record IntentAnalysis(String code, String label) {
    }

    private record ReplyDraft(String mode, String message) {
    }
}
