package com.example.voie.nlp;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Category;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.enums.EntityLabel;
import com.example.voie.entity.enums.FieldStatus;
import com.example.voie.mapper.CatalogMapper;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.CategoryRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Live MySQL Catalog lexicon & Damerau-Levenshtein (<= 1) fuzzy matcher
 * supporting 7 categories, 20+ SKUs, canonical/ambiguous colors & sizes, variants, and OUT_OF_CATALOG cues.
 */
@Component
@RequiredArgsConstructor
public class CatalogLexiconMatcher {

    private static final Set<String> OUT_OF_CATALOG_PHRASES = Set.of(
            "quan jean", "quan jeans", "quan bo", "quan tay", "quan au", "quan short", "quan dui",
            "quan jogger", "quan kaki", "quan ong rong", "quan legging", "quan", "chan vay",
            "vay hoa", "vay ngan", "vay dai", "vay", "dam du tiec", "dam xoe", "dam",
            "giay sneaker", "giay the thao", "giay cao got", "giay da", "giay", "dep", "sandal",
            "tui xach", "tui tote", "tui deo cheo", "tui", "vi da", "that lung", "day nit",
            "mu luoi trai", "non ket", "mu len", "non", "tat", "vo", "kinh mat", "dong ho"
    );

    private static final Set<String> GENERIC_SHIRT_TERMS = Set.of(
            "ao", "cai ao", "chiec ao", "mau ao", "ao dep", "ao moi"
    );

    private static final Set<String> FUZZY_FUNCTION_BLOCKLIST = Set.of(
            "giao", "khong", "hang", "cung", "nhan", "thang", "trong", "ngoai",
            "chung", "minh", "dung", "muon", "duoc", "nhung", "sang", "chuyen",
            "chuan", "tinh", "quan", "phuong", "duong", "tran", "hung", "nguyen", "hoang"
    );

    private static final Map<String, String> TYPO_ALIAS_HINTS = Map.ofEntries(
            Map.entry("hoddie", "hoodie"),
            Map.entry("hodie", "hoodie"),
            Map.entry("thunn", "thun"),
            Map.entry("trnag", "trang"),
            Map.entry("xma", "xam"),
            Map.entry("denn", "den"),
            Map.entry("hongg", "hong"),
            Map.entry("navyy", "navy"),
            Map.entry("poloo", "polo"),
            Map.entry("freeszie", "freesize"),
            Map.entry("fresize", "freesize")
    );

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogColorRepository colorRepository;
    private final CatalogSizeRepository sizeRepository;
    private final ProductVariantRepository variantRepository;
    private final CatalogMapper catalogMapper;

    public record Snapshot(
            List<Category> categories,
            List<Product> activeProducts,
            List<CatalogColor> colors,
            List<CatalogSize> sizes,
            Map<String, List<ProductVariant>> variantsByProductId,
            List<LexiconEntry> entries
    ) {
    }

    public record LexiconEntry(
            EntityLabel label,
            String displayName,
            String nfcPhrase,
            String asciiPhrase,
            int wordCount,
            String code,
            String normalizedValue,
            FieldStatus status,
            String ambiguousReason,
            double confidence,
            boolean outOfCatalog,
            String categoryCode
    ) {
    }

    public record CatalogMatch(
            EntityLabel label,
            int start,
            int end,
            String text,
            String code,
            String categoryCode,
            String normalizedValue,
            FieldStatus status,
            String ambiguousReason,
            double confidence,
            boolean exactMatch
    ) {
    }

    public Snapshot loadSnapshot() {
        List<Category> categories = categoryRepository.findAllByOrderByCategoryCodeAsc();
        List<Product> activeProducts = productRepository.findAllActiveWithCategory();
        List<CatalogColor> colors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> sizes = sizeRepository.findAllByOrderByCodeAsc();

        Map<String, List<ProductVariant>> variantsByProductId = new HashMap<>();
        for (Product product : activeProducts) {
            variantsByProductId.put(
                    product.getId(),
                    variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId())
            );
        }

