package com.example.voie.nlp;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.response.EvidenceSpanResponse;
import com.example.voie.entity.dto.response.ExtractionWarningResponse;
import com.example.voie.entity.dto.response.FieldResultResponse;
import com.example.voie.entity.dto.response.LineOrderItemResponse;
import com.example.voie.entity.dto.response.LlmPreprocessResponse;
import com.example.voie.entity.dto.response.SpanItemResponse;
import com.example.voie.entity.enums.EntityLabel;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.entity.enums.SpanSourceMode;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.LlmAssistantService;
import com.example.voie.utils.TextUtils;
import com.example.voie.utils.VietnameseTextNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * M3 Hybrid Order Extraction Engine:
 * Combines Module 2 text normalization + Live Catalog Lexicon/Fuzzy Matcher +
 * Structural VN Regex & Context Rules + Overlap Resolution + Zero Hallucination + Variant Linking.
 */
@Component
@RequiredArgsConstructor
public class HybridOrderExtractor {

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)(?:\\+?84|0)(?:[.\\-\\s]?\\d){7,10}(?!\\d)"
    );
    private static final Pattern VALID_VN_PHONE_PATTERN = Pattern.compile("^0[35789]\\d{8}$");

    private static final Pattern PRICE_NOTE_PATTERN = Pattern.compile(
            "(?<!\\d)(\\d{1,4}(?:[.,]\\d{3})*)\\s*(k|nghìn|nghin|ngàn|ngan|đ|vnd|tr\\d?)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern EXPLICIT_SIZE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:size|sz|cỡ|co|form)\\s+(xxl|2xl|3xl|xl|xs|s|m|l|freesize|free\\s*size|fs|vừa|vua|lớn|lon|nhỏ|nho)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern STANDALONE_MULTI_SIZE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(freesize|free\\s*size|xxl|2xl|3xl|xl)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern STANDALONE_SINGLE_SIZE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])([sml]|fs)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern TIME_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])("
                    + "(?:(?:trước|truoc|trc|sau|tầm|tam|khoảng|khoang|lúc|luc)\\s+)?\\d{1,2}\\s*(?:h|giờ|gio|g)(?:\\s*\\d{1,2}\\s*(?:p|phút|phut)?)?(?:\\s*(?:sáng|sang|trưa|trua|chiều|chieu|ch|tối|toi))?"
                    + "|(?:sáng|sang|trưa|trua|chiều|chieu|ch|tối|toi)\\s+(?:hôm\\s+nay|hom\\s+nay|hnay|nay|mai|mốt|mot|thứ\\s*[2-7]|thu\\s*[2-7]|t[2-7]|chủ\\s+nhật|chu\\s+nhat|cn)"
                    + "|(?:hôm\\s+nay|hom\\s+nay|hnay|ngày\\s+mai|ngay\\s+mai|giờ\\s+hành\\s+chính|gio\\s+hanh\\s+chinh|cuối\\s+tuần|cuoi\\s+tuan|trong\\s+ngày|trong\\s+ngay|thứ\\s+[2-7]|thu\\s+[2-7]|chủ\\s+nhật|chu\\s+nhat)"
                    + ")(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern QTY_WITH_UNIT_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(\\d{1,2}|một|mot|hai|ba|bốn|bon|năm|nam|sáu|sau|bảy|bay|tám|tam|chín|chin|mười|muoi)\\s+(cái|cai|chiếc|chiec|áo|ao|bộ|bo|mẫu|set|c)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern QTY_SHORTHAND_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:(?:sl|số\\s+lượng|so\\s+luong)\\s*[:\\-]?\\s*(\\d{1,2})|(\\d{1,2})\\s*x|x\\s*(\\d{1,2}))(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern QTY_BARE_NUMBER_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}/.-])(\\d{1,2})(?![\\p{L}\\p{N}/.-])"
    );
    private static final int MAX_REASONABLE_QTY = 30;
    private static final int MAX_QTY_ATTR_GAP_CHARS = 8;

    private static final Set<String> QTY_CUE_VERBS = Set.of(
            "lay", "dat", "mua", "cho", "them", "thanh", "chot", "gui", "ship", "order", "book"
    );
    private static final Set<String> QTY_PRONOUN_BRIDGES = Set.of(
            "em", "e", "minh", "mk", "mh", "toi", "tui", "anh", "a", "chi", "c", "shop", "giup", "dum", "ho"
    );
    private static final Set<String> QTY_NEXT_ATTR_BRIDGES = Set.of(
            "", "mau", "color", "size", "sz", "co"
    );

    private static final Pattern NAME_EXPLICIT_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:tên|ten|người\\s+nhận|nguoi\\s+nhan|khách\\s+nhận|khach\\s+nhan)\\s*[:\\-]?\\s*([\\p{L}]{2,15}(?:\\s+[\\p{L}]{2,15}){0,3})(?=[,.;\\n]|\\s+(?:sđt|sdt|số|so|địa|dia|dc|đc|giao|ship)\\b|$)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern NAME_HONORIFIC_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(anh|chị|chi|chú|chu|cô|co|em|bạn|ban)\\s+([\\p{Lu}][\\p{L}]{1,15}(?:\\s+[\\p{Lu}][\\p{L}]{1,15}){0,2})(?![\\p{L}\\p{N}])",
            Pattern.UNICODE_CASE
    );
    private static final Pattern NAME_FOR_CUED_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:dùm|dum|gửi\\s+cho|gui\\s+cho)\\s+(anh\\s+[\\p{L}]{2,15}|chị\\s+[\\p{L}]{2,15}|chi\\s+[\\p{L}]{2,15}|[\\p{Lu}][\\p{L}]{1,15}(?:\\s+[\\p{Lu}][\\p{L}]{1,15}){0,1})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern STRONG_ADDR_CUE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(địa\\s+chỉ\\s*:?|dia\\s+chi\\s*:?|đ/c\\s*:?|giao\\s+về|giao\\s+tới|giao\\s+tại|giao\\s+ở|giao\\s+đến|ship\\s+về|ship\\s+tới|ship\\s+tại|ship\\s+đến|gửi\\s+về|gui\\s+ve|nhận\\s+tại|nhan\\s+tai|nhận\\s+ở|nhan\\s+o|ở\\s+tại|o\\s+tai|tới|toi|về|ve)(?=\\s)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern WEAK_ADDR_CUE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(giao|ship)(?=\\s)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern WEAK_ADDR_BEFORE_BLOCKER = Pattern.compile(
            "(?:phi|phí|tien|tiền|gia|giá|mien|miễn)\\s+$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern WEAK_ADDR_AFTER_BLOCKER = Pattern.compile(
            "^(?:cho|em|e|minh|mk|anh|a|chi|c|giup|dum|ho|the\\s+nao|sao|bao\\s+nhieu|bn|bnh|may|nhieu|khong|ko|k|duoc|dc|nhanh|lau|cod|mat|cham)\\b"
    );
    private static final Pattern ADDR_STRUCT_START_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])((?:số\\s+|so\\s+|sn\\s+)?\\d{1,5}(?:/\\d{1,4})*[a-z]?\\s+[\\p{L}]{2,}|ngõ\\s+\\d+|ngo\\s+\\d+|hẻm\\s+\\d+|hem\\s+\\d+|đường\\s+[\\p{L}]+|duong\\s+[\\p{L}]+)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Pattern CANCEL_POSITIVE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(hủy\\s+đơn(?:\\s+giúp\\s*(?:mình|em|tôi|shop))?|huỷ\\s+đơn(?:\\s+giúp\\s*(?:mình|em|tôi|shop))?|hủy\\s+giúp\\s*(?:mình|em|tôi)|huỷ\\s+giúp\\s*(?:mình|em|tôi)|không\\s+đặt\\s+nữa|ko\\s+đặt\\s+nữa|k\\s+đặt\\s+nữa|thôi\\s+không\\s+lấy\\s+nữa|thôi\\s+ko\\s+lấy\\s+nữa|không\\s+lấy\\s+nữa|ko\\s+lấy\\s+nữa|không\\s+mua\\s+nữa|ko\\s+mua\\s+nữa|bỏ\\s+đơn|hủy\\s+nhé|huỷ\\s+nhé)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern RETURN_POSITIVE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(trả\\s+hàng|tra\\s+hang|trả\\s+lại\\s+hàng|tra\\s+lai\\s+hang|trả\\s+lại\\s+đơn|tra\\s+lai\\s+don|trả\\s+lại\\s+áo|tra\\s+lai\\s+ao|hoàn\\s+hàng|hoan\\s+hang|hoàn\\s+tiền|hoan\\s+tien|gửi\\s+trả|gui\\s+tra|muốn\\s+trả|muon\\s+tra|cho\\s+(?:em|mình|anh|chị|tôi)\\s+trả|đổi\\s+trả|doi\\s+tra|hàng\\s+bị\\s+lỗi|hang\\s+bi\\s+loi|hàng\\s+lỗi|hang\\s+loi|giao\\s+nhầm|giao\\s+sai)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern RETURN_POLICY_ONLY_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(chính\\s+sách\\s+đổi\\s+trả|chinh\\s+sach\\s+doi\\s+tra|quy\\s+định\\s+đổi\\s+trả|quy\\s+dinh\\s+doi\\s+tra|có\\s+được\\s+đổi\\s+trả|co\\s+duoc\\s+doi\\s+tra|hỗ\\s+trợ\\s+đổi\\s+trả|ho\\s+tro\\s+doi\\s+tra|đổi\\s+trả\\s+thế\\s+nào|doi\\s+tra\\s+the\\s+nao|đổi\\s+trả\\s+như\\s+nào|doi\\s+tra\\s+nhu\\s+nao)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern EXCHANGE_POSITIVE_PATTERN = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(đổi\\s+sang|doi\\s+sang|đổi\\s+qua|doi\\s+qua|đổi\\s+thành|doi\\s+thanh|đổi\\s+mẫu|doi\\s+mau|đổi\\s+áo\\s+khác|doi\\s+ao\\s+khac|đổi\\s+cái\\s+khác|doi\\s+cai\\s+khac|đặt\\s+sang\\s+mẫu|dat\\s+sang\\s+mau|đặt\\s+sang|dat\\s+sang|đặt\\s+lại\\s+mẫu|dat\\s+lai\\s+mau|lấy\\s+sang|lay\\s+sang|chuyển\\s+sang\\s+mẫu|chuyen\\s+sang\\s+mau|sang\\s+mẫu\\s+khác|sang\\s+mau\\s+khac|lấy\\s+mẫu\\s+khác|lay\\s+mau\\s+khac|lấy\\s+cái\\s+khác|lay\\s+cai\\s+khac|thay\\s+bằng|thay\\s+bang|đổi\\s+đơn\\s+sang|doi\\s+don\\s+sang)(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    private static final Pattern CANCEL_NEGATION_BEFORE = Pattern.compile(
            "(đừng|dung|không|khong|ko|chưa|chua)\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    private static final Map<String, Integer> WORD_NUMBERS = Map.ofEntries(
            Map.entry("một", 1), Map.entry("mot", 1),
            Map.entry("hai", 2),
            Map.entry("ba", 3),
            Map.entry("bốn", 4), Map.entry("bon", 4),
            Map.entry("năm", 5), Map.entry("nam", 5),
            Map.entry("sáu", 6), Map.entry("sau", 6),
            Map.entry("bảy", 7), Map.entry("bay", 7),
            Map.entry("tám", 8), Map.entry("tam", 8),
            Map.entry("chín", 9), Map.entry("chin", 9),
            Map.entry("mười", 10), Map.entry("muoi", 10)
    );

    private static final Set<String> ADDRESS_PREV_BLOCKERS = Set.of(
            "so", "sn", "ngo", "hem", "ngach", "kiet", "to", "lo", "tang", "lau", "phong", "can",
            "quan", "q", "phuong", "p", "f", "duong", "pho", "dia", "chi", "dc", "giao", "ve", "ship", "toi"
    );

    private static final Set<String> GENERIC_SHORT_ADDRESS_TOKENS = Set.of(
            "hn", "ha noi", "hcm", "tp hcm", "tphcm", "sg", "sai gon", "da nang", "dn", "hai phong", "can tho",
            "q1", "q2", "q3", "q4", "q5", "q6", "q7", "q8", "q9", "q10", "q11", "q12"
    );

    private static final Set<String> NON_NAME_STOP_WORDS = Set.of(
            "ao", "quan", "vay", "giay", "den", "trang", "xanh", "size", "sz", "mau", "nhieu", "gia",
            "ship", "giao", "nhan", "shop", "ad", "inbox", "freeship", "ha", "noi", "hcm", "sai", "gon",
            "thanh", "xuan", "nguyen", "trai", "le", "loi", "phuong", "duong"
    );

    private final LlmAssistantService llmAssistantService;
    private final VietnameseTextNormalizer normalizer;
    private final CatalogLexiconMatcher catalogMatcher;
    private final CatalogVariantResolver variantResolver;
    private final ProductVariantRepository variantRepository;

    public record VariantSlice(
            String colorCode,
            String colorDisplay,
            FieldStatus colorStatus,
            String colorAmbiguousReason,
            String sizeCode,
            String sizeDisplay,
            FieldStatus sizeStatus,
            String sizeAmbiguousReason,
            Integer qty,
            FieldStatus qtyStatus
    ) {
    }

    public record TurnAnalysis(
            String originalText,
            String targetText,
            SpanSourceMode spanSourceMode,
            LlmPreprocessResponse llmPreprocess,
            List<SpanItemResponse> resolvedSpans,
            Map<EntityLabel, SpanItemResponse> primaryByLabel,
            Map<String, FieldResultResponse> fields,
            List<VariantSlice> variantSlices,
            String matchedItemSku,
            String matchedItemCategoryCode,
            String matchedItemText,
            String matchedItemNormalized,
            FieldStatus matchedItemStatus,
            String matchedItemAmbiguousReason,
            boolean cancelIntentDetected,
            EvidenceSpanResponse cancelEvidenceSpan,
            boolean returnIntentDetected,
            EvidenceSpanResponse returnEvidenceSpan,
            boolean exchangeIntentDetected,
            EvidenceSpanResponse exchangeEvidenceSpan
    ) {
    }

    public TurnAnalysis analyzeMessage(
            String rawText,
            boolean useLlm,
            LlmOptionsRequest llmOptions,
            CatalogLexiconMatcher.Snapshot snapshot,
            String turnId,
            String expectedSlotFromStaff) {
        String safeRaw = rawText == null ? "" : rawText;
        LlmPreprocessResponse preprocess = llmAssistantService.normalizeMixedSlang(safeRaw, useLlm, llmOptions);
        SpanSourceMode spanMode = preprocess.getSpanSourceMode() != null
                ? preprocess.getSpanSourceMode()
                : SpanSourceMode.ORIGINAL;

        String normText = preprocess.getNormalizedText() != null ? preprocess.getNormalizedText() : TextUtils.toNfc(safeRaw);
        List<TextUtils.Token> normTokens = TextUtils.tokenizeWithOffsets(normText);

        List<Candidate> candidates = new ArrayList<>();

        // 1. High-precision structural regexes: PHONE, PRICE_NOTE, ATTR_SIZE, TIME
        collectPhoneCandidates(normText, candidates);
        collectPriceCandidates(normText, candidates);
        collectSizeCandidates(normText, normTokens, snapshot, expectedSlotFromStaff, candidates);
        collectTimeCandidates(normText, candidates);

        // 2. Catalog Lexicon & Fuzzy Matching: ITEM & ATTR_COLOR
        List<CatalogLexiconMatcher.CatalogMatch> catalogMatches = catalogMatcher.findMatches(
                normText, normTokens, snapshot, expectedSlotFromStaff);
        boolean hasColorMatch = false;
        for (CatalogLexiconMatcher.CatalogMatch match : catalogMatches) {
            if (match.label() == EntityLabel.ATTR_COLOR) {
                hasColorMatch = true;
                int adjStart = match.start();
                String adjText = match.text();
                String lowerText = TextUtils.toNfc(adjText).toLowerCase(Locale.ROOT);
                // Exclude leading "màu " unless it's an ambiguous standalone descriptor
                if ((lowerText.startsWith("màu ") || lowerText.startsWith("mau ")) && match.status() == FieldStatus.FOUND) {
                    int spaceIdx = adjText.indexOf(' ');
                    if (spaceIdx > 0 && adjStart + spaceIdx + 1 < match.end()) {
                        adjStart += spaceIdx + 1;
                        adjText = normText.substring(adjStart, match.end());
                    }
                }
                candidates.add(new Candidate(
                        EntityLabel.ATTR_COLOR,
                        adjStart,
                        match.end(),
                        adjText,
                        match.normalizedValue(),
                        match.status(),
                        match.ambiguousReason(),
                        match.code(),
                        null,
                        match.confidence(),
                        match.exactMatch() ? 2 : 3
                ));
            } else {
                candidates.add(new Candidate(
                        match.label(),
                        match.start(),
                        match.end(),
                        match.text(),
                        match.normalizedValue(),
                        match.status(),
                        match.ambiguousReason(),
                        match.code(),
                        match.categoryCode(),
                        match.confidence(),
                        match.exactMatch() ? 2 : 3
                ));
            }
        }

        if (!hasColorMatch) {
            variantResolver.findExplicitUnlistedColorSpan(normText).ifPresent(unlisted ->
                    candidates.add(new Candidate(
                            EntityLabel.ATTR_COLOR,
                            unlisted.start(),
                            unlisted.end(),
                            unlisted.text(),
                            null,
                            FieldStatus.AMBIGUOUS,
                            "Màu \"" + unlisted.text() + "\" không có trong bảng màu chuẩn của shop",
                            null,
                            null,
                            0.90,
                            3
                    ))
            );
        }

        // Resolve structural + catalog spans first so QTY/NAME/ADDR don't collide with phones/prices/items
        List<Candidate> firstPassResolved = resolveOverlaps(candidates);

        // 3. QTY first so bare/unit quantities aren't swallowed by weak "giao ..." prefixes
        List<Candidate> secondPass = new ArrayList<>(firstPassResolved);
        collectQuantityCandidates(normText, normTokens, firstPassResolved, expectedSlotFromStaff, secondPass);
        List<Candidate> withQtyResolved = resolveOverlaps(secondPass);

        collectNameCandidates(normText, withQtyResolved, secondPass);
        collectAddressCandidates(normText, withQtyResolved, expectedSlotFromStaff, secondPass);

        List<Candidate> finalNormCandidates = resolveOverlaps(secondPass);

        // Return, exchange & cancel intent checks (exchange takes priority over generic cancel phrase)
        EvidenceSpanResponse returnSpan = detectReturnIntent(normText, safeRaw, spanMode, preprocess, turnId);
        EvidenceSpanResponse exchangeSpan = detectCueEvidenceSpan(
                EXCHANGE_POSITIVE_PATTERN, null, normText, safeRaw, spanMode, preprocess, turnId);
        EvidenceSpanResponse cancelSpan = detectCancelIntent(
                normText, safeRaw, spanMode, preprocess, turnId, exchangeSpan != null || returnSpan != null);

        // Project spans according to span_source_mode (BR-3.1)
        String spanTargetText = spanMode == SpanSourceMode.NORMALIZED ? normText : safeRaw;
        List<SpanItemResponse> finalSpans = new ArrayList<>();
        Map<EntityLabel, Candidate> primaryCandidateByLabel = new EnumMap<>(EntityLabel.class);
        Map<EntityLabel, SpanItemResponse> primarySpanByLabel = new EnumMap<>(EntityLabel.class);

        for (Candidate c : finalNormCandidates) {
            int outStart = c.start();
            int outEnd = c.end();
            String outText;

            if (spanMode == SpanSourceMode.ORIGINAL && preprocess.getOffsetMap() != null) {
                VietnameseTextNormalizer.OriginalSpan projected = normalizer.projectToOriginal(
                        safeRaw, preprocess.getOffsetMap(), c.start(), c.end());
                if (projected.end() <= projected.start() || projected.text().isEmpty()) {
                    continue;
                }
                outStart = projected.start();
                outEnd = projected.end();
                outText = safeRaw.substring(outStart, outEnd);
            } else {
                if (outStart < 0 || outEnd > spanTargetText.length() || outEnd <= outStart) {
                    continue;
                }
                outText = spanTargetText.substring(outStart, outEnd);
            }

            if (overlapsAnySpan(finalSpans, outStart, outEnd)) {
                continue;
            }

            SpanItemResponse span = SpanItemResponse.builder()
                    .start(outStart)
                    .end(outEnd)
                    .label(c.label().name())
                    .text(outText)
                    .normalizedValue(c.normalizedValue())
                    .status(c.status())
                    .build();
            finalSpans.add(span);

            primaryCandidateByLabel.merge(c.label(), c, this::pickPreferredCandidate);
            if (primaryCandidateByLabel.get(c.label()) == c) {
                primarySpanByLabel.put(c.label(), span);
            }
        }

        finalSpans.sort(Comparator.comparingInt(SpanItemResponse::getStart));
        Map<String, FieldResultResponse> fields = buildFieldsMap(finalSpans, primaryCandidateByLabel, turnId);

        Candidate itemCandidate = primaryCandidateByLabel.get(EntityLabel.ITEM);
        SpanItemResponse itemSpan = primarySpanByLabel.get(EntityLabel.ITEM);
        List<VariantSlice> slices = extractVariantSlices(finalNormCandidates, snapshot);

        return new TurnAnalysis(
                safeRaw,
                spanTargetText,
                spanMode,
                preprocess,
                finalSpans,
                primarySpanByLabel,
                fields,
                slices,
                itemCandidate != null && itemCandidate.status() == FieldStatus.FOUND ? itemCandidate.code() : null,
                itemCandidate != null ? itemCandidate.categoryCode() : null,
                itemSpan != null ? itemSpan.getText() : null,
                itemCandidate != null && itemCandidate.normalizedValue() != null
                        ? itemCandidate.normalizedValue().toString()
                        : (itemSpan != null ? itemSpan.getText() : null),
                itemCandidate != null ? itemCandidate.status() : FieldStatus.MISSING,
                itemCandidate != null ? itemCandidate.ambiguousReason() : null,
                cancelSpan != null,
                cancelSpan,
                returnSpan != null,
                returnSpan,
                exchangeSpan != null,
                exchangeSpan
        );
    }

    public LineOrderItemResponse buildLinkedLineItem(
            int lineNo,
            String turnId,
            String sku,
            String categoryCode,
            String rawProductText,
            String normalizedItemDisplay,
            FieldStatus itemStatus,
            String colorCode,
            String colorDisplay,
            FieldStatus colorStatus,
            String sizeCode,
            String sizeDisplay,
            FieldStatus sizeStatus,
            Integer qty,
            FieldStatus qtyStatus,
            CatalogLexiconMatcher.Snapshot snapshot,
            List<ExtractionWarningResponse> warningsOut) {
        String variantId = null;
        String variantSku = null;
        Integer unitPrice = null;
        Integer currentStock = null;
        Boolean outOfStock = null;
        String stockWarning = null;

        if (sku != null && itemStatus == FieldStatus.FOUND) {
            Product product = snapshot.activeProducts().stream()
                    .filter(p -> sku.equalsIgnoreCase(p.getSku()))
                    .findFirst()
                    .orElse(null);

            if (product != null) {
                List<ProductVariant> variants = snapshot.variantsByProductId()
                        .getOrDefault(product.getId(), variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId()));
                CatalogVariantResolver.ResolvedVariantCheck variantCheck = variantResolver.validateSelectionAgainstVariants(
                        product,
                        variants,
                        colorCode != null ? colorCode : colorDisplay,
                        sizeCode != null ? sizeCode : sizeDisplay
                );
                ProductVariant matched = variantCheck.matchedVariant();
                if (matched != null) {
                    variantId = matched.getId();
                    variantSku = matched.getVariantSku();
                    unitPrice = matched.getPriceVnd();
                    currentStock = matched.getStockQuantity();
                } else if (variantCheck.available()) {
                    unitPrice = variantCheck.suggestedPriceVnd();
                } else {
                    unitPrice = variantResolver.resolveFallbackPriceFromVariants(variants);
                }

                if (!variantCheck.available()) {
                    outOfStock = true;
                    stockWarning = variantCheck.unavailableReason();
                } else if (matched != null) {
                    int requested = qty != null && qty > 0 ? qty : 1;
                    boolean insufficient = matched.getStockQuantity() <= 0 || matched.getStockQuantity() < requested;
                    outOfStock = insufficient;
                    if (matched.getStockQuantity() <= 0) {
                        stockWarning = "Biến thể " + variantSku + " hiện đã hết tồn kho (0 sản phẩm).";
                    } else if (matched.getStockQuantity() < requested) {
                        stockWarning = "Biến thể " + variantSku + " chỉ còn " + matched.getStockQuantity()
                                + " sản phẩm (khách đặt " + requested + ").";
                    }
                }

                if (stockWarning != null && warningsOut != null) {
                    warningsOut.add(ExtractionWarningResponse.builder()
                            .field("STOCK")
                            .level("ERROR")
                            .status(FieldStatus.AMBIGUOUS)
                            .message(stockWarning)
                            .build());
                }
            }
        }

        Integer lineTotal = (unitPrice != null && qty != null && qty > 0) ? unitPrice * qty : null;

        return LineOrderItemResponse.builder()
                .lineNo(lineNo)
                .turnId(turnId)
                .sku(sku)
                .categoryCode(categoryCode)
                .rawProductText(rawProductText)
                .item(normalizedItemDisplay != null ? normalizedItemDisplay : rawProductText)
                .attrColor(colorDisplay)
                .colorCode(colorCode)
                .colorStatus(colorStatus != null ? colorStatus : FieldStatus.MISSING)
                .attrSize(sizeDisplay)
                .sizeCode(sizeCode)
                .sizeStatus(sizeStatus != null ? sizeStatus : FieldStatus.MISSING)
                .qty(qty)
                .qtyStatus(qtyStatus != null ? qtyStatus : FieldStatus.MISSING)
                .itemStatus(itemStatus != null ? itemStatus : FieldStatus.MISSING)
                .variantId(variantId)
                .variantSku(variantSku)
                .unitPriceVnd(unitPrice)
                .currentStock(currentStock)
                .outOfStock(outOfStock)
                .lineTotalVnd(lineTotal)
                .stockWarning(stockWarning)
                .build();
    }

    public String computeOverallOrderStatus(
            Map<String, FieldResultResponse> fields,
            List<LineOrderItemResponse> lineItems,
            boolean cancelIntentDetected) {
        return computeOverallOrderStatus(fields, lineItems, cancelIntentDetected, false);
    }

    public String computeOverallOrderStatus(
            Map<String, FieldResultResponse> fields,
            List<LineOrderItemResponse> lineItems,
            boolean cancelIntentDetected,
            boolean returnIntentDetected) {
        if (returnIntentDetected) {
            return "RETURN_INTENT";
        }
        if (cancelIntentDetected) {
            return "CANCEL_INTENT";
        }
        FieldResultResponse itemField = fields.get("ITEM");
        if (itemField != null && itemField.getStatus() == FieldStatus.OUT_OF_CATALOG) {
            return "OUT_OF_CATALOG";
        }
        boolean hasAllCoreFields = isFieldFound(fields, "PHONE") && isFieldFound(fields, "ADDR");
        boolean allLinesComplete = !lineItems.isEmpty() && lineItems.stream().allMatch(l ->
                l.getItemStatus() == FieldStatus.FOUND
                        && l.getColorStatus() == FieldStatus.FOUND
                        && l.getSizeStatus() == FieldStatus.FOUND
                        && l.getQtyStatus() == FieldStatus.FOUND
                        && l.getQty() != null && l.getQty() > 0
                        && !Boolean.TRUE.equals(l.getOutOfStock()));
        return (hasAllCoreFields && allLinesComplete) ? "READY" : "NEED_CONFIRM";
    }

    public List<ExtractionWarningResponse> buildStandardWarnings(
            Map<String, FieldResultResponse> fields,
            boolean cancelIntentDetected,
            List<ExtractionWarningResponse> existing) {
        return buildStandardWarnings(fields, cancelIntentDetected, false, false, existing);
    }

    public List<ExtractionWarningResponse> buildStandardWarnings(
            Map<String, FieldResultResponse> fields,
            boolean cancelIntentDetected,
            boolean returnIntentDetected,
            boolean exchangeIntentDetected,
            List<ExtractionWarningResponse> existing) {
        List<ExtractionWarningResponse> warnings = new ArrayList<>(existing != null ? existing : List.of());
        if (returnIntentDetected) {
            warnings.add(ExtractionWarningResponse.builder()
                    .field("RETURN_INTENT")
                    .level("WARNING")
                    .status(FieldStatus.AMBIGUOUS)
                    .message("Khách hàng yêu cầu trả hàng / hoàn đơn — kiểm tra đơn liên kết để xác nhận hoàn trả & tồn kho.")
                    .build());
        }
        if (exchangeIntentDetected) {
            warnings.add(ExtractionWarningResponse.builder()
                    .field("EXCHANGE_INTENT")
                    .level("INFO")
                    .status(FieldStatus.FOUND)
                    .message("Khách hàng muốn đổi sang mẫu/phân loại khác — cập nhật đơn nháp hoặc tạo đơn đổi từ đơn cũ.")
                    .build());
        }
        if (cancelIntentDetected) {
            warnings.add(ExtractionWarningResponse.builder()
                    .field("CANCEL_INTENT")
                    .level("WARNING")
                    .status(FieldStatus.AMBIGUOUS)
                    .message("Khách hàng có dấu hiệu muốn hủy hoặc ngừng đặt đơn — nhân viên kiểm tra trước khi xử lý.")
                    .build());
        }
        for (String key : List.of("ITEM", "ATTR_COLOR", "ATTR_SIZE", "QTY", "PHONE", "ADDR")) {
            FieldResultResponse f = fields.get(key);
            if (f == null) continue;
            if (f.getStatus() == FieldStatus.MISSING) {
                warnings.add(ExtractionWarningResponse.builder()
                        .field(key)
                        .level("WARNING")
                        .status(FieldStatus.MISSING)
                        .message("Thiếu thông tin " + key + " — chưa tự điền để đảm bảo Zero Hallucination.")
                        .build());
            } else if (f.getStatus() == FieldStatus.AMBIGUOUS) {
                warnings.add(ExtractionWarningResponse.builder()
                        .field(key)
                        .level("WARNING")
                        .status(FieldStatus.AMBIGUOUS)
                        .message(f.getAmbiguousReason() != null ? f.getAmbiguousReason() : "Thông tin " + key + " chưa rõ, cần hỏi lại khách.")
                        .build());
            } else if (f.getStatus() == FieldStatus.OUT_OF_CATALOG) {
                warnings.add(ExtractionWarningResponse.builder()
                        .field(key)
                        .level("INFO")
                        .status(FieldStatus.OUT_OF_CATALOG)
                        .message("Mặt hàng \"" + f.getValue() + "\" nằm ngoài danh mục áo VOIE.")
                        .build());
            }
        }
        return warnings;
    }

    private boolean isFieldFound(Map<String, FieldResultResponse> fields, String key) {
        FieldResultResponse f = fields.get(key);
        return f != null && f.getStatus() == FieldStatus.FOUND;
    }

    private EvidenceSpanResponse detectReturnIntent(
            String normText,
            String rawText,
            SpanSourceMode spanMode,
            LlmPreprocessResponse preprocess,
            String turnId) {
        if (RETURN_POLICY_ONLY_PATTERN.matcher(normText).find()
                && !normText.toLowerCase(Locale.ROOT).contains("muốn trả")
                && !normText.toLowerCase(Locale.ROOT).contains("cho em trả")
                && !normText.toLowerCase(Locale.ROOT).contains("cho mình trả")
                && !normText.toLowerCase(Locale.ROOT).contains("trả lại đơn")) {
            return null;
        }
        return detectCueEvidenceSpan(
                RETURN_POSITIVE_PATTERN, CANCEL_NEGATION_BEFORE, normText, rawText, spanMode, preprocess, turnId);
    }

    private EvidenceSpanResponse detectCancelIntent(
            String normText,
            String rawText,
            SpanSourceMode spanMode,
            LlmPreprocessResponse preprocess,
            String turnId,
            boolean suppressedByReturnOrExchange) {
        if (suppressedByReturnOrExchange) {
            return null;
        }
        return detectCueEvidenceSpan(
                CANCEL_POSITIVE_PATTERN, CANCEL_NEGATION_BEFORE, normText, rawText, spanMode, preprocess, turnId);
    }

    private EvidenceSpanResponse detectCueEvidenceSpan(
            Pattern cuePattern,
            Pattern negationBeforePattern,
            String normText,
            String rawText,
            SpanSourceMode spanMode,
            LlmPreprocessResponse preprocess,
            String turnId) {
        Matcher matcher = cuePattern.matcher(normText);
        while (matcher.find()) {
            int start = matcher.start();
            if (negationBeforePattern != null) {
                String prefixWindow = normText.substring(Math.max(0, start - 15), start);
                if (negationBeforePattern.matcher(prefixWindow).find()) {
                    continue;
                }
            }
            if (spanMode == SpanSourceMode.ORIGINAL && preprocess.getOffsetMap() != null) {
                VietnameseTextNormalizer.OriginalSpan proj = normalizer.projectToOriginal(
                        rawText, preprocess.getOffsetMap(), matcher.start(), matcher.end());
                if (proj.end() > proj.start()) {
                    return EvidenceSpanResponse.builder()
                            .start(proj.start())
                            .end(proj.end())
                            .text(rawText.substring(proj.start(), proj.end()))
                            .turnId(turnId)
                            .build();
                }
            }
            return EvidenceSpanResponse.builder()
                    .start(matcher.start())
                    .end(matcher.end())
                    .text(matcher.group())
                    .turnId(turnId)
                    .build();
        }
        return null;
    }

    private void collectPhoneCandidates(String text, List<Candidate> out) {
        Matcher m = PHONE_PATTERN.matcher(text);
        while (m.find()) {
            String raw = m.group().trim();
            String digits = raw.replaceAll("[^0-9]", "");
            if (digits.startsWith("84") && (digits.length() == 10 || digits.length() == 11)) {
                digits = "0" + digits.substring(2);
            }
            boolean valid = VALID_VN_PHONE_PATTERN.matcher(digits).matches();
            if (digits.length() < 8 || digits.length() > 12) {
                continue;
            }
            int trimmedEnd = m.start() + raw.length();
            out.add(new Candidate(
                    EntityLabel.PHONE,
                    m.start(),
                    trimmedEnd,
                    text.substring(m.start(), trimmedEnd),
                    valid ? digits : null,
                    valid ? FieldStatus.FOUND : FieldStatus.AMBIGUOUS,
                    valid ? null : "Số điện thoại chưa đúng chuẩn 10 số Việt Nam",
                    digits,
                    null,
                    valid ? 1.0 : 0.85,
                    1
            ));
        }
    }

    private void collectPriceCandidates(String text, List<Candidate> out) {
        Matcher m = PRICE_NOTE_PATTERN.matcher(text);
        while (m.find()) {
            String numPart = m.group(1).replaceAll("[.,]", "");
            String unit = m.group(2).toLowerCase(Locale.ROOT);
            long baseVal;
            try {
                baseVal = Long.parseLong(numPart);
            } catch (NumberFormatException ex) {
                continue;
            }
            long vnd;
            if ("k".equals(unit) || unit.startsWith("ngh") || unit.startsWith("ngàn") || unit.startsWith("ngan")) {
                vnd = baseVal * 1000L;
            } else if (unit.startsWith("tr")) {
                vnd = baseVal * 1_000_000L;
            } else {
                vnd = baseVal;
            }
            out.add(new Candidate(
                    EntityLabel.PRICE_NOTE,
                    m.start(),
                    m.end(),
                    m.group(),
                    vnd + " VND",
                    FieldStatus.FOUND,
                    null,
                    null,
                    null,
                    0.98,
                    1
            ));
        }
    }

    private void collectTimeCandidates(String text, List<Candidate> out) {
        Matcher m = TIME_PATTERN.matcher(text);
        while (m.find()) {
            String raw = m.group(1).trim();
            int start = m.start(1);
            int end = start + raw.length();
            String normTime = normalizeTimeDisplay(raw);
            out.add(new Candidate(
                    EntityLabel.TIME,
                    start,
                    end,
                    raw,
                    normTime,
                    FieldStatus.FOUND,
                    null,
                    normTime,
                    null,
                    0.95,
                    2
            ));
        }
    }

    private String normalizeTimeDisplay(String raw) {
        return TextUtils.toNfc(raw)
                .replaceAll("(?i)\\btrc\\b", "trước")
                .replaceAll("(?i)\\bch\\b", "chiều")
                .replaceAll("(?i)\\bhnay\\b", "hôm nay")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private void collectSizeCandidates(
            String text,
            List<TextUtils.Token> tokens,
            CatalogLexiconMatcher.Snapshot snapshot,
            String expectedSlotFromStaff,
            List<Candidate> out) {
        Matcher explicit = EXPLICIT_SIZE_PATTERN.matcher(text);
        while (explicit.find()) {
            String raw = explicit.group();
            String token = explicit.group(1);
            SizeResolution res = resolveSizeToken(token, snapshot);
            out.add(new Candidate(
                    EntityLabel.ATTR_SIZE,
                    explicit.start(),
                    explicit.end(),
                    raw,
                    res.status() == FieldStatus.FOUND ? res.code() : null,
                    res.status(),
                    res.reason(),
                    res.code(),
                    null,
                    0.99,
                    1
            ));
        }

        Matcher multi = STANDALONE_MULTI_SIZE_PATTERN.matcher(text);
        while (multi.find()) {
            if (overlapsAny(out, multi.start(), multi.end())) continue;
            SizeResolution res = resolveSizeToken(multi.group(1), snapshot);
            out.add(new Candidate(
                    EntityLabel.ATTR_SIZE,
                    multi.start(),
                    multi.end(),
                    multi.group(),
                    res.status() == FieldStatus.FOUND ? res.code() : null,
                    res.status(),
                    res.reason(),
                    res.code(),
                    null,
                    0.96,
                    2
            ));
        }

        Matcher single = STANDALONE_SINGLE_SIZE_PATTERN.matcher(text);
        while (single.find()) {
            if (overlapsAny(out, single.start(), single.end())) continue;
            String tok = single.group(1);
            String before = text.substring(0, single.start());
            String after = text.substring(single.end());
            int tokenIdx = findTokenIndexAt(tokens, single.start());
            String prevAscii = tokenIdx > 0 ? tokens.get(tokenIdx - 1).ascii() : "";
            String nextAscii = (tokenIdx >= 0 && tokenIdx + 1 < tokens.size()) ? tokens.get(tokenIdx + 1).ascii() : "";

            boolean hasStrongContext = "ATTR_SIZE".equals(expectedSlotFromStaff)
                    || "fs".equalsIgnoreCase(tok)
                    || Character.isUpperCase(tok.charAt(0))
                    || before.matches(".*\\b(den|trang|xam|nau|hong|vang|be|kem|navy|olive|xanh|m|c)\\s*$")
                    || Set.of("nhe", "nha", "a", "lay", "chon").contains(nextAscii)
                    || before.trim().endsWith(",")
                    || after.trim().startsWith(",");
            if (hasStrongContext && !Set.of("q", "p", "f", "so").contains(prevAscii)) {
                SizeResolution res = resolveSizeToken(tok, snapshot);
                out.add(new Candidate(
                        EntityLabel.ATTR_SIZE,
                        single.start(),
                        single.end(),
                        single.group(),
                        res.code(),
                        res.status(),
                        res.reason(),
                        res.code(),
                        null,
                        0.92,
                        2
                ));
            }
        }
    }

    private SizeResolution resolveSizeToken(String rawSize, CatalogLexiconMatcher.Snapshot snapshot) {
        String norm = TextUtils.normalizeLookup(rawSize).replaceAll("\\s+", "");
        if ("fs".equals(norm) || "freesize".equals(norm)) norm = "FREESIZE";
        if ("2xl".equals(norm) || "3xl".equals(norm)) norm = "XXL";
        if (Set.of("vua", "lon", "nho").contains(norm)) {
            CatalogSize amb = snapshot.sizes().stream()
                    .filter(s -> Boolean.TRUE.equals(s.getAmbiguous()))
                    .findFirst().orElse(null);
            return new SizeResolution(
                    "AMBIGUOUS_SIZE",
                    FieldStatus.AMBIGUOUS,
                    amb != null ? amb.getAmbiguousReason() : "Kích cỡ mô tả tương đối, chưa rõ S/M/L/XL/XXL/FREESIZE"
            );
        }
        String upper = norm.toUpperCase(Locale.ROOT);
        for (CatalogSize size : snapshot.sizes()) {
            if (!Boolean.TRUE.equals(size.getAmbiguous()) && size.getCode().equalsIgnoreCase(upper)) {
                return new SizeResolution(size.getCode(), FieldStatus.FOUND, null);
            }
        }
        if (Set.of("S", "M", "L", "XL").contains(upper)) {
            return new SizeResolution(upper, FieldStatus.FOUND, null);
        }
        if ("XS".equals(upper)) {
            return new SizeResolution("XS", FieldStatus.AMBIGUOUS, "Size XS không nằm trong bảng size chuẩn của shop");
        }
        return new SizeResolution("AMBIGUOUS_SIZE", FieldStatus.AMBIGUOUS, "Chưa xác định được size chuẩn trong Catalog");
    }

    private void collectQuantityCandidates(
            String text,
            List<TextUtils.Token> tokens,
            List<Candidate> occupied,
            String expectedSlotFromStaff,
            List<Candidate> out) {
        collectUnitQuantities(text, occupied, out);
        collectShorthandQuantities(text, occupied, out);
        collectBareQuantities(text, tokens, occupied, expectedSlotFromStaff, out);
    }

    private void collectUnitQuantities(String text, List<Candidate> occupied, List<Candidate> out) {
        Matcher withUnit = QTY_WITH_UNIT_PATTERN.matcher(text);
        while (withUnit.find()) {
            if (overlapsAny(occupied, withUnit.start(), withUnit.end())) continue;
            Integer qty = parseQuantityToken(withUnit.group(1));
            if (qty == null || qty <= 0) continue;
            String tail = text.substring(withUnit.end(), Math.min(text.length(), withUnit.end() + 15)).toLowerCase(Locale.ROOT);
            if (tail.startsWith(" lớp") || tail.startsWith(" lop")) continue;
            out.add(buildQtyCandidate(withUnit.start(), withUnit.end(), withUnit.group(), qty, 0.97));
        }
    }

    private void collectShorthandQuantities(String text, List<Candidate> occupied, List<Candidate> out) {
        Matcher shorthand = QTY_SHORTHAND_PATTERN.matcher(text);
        while (shorthand.find()) {
            if (overlapsAny(occupied, shorthand.start(), shorthand.end()) || overlapsAny(out, shorthand.start(), shorthand.end())) {
                continue;
            }
            String numStr = shorthand.group(1) != null ? shorthand.group(1)
                    : (shorthand.group(2) != null ? shorthand.group(2) : shorthand.group(3));
            Integer qty = parseQuantityToken(numStr);
            if (qty == null || qty <= 0 || qty > MAX_REASONABLE_QTY) continue;
            out.add(buildQtyCandidate(shorthand.start(), shorthand.end(), shorthand.group(), qty, 0.96));
        }
    }

    private void collectBareQuantities(
            String text,
            List<TextUtils.Token> tokens,
            List<Candidate> occupied,
            String expectedSlotFromStaff,
            List<Candidate> out) {
        Matcher bare = QTY_BARE_NUMBER_PATTERN.matcher(text);
        while (bare.find()) {
            if (overlapsAny(occupied, bare.start(), bare.end()) || overlapsAny(out, bare.start(), bare.end())) continue;
            int qty;
            try {
                qty = Integer.parseInt(bare.group(1));
            } catch (NumberFormatException ex) {
                continue;
            }
            if (qty <= 0 || qty > MAX_REASONABLE_QTY) continue;

            int tokenIdx = findTokenIndexAt(tokens, bare.start());
            String prevAscii = tokenIdx > 0 ? tokens.get(tokenIdx - 1).ascii() : "";
            String prev2Ascii = tokenIdx > 1 ? tokens.get(tokenIdx - 2).ascii() : "";
            String nextAscii = (tokenIdx >= 0 && tokenIdx + 1 < tokens.size()) ? tokens.get(tokenIdx + 1).ascii() : "";
            if (ADDRESS_PREV_BLOCKERS.contains(prevAscii)) continue;
            String nextTail = text.substring(bare.end(), Math.min(text.length(), bare.end() + 12)).toLowerCase(Locale.ROOT);
            if (nextTail.matches("^\\s*(?:k|nghìn|nghin|ngàn|ngan|đ|vnd|tr|m\\d|kg|cm|lớp|lop|tuổi|tuoi|ngày|tháng|phút|giờ|h\\b).*")) {
                continue;
            }

            boolean followedByCatalogAttr = isFollowedByCatalogAttr(text, bare.end(), occupied);
            boolean precededByOrderCue = QTY_CUE_VERBS.contains(prevAscii)
                    || (QTY_PRONOUN_BRIDGES.contains(prevAscii) && QTY_CUE_VERBS.contains(prev2Ascii));

            if (followedByCatalogAttr || "QTY".equals(expectedSlotFromStaff) || precededByOrderCue) {
                if ("duong".equals(nextAscii) || "pho".equals(nextAscii) || "nguyen".equals(nextAscii) || "le".equals(nextAscii) || "tran".equals(nextAscii)) {
                    continue;
                }
                out.add(buildQtyCandidate(bare.start(), bare.end(), bare.group(1), qty, 0.93));
            }
        }
    }

    private boolean isFollowedByCatalogAttr(String text, int numberEnd, List<Candidate> occupied) {
        return occupied.stream().anyMatch(c -> {
            if (c.label() != EntityLabel.ITEM && c.label() != EntityLabel.ATTR_COLOR && c.label() != EntityLabel.ATTR_SIZE) {
                return false;
            }
            if (c.start() < numberEnd || c.start() - numberEnd > MAX_QTY_ATTR_GAP_CHARS) {
                return false;
            }
            String between = TextUtils.normalizeLookup(text.substring(numberEnd, c.start()));
            return QTY_NEXT_ATTR_BRIDGES.contains(between);
        });
    }

    private Candidate buildQtyCandidate(int start, int end, String rawText, int qty, double confidence) {
        return new Candidate(
                EntityLabel.QTY,
                start,
                end,
                rawText,
                qty,
                FieldStatus.FOUND,
                null,
                String.valueOf(qty),
                null,
                confidence,
                2
        );
    }

    private Integer parseQuantityToken(String tok) {
        String norm = TextUtils.normalizeLookup(tok);
        if (norm.matches("\\d+")) return Integer.parseInt(norm);
        return WORD_NUMBERS.get(norm);
    }

    private void collectNameCandidates(String text, List<Candidate> occupied, List<Candidate> out) {
        Matcher explicit = NAME_EXPLICIT_PATTERN.matcher(text);
        while (explicit.find()) {
            String raw = explicit.group(1).trim();
            if (isValidPersonName(raw) && !overlapsAny(occupied, explicit.start(1), explicit.end(1))) {
                out.add(new Candidate(
                        EntityLabel.NAME, explicit.start(1), explicit.start(1) + raw.length(),
                        raw, raw, FieldStatus.FOUND, null, null, null, 0.94, 3
                ));
            }
        }

        Matcher cued = NAME_FOR_CUED_PATTERN.matcher(text);
        while (cued.find()) {
            String raw = cued.group(1).trim();
            if (isValidPersonName(raw) && !overlapsAny(occupied, cued.start(1), cued.end(1))) {
                out.add(new Candidate(
                        EntityLabel.NAME, cued.start(1), cued.start(1) + raw.length(),
                        raw, raw, FieldStatus.FOUND, null, null, null, 0.91, 3
                ));
            }
        }

        Matcher honorific = NAME_HONORIFIC_PATTERN.matcher(text);
        while (honorific.find()) {
            String rawName = (honorific.group(1) + " " + honorific.group(2)).trim();
            if (isValidPersonName(honorific.group(2)) && !overlapsAny(occupied, honorific.start(), honorific.end())) {
                out.add(new Candidate(
                        EntityLabel.NAME, honorific.start(), honorific.end(), rawName, rawName, FieldStatus.FOUND, null, null, null, 0.89, 3
                ));
            }
        }
    }

    private void collectAddressCandidates(
            String text,
            List<Candidate> occupied,
            String expectedSlotFromStaff,
            List<Candidate> out) {
        // 1. Prefer strong explicit address cues ("địa chỉ", "giao về", "giao tới", "tới 12 Nguyễn Trãi")
        Matcher strongCue = STRONG_ADDR_CUE_PATTERN.matcher(text);
        while (strongCue.find()) {
            int addrStart = skipSeparators(text, strongCue.end());
            int addrEnd = findAddressEnd(text, addrStart, occupied);
            if (addrEnd > addrStart && !overlapsAny(occupied, addrStart, addrEnd)) {
                addAddressCandidate(text, addrStart, addrEnd, out);
                return;
            }
        }

        // 2. Weak cue ("giao ...", "ship ...") only when NOT a shipping fee/time question or item/pronoun request
        Matcher weakCue = WEAK_ADDR_CUE_PATTERN.matcher(text);
        while (weakCue.find()) {
            String beforeCue = TextUtils.normalizeLookup(text.substring(Math.max(0, weakCue.start() - 16), weakCue.start()));
            if (WEAK_ADDR_BEFORE_BLOCKER.matcher(beforeCue + " ").find()) {
                continue;
            }
            int addrStart = skipSeparators(text, weakCue.end());
            String afterCue = TextUtils.normalizeLookup(text.substring(addrStart, Math.min(text.length(), addrStart + 28)));
            if (WEAK_ADDR_AFTER_BLOCKER.matcher(afterCue).find()) {
                continue;
            }
            int addrEnd = findAddressEnd(text, addrStart, occupied);
            if (addrEnd > addrStart && !overlapsAny(occupied, addrStart, addrEnd)) {
                addAddressCandidate(text, addrStart, addrEnd, out);
                return;
            }
        }

        // 3. Structural street pattern ("15 le loi q1", "12 Nguyễn Trãi", "ngõ 5...")
        Matcher struct = ADDR_STRUCT_START_PATTERN.matcher(text);
        while (struct.find()) {
            if (overlapsAny(occupied, struct.start(), struct.end())) continue;
            int addrStart = struct.start();
            int addrEnd = findAddressEnd(text, addrStart, occupied);
            if (addrEnd - addrStart >= 6) {
                addAddressCandidate(text, addrStart, addrEnd, out);
                return;
            }
        }

        if ("ADDR".equals(expectedSlotFromStaff) && !text.isBlank()) {
            int addrStart = skipSeparators(text, 0);
            int addrEnd = findAddressEnd(text, addrStart, occupied);
            if (addrEnd > addrStart && !overlapsAny(occupied, addrStart, addrEnd)) {
                addAddressCandidate(text, addrStart, addrEnd, out);
            }
        }
    }

    private void addAddressCandidate(String text, int start, int end, List<Candidate> out) {
        if (end <= start) return;
        String raw = text.substring(start, end).replaceAll("[,.;:\\s]+$", "").trim();
        if (raw.isEmpty()) return;
        int cleanEnd = start + raw.length();
        String normLookup = TextUtils.normalizeLookup(raw);
        boolean ambiguous = raw.length() < 8 || GENERIC_SHORT_ADDRESS_TOKENS.contains(normLookup);
        out.add(new Candidate(
                EntityLabel.ADDR,
                start,
                cleanEnd,
                raw,
                raw,
                ambiguous ? FieldStatus.AMBIGUOUS : FieldStatus.FOUND,
                ambiguous ? "Địa chỉ còn ngắn hoặc chung chung, cần xác nhận số nhà/đường/phường-xã" : null,
                null,
                null,
                0.92,
                2
        ));
    }

    private int findAddressEnd(String text, int start, List<Candidate> occupied) {
        int limit = text.length();
        for (Candidate c : occupied) {
            if (c.start() > start && Set.of(EntityLabel.PHONE, EntityLabel.TIME, EntityLabel.PRICE_NOTE, EntityLabel.NAME, EntityLabel.ITEM, EntityLabel.QTY).contains(c.label())) {
                limit = Math.min(limit, c.start());
            }
        }
        String slice = text.substring(start, limit);
        Pattern stopCue = Pattern.compile(
                "(?iu)(?:(?<![\\p{L}\\p{N}])(?:sđt|sdt|số\\s+điện\\s+thoại|đt|dt|tên|người\\s+nhận|nhé|nhe|nha|ạ|shop|giúp\\s+em|giúp\\s+mình|nhé\\s+ạ|nha\\s+shop)(?![\\p{L}\\p{N}])|\\n)"
        );
        Matcher stop = stopCue.matcher(slice);
        int end = stop.find() ? start + stop.start() : limit;
        while (end > start && (text.charAt(end - 1) == ' ' || text.charAt(end - 1) == ',' || text.charAt(end - 1) == ';')) {
            end--;
        }
        return end;
    }

    private int skipSeparators(String text, int pos) {
        int idx = pos;
        while (idx < text.length() && (Character.isWhitespace(text.charAt(idx)) || text.charAt(idx) == ':' || text.charAt(idx) == '-')) {
            idx++;
        }
        return idx;
    }

    private List<VariantSlice> extractVariantSlices(
            List<Candidate> orderedCandidates,
            CatalogLexiconMatcher.Snapshot snapshot) {
        List<Candidate> sorted = new ArrayList<>(orderedCandidates);
        sorted.sort(Comparator.comparingInt(Candidate::start));

        List<VariantSlice> slices = new ArrayList<>();
        Integer pendingQty = null;
        FieldStatus pendingQtyStatus = FieldStatus.MISSING;
        Candidate pendingColor = null;
        Candidate pendingSize = null;

        for (Candidate c : sorted) {
            if (c.label() == EntityLabel.QTY) {
                if (pendingColor != null || pendingSize != null) {
                    slices.add(toVariantSlice(pendingQty, pendingQtyStatus, pendingColor, pendingSize));
                    pendingColor = null;
                    pendingSize = null;
                }
                pendingQty = (Integer) c.normalizedValue();
                pendingQtyStatus = c.status();
            } else if (c.label() == EntityLabel.ATTR_COLOR) {
                if (pendingColor != null) {
                    slices.add(toVariantSlice(pendingQty, pendingQtyStatus, pendingColor, pendingSize));
                    pendingQty = null;
                    pendingQtyStatus = FieldStatus.MISSING;
                    pendingSize = null;
                }
                pendingColor = c;
            } else if (c.label() == EntityLabel.ATTR_SIZE) {
                if (pendingSize != null) {
                    slices.add(toVariantSlice(pendingQty, pendingQtyStatus, pendingColor, pendingSize));
                    pendingQty = null;
                    pendingQtyStatus = FieldStatus.MISSING;
                    pendingColor = null;
                }
                pendingSize = c;
            }
        }

        if (pendingColor != null || pendingSize != null || pendingQty != null) {
            slices.add(toVariantSlice(pendingQty, pendingQtyStatus, pendingColor, pendingSize));
        }

        if (slices.size() >= 2) {
            long sizeCount = slices.stream().filter(s -> s.sizeCode() != null).count();
            VariantSlice last = slices.get(slices.size() - 1);
            if (sizeCount == 1 && last.sizeCode() != null) {
                for (int i = 0; i < slices.size() - 1; i++) {
                    VariantSlice cur = slices.get(i);
                    if (cur.sizeCode() == null) {
                        slices.set(i, new VariantSlice(
                                cur.colorCode(), cur.colorDisplay(), cur.colorStatus(), cur.colorAmbiguousReason(),
                                last.sizeCode(), last.sizeDisplay(), last.sizeStatus(), last.sizeAmbiguousReason(),
                                cur.qty(), cur.qtyStatus()
                        ));
                    }
                }
            }
        }
        return slices;
    }

    private VariantSlice toVariantSlice(
            Integer qty,
            FieldStatus qtyStatus,
            Candidate color,
            Candidate size) {
        return new VariantSlice(
                color != null ? color.code() : null,
                color != null ? (color.normalizedValue() != null ? color.normalizedValue().toString() : color.text()) : null,
                color != null ? color.status() : FieldStatus.MISSING,
                color != null ? color.ambiguousReason() : null,
                size != null ? size.code() : null,
                size != null ? (size.normalizedValue() != null ? size.normalizedValue().toString() : size.text()) : null,
                size != null ? size.status() : FieldStatus.MISSING,
                size != null ? size.ambiguousReason() : null,
                qty,
                qty != null ? qtyStatus : FieldStatus.MISSING
        );
    }

    private Map<String, FieldResultResponse> buildFieldsMap(
            List<SpanItemResponse> spans,
            Map<EntityLabel, Candidate> primaryByLabel,
            String turnId) {
        Map<String, FieldResultResponse> fields = new LinkedHashMap<>();
        for (EntityLabel label : EntityLabel.values()) {
            List<EvidenceSpanResponse> evidence = spans.stream()
                    .filter(s -> s.getLabel().equals(label.name()))
                    .map(s -> EvidenceSpanResponse.builder()
                            .start(s.getStart())
                            .end(s.getEnd())
                            .text(s.getText())
                            .turnId(turnId)
                            .build())
                    .toList();
            Candidate primary = primaryByLabel.get(label);
            if (primary != null && !evidence.isEmpty()) {
                fields.put(label.name(), FieldResultResponse.builder()
                        .value(evidence.get(0).getText())
                        .normalizedValue(primary.normalizedValue())
                        .status(primary.status())
                        .ambiguousReason(primary.ambiguousReason())
                        .evidenceSpans(evidence)
                        .build());
            } else {
                fields.put(label.name(), FieldResultResponse.builder()
                        .value(null)
                        .normalizedValue(null)
                        .status(FieldStatus.MISSING)
                        .evidenceSpans(List.of())
                        .build());
            }
        }
        return fields;
    }

    private List<Candidate> resolveOverlaps(List<Candidate> raw) {
        List<Candidate> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator.comparingInt(Candidate::priority)
                .thenComparing((Candidate a, Candidate b) -> Integer.compare(b.end() - b.start(), a.end() - a.start()))
                .thenComparing((Candidate a, Candidate b) -> Double.compare(b.confidence(), a.confidence()))
                .thenComparingInt(Candidate::start));

        List<Candidate> accepted = new ArrayList<>();
        for (Candidate c : sorted) {
            if (!overlapsAny(accepted, c.start(), c.end())) {
                accepted.add(c);
            }
        }
        accepted.sort(Comparator.comparingInt(Candidate::start));
        return accepted;
    }

    private Candidate pickPreferredCandidate(Candidate a, Candidate b) {
        if (a.status() == b.status()) {
            return a.confidence() >= b.confidence() ? a : b;
        }
        return statusRank(a.status()) <= statusRank(b.status()) ? a : b;
    }

    private int statusRank(FieldStatus status) {
        return switch (status) {
            case FOUND -> 1;
            case OUT_OF_CATALOG -> 2;
            case AMBIGUOUS -> 3;
            case MISSING -> 4;
        };
    }

    private boolean isValidPersonName(String raw) {
        if (raw == null || raw.isBlank()) return false;
        String[] parts = TextUtils.normalizeLookup(raw).split("\\s+");
        if (parts.length == 0 || parts.length > 4) return false;
        for (String p : parts) {
            if (NON_NAME_STOP_WORDS.contains(p)) return false;
        }
        return true;
    }

    private int findTokenIndexAt(List<TextUtils.Token> tokens, int charPos) {
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).start() <= charPos && charPos < tokens.get(i).end()) return i;
        }
        return -1;
    }

    private boolean overlapsAny(List<Candidate> list, int start, int end) {
        for (Candidate c : list) {
            if (start < c.end() && end > c.start()) return true;
        }
        return false;
    }

    private boolean overlapsAnySpan(List<SpanItemResponse> list, int start, int end) {
        for (SpanItemResponse s : list) {
            if (start < s.getEnd() && end > s.getStart()) return true;
        }
        return false;
    }

    private record SizeResolution(String code, FieldStatus status, String reason) {
    }

    private record Candidate(
            EntityLabel label,
            int start,
            int end,
            String text,
            Object normalizedValue,
            FieldStatus status,
            String ambiguousReason,
            String code,
            String categoryCode,
            double confidence,
            int priority
    ) {
    }
}
