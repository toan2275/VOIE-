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
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.CategoryRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.LlmAssistantService;
import com.example.voie.service.LlmProviderClient;
import com.example.voie.service.RedisService;
import com.example.voie.utils.LlmOutputGuard;
import com.example.voie.utils.TextUtils;
import com.example.voie.utils.VietnameseTextNormalizer;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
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
            Bạn là nhân viên CSKH chuyên nghiệp của shop thời trang áo VOIE.
            Hãy viết lại câu nhắn phản hồi khách hàng dưới đây cho lịch sự, tự nhiên, ngắn gọn, thân thiện kiểu "Dạ ... ạ!".
            Quy tắc BẮT BUỘC: giữ nguyên chính xác mọi số điện thoại, địa chỉ, sản phẩm, số lượng, tổng tiền (nếu có) và không bịa thêm ưu đãi hay tự chốt đơn.
            Chỉ trả về DUY NHẤT nội dung tin nhắn gửi khách.
            """;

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
        List<String> customerMessages = turns.stream()
                .filter(t -> t != null && hasText(t.getText()))
                .filter(t -> !hasText(t.getSender()) || "CUSTOMER".equalsIgnoreCase(t.getSender().trim()))
                .map(t -> textNormalizer.normalize(t.getText()).normalizedText())
                .toList();

        String joinedCustomerNorm = String.join(" ", customerMessages);
        String lookupText = TextUtils.normalizeLookup(joinedCustomerNorm);

        List<Product> activeProducts = productRepository.findAllActiveWithCategory();
        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();

        List<ProductAdviceItemResponse> adviceList = buildProductAdvice(activeProducts, allColors, lookupText, m3Extraction);
        IntentAnalysis intent = classifyCustomerIntent(lookupText, m3Extraction);
        List<String> missingFields = collectMissingAndAmbiguousFields(m3Extraction);
        String summary = buildConversationSummary(request.getCustomerName(), adviceList, missingFields, intent, m3Extraction);
        ReplyDraft replyDraft = buildSuggestedReply(request.getCustomerName(), adviceList, missingFields, intent, m3Extraction);

        String providerUsed = PROVIDER_OFFLINE;
        String fallbackReason = null;
        String finalReply = replyDraft.message();

        if (shouldTryLlmForSuggestion(request.getUseLlm(), request.getLlm())) {
            ResolvedProvider target = resolveProvider(request.getLlm());
            if (target.available()) {
                try {
                    String polished = cleanLlmPlainText(llmProviderClient.generateCompletion(
                            target.provider(),
                            target.apiKey(),
                            target.model(),
                            CSKH_POLISH_SYSTEM_PROMPT,
                            "Ngữ cảnh tóm tắt: " + summary + "\nViết lại câu phản hồi khách hàng sau cho lịch sự, tự nhiên (giữ nguyên thông số sản phẩm, giá, tồn kho, SĐT và tổng tiền):\n" + finalReply
                    ));
                    if (hasText(polished)) {
                        finalReply = polished;
                        providerUsed = target.provider();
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
        String deterministicReply = switch (context.intent() == null ? CommentIntent.GENERAL_CHAT : context.intent()) {
            case OUT_OF_CATALOG -> String.format(
                    "Dạ chào %s, hiện VOIE chuyên các dòng áo và chưa kinh doanh mặt hàng này ạ. Mình tham khảo %s hoặc các mẫu áo khác của shop nhé ạ!",
                    authorGreeting, productLabel);
            case ORDER_INTENT -> {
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
                String priceText = context.postPriceVnd() != null && context.postPriceVnd() > 0
                        ? " giá " + formatVnd(context.postPriceVnd())
                        : "";
                String colorsText = context.availableColors() != null && !context.availableColors().isEmpty()
                        ? " gồm các màu " + String.join(", ", context.availableColors())
                        : "";
                String sizesText = context.availableSizes() != null && !context.availableSizes().isEmpty()
                        ? ", size " + String.join("/", context.availableSizes())
                        : "";
                yield String.format(
                        "Dạ chào %s, %s%s%s%s ạ. Mình muốn lấy màu/size nào để em lên đơn giúp mình nhé!",
                        authorGreeting, productLabel, priceText, colorsText, sizesText);
            }
            case GENERAL_CHAT -> String.format(
                    "Dạ chào %s, cảm ơn mình đã quan tâm tới %s của shop VOIE ạ! Cần tư vấn thêm về màu sắc hay chọn size mình cứ nhắn em nhé.",
                    authorGreeting, productLabel);
        };

        if (options != null && hasText(options.getProvider()) && !"offline".equalsIgnoreCase(options.getProvider().trim())) {
            ResolvedProvider target = resolveProvider(options);
            if (target.available()) {
                try {
                    String polished = cleanLlmPlainText(llmProviderClient.generateCompletion(
                            target.provider(),
                            target.apiKey(),
                            target.model(),
                            CSKH_POLISH_SYSTEM_PROMPT,
                            "Viết lại tự nhiên hơn bình luận phản hồi khách sau:\n" + deterministicReply
                    ));
                    if (hasText(polished)) {
                        return new CommentReplyGenerationResult(polished, target.provider(), null);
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
                    .outOfStock(!variants.isEmpty() && totalStock <= 0)
                    .build());
        }
        return advice;
    }

    private IntentAnalysis classifyCustomerIntent(String lookupText, MultiTurnExtractResponse m3) {
        if (m3 != null && Boolean.TRUE.equals(m3.getCancelIntentDetected())) {
            return new IntentAnalysis("CANCEL_INTENT", "Khách có ý định hủy hoặc ngừng đặt đơn");
        }
        if (m3 != null && m3.getOverrideHistory() != null && !m3.getOverrideHistory().isEmpty()) {
            return new IntentAnalysis("CHANGE_REQUEST", "Khách thay đổi mẫu/màu/size hoặc thông tin giao hàng");
        }
        if (lookupText.contains("huy don") || lookupText.contains("khong lay nua")) {
            if (!lookupText.contains("dung huy") && !lookupText.contains("khong huy")) {
                return new IntentAnalysis("CANCEL_INTENT", "Khách có ý định hủy hoặc ngừng đặt đơn");
            }
        }
        boolean hasQuestionCue = lookupText.contains("?")
                || lookupText.contains("khong")
                || lookupText.contains("bao nhieu")
                || lookupText.contains("gia")
                || lookupText.contains("tu van")
                || lookupText.contains("chat lieu")
                || lookupText.contains("con hang");
        if (m3 != null && m3.getFields() != null) {
            FieldResultResponse itemField = m3.getFields().get("ITEM");
            if (itemField != null && itemField.getStatus() == FieldStatus.OUT_OF_CATALOG) {
                return new IntentAnalysis("OUT_OF_CATALOG", "Khách hỏi mặt hàng ngoài danh mục áo VOIE");
            }
            FieldResultResponse phoneField = m3.getFields().get("PHONE");
            FieldResultResponse qtyField = m3.getFields().get("QTY");
            if (!hasQuestionCue
                    && ((phoneField != null && phoneField.getStatus() == FieldStatus.FOUND)
                    || (qtyField != null && qtyField.getStatus() == FieldStatus.FOUND))) {
                return new IntentAnalysis("ORDER_INTENT", "Khách đang đặt hàng hoặc cung cấp thông tin giao nhận");
            }
        }
        if (hasQuestionCue) {
            return new IntentAnalysis("PRODUCT_INQUIRY", "Khách đang hỏi thông tin sản phẩm, màu/size, giá hoặc tồn kho");
        }
        if (lookupText.contains("doi sang") || lookupText.contains("sua lai") || lookupText.contains("nham")) {
            return new IntentAnalysis("CHANGE_REQUEST", "Khách yêu cầu điều chỉnh lựa chọn sản phẩm/thông tin");
        }
        return new IntentAnalysis("ORDER_INTENT", "Khách đang trao đổi thông tin đặt mua sản phẩm");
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
            String customerName,
            List<ProductAdviceItemResponse> advice,
            List<String> missing,
            IntentAnalysis intent,
            MultiTurnExtractResponse m3) {
        String who = hasText(customerName) ? "Khách " + customerName.trim() : "Khách hàng";
        String itemDesc = advice.isEmpty()
                ? "chưa xác định rõ mẫu áo SKU"
                : advice.stream()
                        .map(a -> a.getProductName() + " (" + a.getSku() + ")")
                        .collect(Collectors.joining(", "));
        if ("CANCEL_INTENT".equals(intent.code())) {
            return who + " báo muốn hủy/ngừng lấy đơn; cần nhân viên xác nhận lại trực tiếp.";
        }
        if (m3 != null && "READY".equals(m3.getOrderStatus()) && missing.isEmpty()) {
            String totalPart = m3.getEstimatedTotalVnd() != null ? ", tạm tính " + formatVnd(m3.getEstimatedTotalVnd()) : "";
            return who + " đã cung cấp đủ thông tin cho " + itemDesc + totalPart + " — sẵn sàng xin khách chốt và tạo đơn nháp.";
        }
        String missingPart = missing.isEmpty() ? "" : "; còn thiếu/cần xác nhận: " + String.join(", ", missing);
        return who + " đang quan tâm " + itemDesc + missingPart + ".";
    }

    private ReplyDraft buildSuggestedReply(
            String customerName,
            List<ProductAdviceItemResponse> advice,
            List<String> missing,
            IntentAnalysis intent,
            MultiTurnExtractResponse m3) {
        String greet = hasText(customerName) ? "anh/chị " + customerName.trim() : "mình";

        if ("CANCEL_INTENT".equals(intent.code())) {
            return new ReplyDraft("CANCEL_CONFIRM",
                    String.format("Dạ chào %s, em đã nhận được yêu cầu hủy/ngưng đơn của mình ạ. Em xin phép xác nhận lại lần nữa để cập nhật trạng thái đơn trên hệ thống cho mình nhé ạ!", greet));
        }

        if (m3 != null && m3.getFields() != null) {
            FieldResultResponse itemField = m3.getFields().get("ITEM");
            if (itemField != null && itemField.getStatus() == FieldStatus.OUT_OF_CATALOG) {
                return new ReplyDraft("OUT_OF_CATALOG",
                        buildFollowUpQuestionTemplate("ITEM", "OUT_OF_CATALOG", itemField.getValue(), customerName, null));
            }
            if (Boolean.TRUE.equals(m3.getOutOfStock()) && m3.getLineItems() != null) {
                List<String> stockNotes = m3.getLineItems().stream()
                        .map(LineOrderItemResponse::getStockWarning)
                        .filter(this::hasText)
                        .toList();
                String alt = advice.isEmpty() || advice.get(0).getAvailableVariants().isEmpty()
                        ? ""
                        : " Hiện mẫu này bên em có sẵn: " + String.join(", ", advice.get(0).getAvailableVariants()) + ".";
                return new ReplyDraft("OUT_OF_STOCK_NOTICE",
                        String.format("Dạ chào %s, %s.%s Mình xem đổi sang phân loại còn hàng giúp em nhé ạ!",
                                greet, stockNotes.isEmpty() ? "phân loại mình chọn hiện chưa đủ hàng sẵn" : String.join("; ", stockNotes), alt));
            }
            if ("READY".equals(m3.getOrderStatus()) && missing.isEmpty() && m3.getLineItems() != null && !m3.getLineItems().isEmpty()) {
                SuggestQuestionRequest req = SuggestQuestionRequest.builder()
                        .field("ORDER")
                        .status("ALL_FOUND")
                        .customerName(customerName)
                        .phone(m3.getFields().get("PHONE") != null ? String.valueOf(m3.getFields().get("PHONE").getNormalizedValue()) : null)
                        .shippingAddress(m3.getFields().get("ADDR") != null ? m3.getFields().get("ADDR").getValue() : null)
                        .deliveryTime(m3.getFields().get("TIME") != null && m3.getFields().get("TIME").getNormalizedValue() != null
                                ? String.valueOf(m3.getFields().get("TIME").getNormalizedValue()) : null)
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
                return new ReplyDraft(confirmResp.getMode(), confirmResp.getQuestion());
            }

            if ("PRODUCT_INQUIRY".equals(intent.code()) && !advice.isEmpty()) {
                ProductAdviceItemResponse top = advice.get(0);
                String priceText = top.getMinPriceVnd() != null && top.getMinPriceVnd() > 0
                        ? " giá " + formatVnd(top.getMinPriceVnd()) : "";
                String variantsText = top.getAvailableVariants().isEmpty()
                        ? "hiện đang tạm hết hàng sẵn"
                        : "đang còn sẵn: " + String.join(", ", top.getAvailableVariants());
                String askMissing = missing.isEmpty()
                        ? "Mình muốn đặt mẫu/số lượng thế nào để em lên đơn nháp cho mình ạ?"
                        : "Để em hỗ trợ lên đơn chuẩn, mình cho em xin thêm " + String.join(", ", missing) + " nhé ạ!";
                return new ReplyDraft("PRODUCT_ADVICE",
                        String.format("Dạ chào %s, mẫu %s (%s)%s %s ạ. %s",
                                greet, top.getProductName(), top.getSku(), priceText, variantsText, askMissing));
            }

            // Pick highest-priority missing or ambiguous field for CSKH follow-up
            for (String fKey : List.of("ITEM", "ATTR_COLOR", "ATTR_SIZE", "QTY", "PHONE", "ADDR")) {
                FieldResultResponse f = m3.getFields().get(fKey);
                if (f != null && f.getStatus() != FieldStatus.FOUND) {
                    String q = buildFollowUpQuestionTemplate(fKey, f.getStatus().name(), f.getValue(), customerName,
                            !advice.isEmpty() ? advice.get(0).getSku() : null);
                    return new ReplyDraft("FOLLOW_UP", q);
                }
            }
        }

        return new ReplyDraft("GENERAL_SUPPORT",
                String.format("Dạ chào %s, shop VOIE rất vui được hỗ trợ mình ạ! Mình đang quan tâm mẫu áo nào hay cần em kiểm tra màu/size nào ạ?", greet));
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
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest((provider + "|" + model + "|" + text).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return "llm:norm:" + hex;
        } catch (Exception ex) {
            return "llm:norm:" + Integer.toHexString((provider + model + text).hashCode());
        }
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
        if (!hasText(raw)) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return TextUtils.toNfc(trimmed);
    }

    private String formatVnd(Integer amount) {
        if (amount == null) {
            return "0đ";
        }
        NumberFormat nf = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"));
        return nf.format(amount) + "đ";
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