        List<LexiconEntry> entries = buildEntries(categories, activeProducts, colors, sizes);
        return new Snapshot(categories, activeProducts, colors, sizes, variantsByProductId, entries);
    }

    private List<LexiconEntry> buildEntries(
            List<Category> categories,
            List<Product> activeProducts,
            List<CatalogColor> colors,
            List<CatalogSize> sizes) {
        List<LexiconEntry> entries = new ArrayList<>();
        Map<String, List<Product>> asciiPhraseToProducts = new LinkedHashMap<>();

        for (Product product : activeProducts) {
            Set<String> asciiPhrasesForProduct = new LinkedHashSet<>();
            addNormalizedPhrase(asciiPhrasesForProduct, product.getSku());
            addNormalizedPhrase(asciiPhrasesForProduct, product.getName());
            for (String alias : catalogMapper.parseAliases(product.getAliasesJson())) {
                addNormalizedPhrase(asciiPhrasesForProduct, alias);
            }
            for (String ascii : asciiPhrasesForProduct) {
                asciiPhraseToProducts.computeIfAbsent(ascii, k -> new ArrayList<>()).add(product);
            }
        }

        for (Map.Entry<String, List<Product>> e : asciiPhraseToProducts.entrySet()) {
            String ascii = e.getKey();
            List<Product> linked = e.getValue();
            if (linked.size() == 1) {
                Product p = linked.get(0);
                String catCode = p.getCategory() != null ? p.getCategory().getCategoryCode() : null;
                entries.add(new LexiconEntry(
                        EntityLabel.ITEM,
                        p.getName(),
                        ascii,
                        ascii,
                        countWords(ascii),
                        p.getSku(),
                        p.getSku() + " | " + p.getName(),
                        FieldStatus.FOUND,
                        null,
                        ascii.equalsIgnoreCase(p.getSku()) ? 0.99 : 0.96,
                        false,
                        catCode
                ));
            } else {
                String skuList = linked.stream().map(Product::getSku).distinct().reduce((a, b) -> a + ", " + b).orElse("");
                String catCode = linked.get(0).getCategory() != null ? linked.get(0).getCategory().getCategoryCode() : null;
                entries.add(new LexiconEntry(
                        EntityLabel.ITEM,
                        ascii,
                        ascii,
                        ascii,
                        countWords(ascii),
                        catCode,
                        null,
                        FieldStatus.AMBIGUOUS,
                        "Từ khóa khớp nhiều mẫu áo (" + skuList + "), cần chọn SKU cụ thể",
                        0.88,
                        false,
                        catCode
                ));
            }
        }

        for (Category category : categories) {
            List<Product> catProducts = activeProducts.stream()
                    .filter(p -> p.getCategory() != null && category.getId().equals(p.getCategory().getId()))
                    .toList();
            Set<String> phrases = new LinkedHashSet<>();
            phrases.add(category.getCategoryName());
            phrases.addAll(catalogMapper.parseAliases(category.getAliasesJson()));

            for (String raw : phrases) {
                String ascii = TextUtils.normalizeLookup(raw);
                if (ascii.isEmpty() || asciiPhraseToProducts.containsKey(ascii)) {
                    continue;
                }
                if (catProducts.size() == 1) {
                    Product sole = catProducts.get(0);
                    entries.add(new LexiconEntry(
                            EntityLabel.ITEM,
                            sole.getName(),
                            ascii,
                            ascii,
                            countWords(ascii),
                            sole.getSku(),
                            sole.getSku() + " | " + sole.getName(),
                            FieldStatus.FOUND,
                            null,
                            0.94,
                            false,
                            category.getCategoryCode()
                    ));
                } else {
                    entries.add(new LexiconEntry(
                            EntityLabel.ITEM,
                            category.getCategoryName(),
                            ascii,
                            ascii,
                            countWords(ascii),
                            category.getCategoryCode(),
                            null,
                            FieldStatus.AMBIGUOUS,
                            "Khớp nhóm " + category.getCategoryName() + " (" + category.getCategoryCode() + "), cần xác nhận mẫu SKU cụ thể",
                            0.89,
                            false,
                            category.getCategoryCode()
                    ));
                }
            }
        }

        for (String generic : GENERIC_SHIRT_TERMS) {
            entries.add(new LexiconEntry(
                    EntityLabel.ITEM,
                    generic,
                    generic,
                    generic,
                    countWords(generic),
                    null,
                    null,
                    FieldStatus.AMBIGUOUS,
                    "Mô tả chung chung chưa rõ dòng áo hay mã SKU",
                    0.75,
                    false,
                    null
            ));
        }

        for (CatalogColor color : colors) {
            boolean ambiguous = Boolean.TRUE.equals(color.getAmbiguous());
            Set<String> rawAliases = new LinkedHashSet<>();
            rawAliases.add(color.getName());
            rawAliases.addAll(catalogMapper.parseAliases(color.getAliasesJson()));
            for (String raw : rawAliases) {
                String ascii = TextUtils.normalizeLookup(raw);
                if (ascii.isEmpty()) {
                    continue;
                }
                entries.add(new LexiconEntry(
                        EntityLabel.ATTR_COLOR,
                        color.getName(),
                        ascii,
                        ascii,
                        countWords(ascii),
                        color.getCode(),
                        ambiguous ? null : color.getName(),
                        ambiguous ? FieldStatus.AMBIGUOUS : FieldStatus.FOUND,
                        ambiguous ? color.getAmbiguousReason() : null,
                        ambiguous ? 0.87 : 0.96,
                        false,
                        null
                ));
            }
        }

        for (String ooc : OUT_OF_CATALOG_PHRASES) {
            entries.add(new LexiconEntry(
                    EntityLabel.ITEM,
                    ooc,
                    ooc,
                    ooc,
                    countWords(ooc),
                    null,
                    null,
                    FieldStatus.OUT_OF_CATALOG,
                    "Mặt hàng ngoài danh mục áo thời trang VOIE",
                    0.95,
                    true,
                    null
            ));
        }

        entries.sort(Comparator.comparingInt(LexiconEntry::wordCount).reversed()
                .thenComparingInt(e -> e.asciiPhrase().length()).reversed());
        return entries;
    }

    public List<CatalogMatch> findMatches(
            String text,
            List<TextUtils.Token> tokens,
            Snapshot snapshot,
            String expectedSlotFromStaff) {
        if (tokens == null || tokens.isEmpty()) {
            return List.of();
        }
        List<CatalogMatch> matches = new ArrayList<>();
        Map<Integer, List<LexiconEntry>> byWordCount = new HashMap<>();
        int maxWords = 1;
        for (LexiconEntry entry : snapshot.entries()) {
            byWordCount.computeIfAbsent(entry.wordCount(), k -> new ArrayList<>()).add(entry);
            maxWords = Math.max(maxWords, entry.wordCount());
        }

        for (int i = 0; i < tokens.size(); i++) {
            for (int w = Math.min(maxWords, tokens.size() - i); w >= 1; w--) {
                if (!hasContinuousSpacing(text, tokens, i, w)) {
                    continue;
                }
                List<LexiconEntry> bucket = byWordCount.get(w);
                if (bucket == null || bucket.isEmpty()) {
                    continue;
                }

                String windowAscii = joinTokensAscii(tokens, i, w);
                String windowCorrectedAscii = joinTokensCorrectedAscii(tokens, i, w);
                String prevAscii = i > 0 ? tokens.get(i - 1).ascii() : "";
                String nextAscii = (i + w < tokens.size()) ? tokens.get(i + w).ascii() : "";
                String rawWindow = text.substring(tokens.get(i).start(), tokens.get(i + w - 1).end());

                for (LexiconEntry entry : bucket) {
                    boolean exact = windowAscii.equals(entry.asciiPhrase())
                            || (!windowCorrectedAscii.equals(windowAscii) && windowCorrectedAscii.equals(entry.asciiPhrase()));
                    boolean fuzzy = !exact && !entry.outOfCatalog() && isAllowedFuzzyMatch(windowAscii, entry.asciiPhrase());
                    if (!exact && !fuzzy) {
                        continue;
                    }
                    if (shouldSkipHomophoneFalsePositive(text, tokens, i, w, rawWindow, windowAscii, prevAscii, nextAscii, entry, expectedSlotFromStaff)) {
                        continue;
                    }

                    matches.add(new CatalogMatch(
                            entry.label(),
                            tokens.get(i).start(),
                            tokens.get(i + w - 1).end(),
                            rawWindow,
                            entry.code(),
                            entry.categoryCode(),
                            entry.normalizedValue(),
                            entry.status(),
                            entry.ambiguousReason(),
                            exact ? entry.confidence() : Math.max(0.80, entry.confidence() - 0.08),
                            exact
                    ));
                }
            }
        }
        return matches;
    }

    private boolean hasContinuousSpacing(String text, List<TextUtils.Token> tokens, int startIdx, int count) {
        for (int k = startIdx; k < startIdx + count - 1; k++) {
            String between = text.substring(tokens.get(k).end(), tokens.get(k + 1).start());
            if (between.contains("\n") || between.contains(",") || between.contains(";")) {
                return false;
            }
        }
        return true;
    }

    private boolean isAllowedFuzzyMatch(String candidateAscii, String dictAscii) {
        // Require >= 6 chars (or multi-word phrase) so short 4-5 char words like
        // "giao" vs "giay", "khong" vs "hong", "tran" vs "trang" never collide.
        if (candidateAscii.length() < 6 || dictAscii.length() < 6) {
            return false;
        }
        if (FUZZY_FUNCTION_BLOCKLIST.contains(candidateAscii)) {
            return false;
        }
        if (Math.abs(candidateAscii.length() - dictAscii.length()) > 1) {
            return false;
        }
        return damerauLevenshteinDistance(candidateAscii, dictAscii) == 1;
    }

    private boolean shouldSkipHomophoneFalsePositive(
            String text,
            List<TextUtils.Token> tokens,
            int idx,
            int wordCount,
            String rawWindow,
            String windowAscii,
            String prevAscii,
            String nextAscii,
            LexiconEntry entry,
            String expectedSlotFromStaff) {
        String rawNfcLower = TextUtils.toNfc(rawWindow).toLowerCase(Locale.ROOT);
        String nextRawLower = (idx + wordCount < tokens.size())
                ? TextUtils.toNfc(tokens.get(idx + wordCount).text()).toLowerCase(Locale.ROOT)
                : "";
        String prevRawLower = idx > 0
                ? TextUtils.toNfc(tokens.get(idx - 1).text()).toLowerCase(Locale.ROOT)
                : "";

        // Protect SKU exact tokens (AT-01) from homophone suppression
        if (rawWindow.toUpperCase(Locale.ROOT).matches("^(AT|SM|PL|HD|AK|SW|BL)-\\d{1,3}$")) {
            return false;
        }

        // Guard "lên đơn" -> not "Áo len"
        if ("len".equals(windowAscii) && ("don".equals(nextAscii) || "ad".equals(prevAscii) || "shop".equals(prevAscii))) {
            return true;
        }
        if ("áo len".equals(entry.asciiPhrase()) || "len".equals(windowAscii)) {
            if ("len".equals(windowAscii) && ("lên".equals(rawNfcLower) || "don".equals(nextAscii))) {
                return true;
            }
        }

        // Guard "đến" / "den" (e.g. "giao đến", "tới đến") -> NOT "Đen"
        if ("den".equals(windowAscii)) {
            if ("đến".equals(rawNfcLower) || "giao".equals(prevAscii) || "ship".equals(prevAscii)
                    || "nhan".equals(prevAscii) || nextRawLower.matches("\\d+")) {
                return true;
            }
        }

        // Guard "kèm" ("kèm quà", "đi kèm") -> NOT "Be / Kem"
        if ("kem".equals(windowAscii) && ("kèm".equals(rawNfcLower) || "di".equals(prevAscii) || "qua".equals(nextAscii))) {
            return true;
        }

        // Guard "bỏ" ("bỏ vào balo", "bỏ túi") -> NOT "Áo khoác bò" or "Quần bò"
        if ("bo".equals(windowAscii) && ("bỏ".equals(rawNfcLower) || "bộ".equals(rawNfcLower) || "vao".equals(nextAscii))) {
            return true;
        }

        // Guard "ba lỗ" vs "balo" (single token "balo")
        if ("ba lo".equals(windowAscii) && wordCount == 1 && "balo".equalsIgnoreCase(rawWindow.trim())) {
            return true;
        }

        // Guard "thủ công" / "thủ đức" / "quận" / "áo" generic inside longer location phrases
        if (entry.label() == EntityLabel.ITEM && "ao".equals(windowAscii)) {
            // Standalone "áo" only relevant if not part of non-order greetings
            if (Set.of("chao", "hoi", "tu", "xin").contains(prevAscii) && !"ITEM".equals(expectedSlotFromStaff)) {
                return false;
            }
        }

        // Guard "tối" ("tối nay", "tối mai") & "sáng" ("sáng mai", "đổi sang màu ...") -> TIME / verb cue, NOT color
        if ("toi".equals(windowAscii) && Set.of("nay", "mai", "mot", "thu", "cn").contains(nextAscii)) {
            return true;
        }
        if ("mau toi".equals(windowAscii) && "toi".equals(nextAscii)) {
            return true;
        }
        if (("sang".equals(windowAscii) || "sang mau".equals(windowAscii))
                && (Set.of("doi", "chuyen", "thay", "chinh").contains(prevAscii)
                || Set.of("nay", "mai", "mot", "thu", "cn").contains(nextAscii))) {
            return true;
        }

        // Guard "vàng" / "lớn" / "nâu" inside address street names if clearly street prefix ("Lê Lợi", "Nguyễn Trãi", etc.)
        if (entry.label() == EntityLabel.ATTR_COLOR && Set.of("duong", "phuong", "quan").contains(prevAscii)) {
            return true;
        }

        // Guard "quần" standalone if followed by district number ("quận 1", "quận 3") -> address, NOT "OUT_OF_CATALOG"
        if ("quan".equals(windowAscii) && entry.outOfCatalog()) {
            if ("quận".equals(rawNfcLower) || nextRawLower.matches("\\d{1,2}")) {
                return true;
            }
        }

        // Guard Vietnamese particles/pronouns vs 1-word OUT_OF_CATALOG items ("vậy" vs "váy", "tui" vs "túi", "vô/vỏ" vs "vớ", "tắt" vs "tất")
        if (entry.outOfCatalog()) {
            if ("vay".equals(windowAscii)
                    && ("vậy".equals(rawNfcLower) || "vầy".equals(rawNfcLower) || "vây".equals(rawNfcLower)
                    || Set.of("gi", "the", "sao", "nhu").contains(prevAscii)
                    || Set.of("shop", "ad", "ban", "a", "nha", "nhe").contains(nextAscii))) {
                return true;
            }
            if ("tui".equals(windowAscii) && "tui".equals(rawNfcLower)
                    && (Set.of("cho", "giup", "ho", "dum", "gui").contains(prevAscii)
                    || Set.of("lay", "dat", "mua", "xem", "hoi", "mac", "cao", "nang").contains(nextAscii))) {
                return true;
            }
            if ("vo".equals(windowAscii) && !"vớ".equals(rawNfcLower) && !"vo".equals(rawNfcLower)) {
                return true;
            }
            if ("tat".equals(windowAscii) && !"tất".equals(rawNfcLower) && !"tat".equals(rawNfcLower)) {
                return true;
            }
            if ((windowAscii.startsWith("giay") && "cau".equals(prevAscii))
                    || ("giay".equals(windowAscii) && !"giày".equals(rawNfcLower) && !"giay".equals(rawNfcLower))) {
                return true;
            }
            if (entry.asciiPhrase().startsWith("giay") && rawNfcLower.contains("giấy") && !rawNfcLower.contains("giày")) {
                return true;
            }
            if ("dep".equals(windowAscii) && !"dép".equals(rawNfcLower) && !"dep".equals(rawNfcLower)) {
                return true;
            }
            if ("dam".equals(windowAscii) && !"đầm".equals(rawNfcLower) && !"dam".equals(rawNfcLower)) {
                return true;
            }
        }

        // Guard "bộ" ("1 bộ") or "lễ"/"hàng" false positive
        if ("be".equals(windowAscii) && ("em".equals(nextAscii) || "bé".equals(rawNfcLower))) {
            return true;
        }

        return false;
    }

    private String joinTokensAscii(List<TextUtils.Token> tokens, int start, int count) {
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < count; k++) {
            if (k > 0) sb.append(' ');
            sb.append(tokens.get(start + k).ascii());
        }
        return sb.toString();
    }

    private String joinTokensCorrectedAscii(List<TextUtils.Token> tokens, int start, int count) {
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < count; k++) {
            if (k > 0) sb.append(' ');
            String tok = tokens.get(start + k).ascii();
            sb.append(TYPO_ALIAS_HINTS.getOrDefault(tok, tok));
        }
        return sb.toString();
    }

    private void addNormalizedPhrase(Set<String> out, String raw) {
        String ascii = TextUtils.normalizeLookup(raw);
        if (!ascii.isEmpty()) {
            out.add(ascii);
        }
    }

    private int countWords(String phrase) {
        if (phrase == null || phrase.isBlank()) {
            return 0;
        }
        return phrase.trim().split("\\s+").length;
    }

    public static int damerauLevenshteinDistance(String a, String b) {
        int n = a.length();
        int m = b.length();
        int[][] dp = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) dp[i][0] = i;
        for (int j = 0; j <= m; j++) dp[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int val = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    val = Math.min(val, dp[i - 2][j - 2] + 1);
                }
                dp[i][j] = val;
            }
        }
        return dp[n][m];
    }
}
