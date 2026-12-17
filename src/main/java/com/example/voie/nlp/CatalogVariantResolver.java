package com.example.voie.nlp;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.mapper.CatalogMapper;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared Catalog Color / Size / Active Variant resolver and availability validator.
 * Ensures variant rules apply uniformly across M3 extraction, SalePost auto-orders, and DraftOrder APIs.
 */
@Component
@RequiredArgsConstructor
public class CatalogVariantResolver {

    private static final Set<String> GREEN_FAMILY_KEYWORDS = Set.of("xanh", "navy", "blue", "olive", "reu");
    private static final Set<String> RELATIVE_SIZE_TERMS = Set.of("vua", "lon", "nho", "mac vua", "form vua", "size vua", "size lon", "size nho");
    private static final Pattern UNLISTED_COLOR_AFTER_CUE = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}])(?:màu|mau|áo|ao|cái|cai|chiếc|chiec)\\s+(đỏ\\s+tươi|đỏ|tím\\s+nhạt|tím|cam\\s+đất|cam|xanh\\s+lá|xanh\\s+ngọc|xanh\\s+cốm|xanh\\s+bơ|vàng\\s+chanh|bạc)(?![\\p{L}\\p{N}])"
    );
    private static final Pattern UNLISTED_COLOR_ACCENTED_WITH_SIZE = Pattern.compile(
            "(?u)(?<![\\p{L}\\p{N}])(đỏ|tím)(?=\\s+(?:size|sz|cỡ|s|m|l|xl|xxl)\\b)"
    );
    private static final Pattern UNLISTED_EXPLICIT_SIZE = Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}])(?:size|sz|cỡ)\\s+([0-9]{1,3}[a-z]{0,3}|x{1,4}[sl]|s|m|l)(?![\\p{L}\\p{N}])"
    );

    private final ProductVariantRepository variantRepository;
    private final CatalogColorRepository colorRepository;
    private final CatalogSizeRepository sizeRepository;
    private final CatalogMapper catalogMapper;

    public record ResolvedVariantCheck(
            boolean available,
            Product product,
            ProductVariant matchedVariant,
            String colorCode,
            String colorDisplay,
            String sizeCode,
            String sizeDisplay,
            boolean outOfStock,
            String unavailableReason,
            List<String> availableVariantLabels,
            Integer suggestedPriceVnd
    ) {
        static ResolvedVariantCheck unavailable(
                Product product,
                ProductVariant matchedVariant,
                String colorCode,
                String colorDisplay,
                String sizeCode,
                String sizeDisplay,
                String reason,
                List<String> availableLabels) {
            return new ResolvedVariantCheck(
                    false, product, matchedVariant, colorCode, colorDisplay,
                    sizeCode, sizeDisplay, true, reason, availableLabels, null
            );
        }
    }

    public Optional<ProductVariant> findVariant(Product product, String rawColor, String rawSize) {
        if (product == null || !isNonBlank(rawColor) || !isNonBlank(rawSize)) {
            return Optional.empty();
        }
        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();
        ColorResolution colorRes = resolveColor(rawColor, allColors);
        SizeResolution sizeRes = resolveSize(rawSize, allSizes);
        if (colorRes.kind() != ResolutionKind.CANONICAL || sizeRes.kind() != ResolutionKind.CANONICAL) {
            return Optional.empty();
        }
        return variantRepository.findByProduct_IdAndColorCodeIgnoreCaseAndSizeCodeIgnoreCase(
                product.getId(),
                colorRes.code(),
                sizeRes.code()
        );
    }

    public ResolvedVariantCheck validateSelection(Product product, String rawColor, String rawSize) {
        if (product == null) {
            return new ResolvedVariantCheck(true, null, null, null, null, null, null, false, null, List.of(), null);
        }

        List<ProductVariant> allVariants = variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId());
        return validateSelectionAgainstVariants(product, allVariants, rawColor, rawSize);
    }

    public ResolvedVariantCheck validateSelectionAgainstVariants(
            Product product,
            List<ProductVariant> allVariants,
            String rawColor,
            String rawSize) {
        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();
        List<ProductVariant> safeVariants = allVariants != null ? allVariants : List.of();
        List<ProductVariant> activeVariants = safeVariants.stream()
                .filter(v -> Boolean.TRUE.equals(v.getActive()))
                .toList();
        List<String> availableLabels = formatAvailableVariantLabels(activeVariants, allColors);

        String productLabel = product.getName() + " (" + product.getSku() + ")";
        if (!Boolean.TRUE.equals(product.getActive())) {
            return ResolvedVariantCheck.unavailable(
                    product, null, null, null, null, null,
                    "Sản phẩm " + productLabel + " hiện đã ngừng kinh doanh.",
                    availableLabels
            );
        }
        if (activeVariants.isEmpty()) {
            return ResolvedVariantCheck.unavailable(
                    product, null, null, null, null, null,
                    "Sản phẩm " + productLabel + " hiện chưa có biến thể màu/size nào đang mở bán.",
                    List.of()
            );
        }

        ColorResolution colorRes = resolveColor(rawColor, allColors);
        SizeResolution sizeRes = resolveSize(rawSize, allSizes);

        if (colorRes.kind() == ResolutionKind.UNMAPPED) {
            return ResolvedVariantCheck.unavailable(
                    product, null, null, colorRes.display(),
                    sizeRes.code(), sizeRes.display(),
                    "Mẫu " + productLabel + " hiện không có màu \"" + colorRes.display() + "\" trong danh sách biến thể đang mở bán.",
                    availableLabels
            );
        }
        if (sizeRes.kind() == ResolutionKind.UNMAPPED) {
            return ResolvedVariantCheck.unavailable(
                    product, null, colorRes.code(), colorRes.display(),
                    null, sizeRes.display(),
                    "Mẫu " + productLabel + " hiện không có size \"" + sizeRes.display() + "\" trong danh sách biến thể đang mở bán.",
                    availableLabels
            );
        }

        if (colorRes.kind() == ResolutionKind.AMBIGUOUS && isGreenFamilyDescriptor(colorRes.display(), colorRes.code())) {
            String requiredSize = sizeRes.kind() == ResolutionKind.CANONICAL ? sizeRes.code() : null;
            boolean anyMatchingGreen = activeVariants.stream().anyMatch(v ->
                    isGreenFamilyVariant(v, allColors)
                            && (requiredSize == null || requiredSize.equalsIgnoreCase(v.getSizeCode()))
            );
            if (!anyMatchingGreen) {
                String sizeSuffix = requiredSize != null ? " size " + requiredSize : "";
                return ResolvedVariantCheck.unavailable(
                        product, null, colorRes.code(), colorRes.display(),
                        sizeRes.code(), sizeRes.display(),
                        "Mẫu " + productLabel + " hiện không có màu nhóm xanh" + sizeSuffix + " trong biến thể đang mở bán.",
                        availableLabels
                );
            }
        }

        if (colorRes.kind() == ResolutionKind.CANONICAL && sizeRes.kind() == ResolutionKind.CANONICAL) {
            ProductVariant matched = safeVariants.stream()
                    .filter(v -> colorRes.code().equalsIgnoreCase(v.getColorCode())
                            && sizeRes.code().equalsIgnoreCase(v.getSizeCode()))
                    .findFirst()
                    .orElse(null);

            if (matched == null) {
                return ResolvedVariantCheck.unavailable(
                        product, null, colorRes.code(), colorRes.display(),
                        sizeRes.code(), sizeRes.display(),
                        "Mẫu " + productLabel + " không có phân loại màu " + colorRes.display()
                                + " size " + sizeRes.display() + " trong danh sách biến thể.",
                        availableLabels
                );
            }
            if (!Boolean.TRUE.equals(matched.getActive())) {
                return ResolvedVariantCheck.unavailable(
                        product, matched, colorRes.code(), colorRes.display(),
                        sizeRes.code(), sizeRes.display(),
                        "Phân loại " + matched.getVariantSku() + " (màu " + colorRes.display()
                                + " size " + sizeRes.display() + ") hiện đang tạm ngưng bán.",
                        availableLabels
                );
            }

            boolean zeroStock = matched.getStockQuantity() == null || matched.getStockQuantity() <= 0;
            Integer price = matched.getPriceVnd() != null && matched.getPriceVnd() > 0 ? matched.getPriceVnd() : null;
            return new ResolvedVariantCheck(
                    true, product, matched, colorRes.code(), colorRes.display(),
                    sizeRes.code(), sizeRes.display(), zeroStock, null, availableLabels, price
            );
        }

        if (colorRes.kind() == ResolutionKind.CANONICAL) {
            boolean hasActiveColor = activeVariants.stream()
                    .anyMatch(v -> colorRes.code().equalsIgnoreCase(v.getColorCode()));
            if (!hasActiveColor) {
                return ResolvedVariantCheck.unavailable(
                        product, null, colorRes.code(), colorRes.display(),
                        sizeRes.code(), sizeRes.display(),
                        "Mẫu " + productLabel + " hiện không có màu " + colorRes.display() + " trong biến thể đang mở bán.",
                        availableLabels
                );
            }
        }

        if (sizeRes.kind() == ResolutionKind.CANONICAL) {
            boolean hasActiveSize = activeVariants.stream()
                    .anyMatch(v -> sizeRes.code().equalsIgnoreCase(v.getSizeCode()));
            if (!hasActiveSize) {
                return ResolvedVariantCheck.unavailable(
                        product, null, colorRes.code(), colorRes.display(),
                        sizeRes.code(), sizeRes.display(),
                        "Mẫu " + productLabel + " hiện không có size " + sizeRes.display() + " trong biến thể đang mở bán.",
                        availableLabels
                );
            }
        }

        Integer suggestedPrice = resolveSuggestedPrice(activeVariants, colorRes, sizeRes, allColors);
        return new ResolvedVariantCheck(
                true, product, null, colorRes.code(), colorRes.display(),
                sizeRes.code(), sizeRes.display(), false, null, availableLabels, suggestedPrice
        );
    }

    private Integer resolveSuggestedPrice(
            List<ProductVariant> activeVariants,
            ColorResolution colorRes,
            SizeResolution sizeRes,
            List<CatalogColor> allColors) {
        if (activeVariants == null || activeVariants.isEmpty()) {
            return null;
        }
        List<ProductVariant> matching = activeVariants.stream()
                .filter(v -> v.getPriceVnd() != null && v.getPriceVnd() > 0)
                .filter(v -> {
                    if (colorRes.kind() == ResolutionKind.CANONICAL) {
                        return colorRes.code().equalsIgnoreCase(v.getColorCode());
                    }
                    if (colorRes.kind() == ResolutionKind.AMBIGUOUS && isGreenFamilyDescriptor(colorRes.display(), colorRes.code())) {
                        return isGreenFamilyVariant(v, allColors);
                    }
                    return true;
                })
                .filter(v -> sizeRes.kind() != ResolutionKind.CANONICAL || sizeRes.code().equalsIgnoreCase(v.getSizeCode()))
                .toList();

        if (matching.isEmpty()) {
            return null;
        }
        List<ProductVariant> inStock = matching.stream()
                .filter(v -> v.getStockQuantity() == null || v.getStockQuantity() > 0)
                .toList();
        List<ProductVariant> candidates = inStock.isEmpty() ? matching : inStock;
        return candidates.stream()
                .map(ProductVariant::getPriceVnd)
                .filter(p -> p != null && p > 0)
                .min(Integer::compareTo)
                .orElse(null);
    }

    public Integer resolveFallbackPriceFromProduct(Product product) {
        if (product == null) {
            return null;
        }
        return resolveFallbackPriceFromVariants(variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId()));
    }

    public Integer resolveFallbackPriceFromVariants(List<ProductVariant> allVariants) {
        if (allVariants == null || allVariants.isEmpty()) {
            return null;
        }
        List<ProductVariant> priced = allVariants.stream()
                .filter(v -> v.getPriceVnd() != null && v.getPriceVnd() > 0)
                .toList();
        if (priced.isEmpty()) {
            return null;
        }
        List<ProductVariant> activePriced = priced.stream()
                .filter(v -> Boolean.TRUE.equals(v.getActive()))
                .toList();
        List<ProductVariant> activeInStock = activePriced.stream()
                .filter(v -> v.getStockQuantity() == null || v.getStockQuantity() > 0)
                .toList();
        List<ProductVariant> pool = !activeInStock.isEmpty()
                ? activeInStock
                : (!activePriced.isEmpty() ? activePriced : priced);
        return pool.stream()
                .map(ProductVariant::getPriceVnd)
                .min(Integer::compareTo)
                .orElse(null);
    }

    public record UnlistedAttributeSpan(int start, int end, String text) {
    }

    public Optional<UnlistedAttributeSpan> findExplicitUnlistedColorSpan(String rawText) {
        if (!isNonBlank(rawText)) {
            return Optional.empty();
        }
        List<CatalogColor> allColors = colorRepository.findAllByOrderByCodeAsc();
        Matcher cueMatcher = UNLISTED_COLOR_AFTER_CUE.matcher(rawText);
        if (cueMatcher.find()) {
            String candidate = cueMatcher.group(1).trim();
            if (resolveColor(candidate, allColors).kind() == ResolutionKind.UNMAPPED) {
                return Optional.of(new UnlistedAttributeSpan(cueMatcher.start(1), cueMatcher.end(1), candidate));
            }
        }
        Matcher sizeContextMatcher = UNLISTED_COLOR_ACCENTED_WITH_SIZE.matcher(rawText);
        if (sizeContextMatcher.find()) {
            String candidate = sizeContextMatcher.group(1).trim();
            if (resolveColor(candidate, allColors).kind() == ResolutionKind.UNMAPPED) {
                return Optional.of(new UnlistedAttributeSpan(sizeContextMatcher.start(1), sizeContextMatcher.end(1), candidate));
            }
        }
        return Optional.empty();
    }

    public String detectExplicitUnlistedColor(String rawText) {
        return findExplicitUnlistedColorSpan(rawText)
                .map(UnlistedAttributeSpan::text)
                .orElse(null);
    }

    public String detectExplicitUnlistedSize(String rawText) {
        if (!isNonBlank(rawText)) {
            return null;
        }
        List<CatalogSize> allSizes = sizeRepository.findAllByOrderByCodeAsc();
        Matcher matcher = UNLISTED_EXPLICIT_SIZE.matcher(rawText);
        if (matcher.find()) {
            String candidate = matcher.group(1).trim().toUpperCase(Locale.ROOT);
            if (resolveSize(candidate, allSizes).kind() == ResolutionKind.UNMAPPED) {
                return candidate;
            }
        }
        return null;
    }

    public List<String> formatAvailableVariantLabels(List<ProductVariant> activeVariants, List<CatalogColor> allColors) {
        if (activeVariants == null || activeVariants.isEmpty()) {
            return List.of();
        }
        Map<String, String> colorNames = new LinkedHashMap<>();
        for (CatalogColor c : allColors) {
            colorNames.put(c.getCode().toUpperCase(Locale.ROOT), c.getName());
        }
        return activeVariants.stream()
                .sorted(Comparator.comparing((ProductVariant v) -> v.getStockQuantity() == null || v.getStockQuantity() <= 0)
                        .thenComparing(ProductVariant::getVariantSku))
                .limit(8)
                .map(v -> {
                    String colorName = colorNames.getOrDefault(
                            v.getColorCode().toUpperCase(Locale.ROOT),
                            v.getColorCode()
                    );
                    boolean inStock = v.getStockQuantity() != null && v.getStockQuantity() > 0;
                    return colorName + " " + v.getSizeCode() + (inStock ? "" : " (hết hàng)");
                })
                .toList();
    }

    private ColorResolution resolveColor(String rawColor, List<CatalogColor> allColors) {
        if (!isNonBlank(rawColor)) {
            return new ColorResolution(ResolutionKind.NONE, null, null);
        }
        String trimmed = rawColor.trim();
        String target = TextUtils.normalizeLookup(trimmed);

        for (CatalogColor c : allColors) {
            if (Boolean.TRUE.equals(c.getAmbiguous())) {
                continue;
            }
            if (matchesColorEntry(c, trimmed, target)) {
                return new ColorResolution(ResolutionKind.CANONICAL, c.getCode(), c.getName());
            }
        }
        for (CatalogColor c : allColors) {
            if (!Boolean.TRUE.equals(c.getAmbiguous())) {
                continue;
            }
            if (matchesColorEntry(c, trimmed, target)) {
                return new ColorResolution(ResolutionKind.AMBIGUOUS, c.getCode(), trimmed);
            }
        }
        return new ColorResolution(ResolutionKind.UNMAPPED, null, trimmed);
    }

    private boolean matchesColorEntry(CatalogColor c, String rawTrimmed, String targetLookup) {
        if (c.getCode().equalsIgnoreCase(rawTrimmed)
                || TextUtils.normalizeLookup(c.getName()).equals(targetLookup)
                || TextUtils.normalizeLookup(c.getCode()).equals(targetLookup)) {
            return true;
        }
        for (String alias : catalogMapper.parseAliases(c.getAliasesJson())) {
            if (TextUtils.normalizeLookup(alias).equals(targetLookup)) {
                return true;
            }
        }
        return false;
    }

    private SizeResolution resolveSize(String rawSize, List<CatalogSize> allSizes) {
        if (!isNonBlank(rawSize)) {
            return new SizeResolution(ResolutionKind.NONE, null, null);
        }
        String trimmed = rawSize.trim();
        String lookup = TextUtils.normalizeLookup(trimmed).replaceAll("\\s+", "");
        if (RELATIVE_SIZE_TERMS.contains(TextUtils.normalizeLookup(trimmed))
                || "AMBIGUOUS_SIZE".equalsIgnoreCase(trimmed)) {
            return new SizeResolution(ResolutionKind.AMBIGUOUS, "AMBIGUOUS_SIZE", trimmed);
        }

        String candidateCode = trimmed.toUpperCase(Locale.ROOT);
        if ("FS".equals(candidateCode) || "FREE SIZE".equals(candidateCode) || "FREESIZE".equals(candidateCode)) {
            candidateCode = "FREESIZE";
        } else if ("2XL".equals(candidateCode) || "3XL".equals(candidateCode)) {
            candidateCode = "XXL";
        }

        for (CatalogSize s : allSizes) {
            if (Boolean.TRUE.equals(s.getAmbiguous())) {
                if (s.getCode().equalsIgnoreCase(candidateCode)) {
                    return new SizeResolution(ResolutionKind.AMBIGUOUS, s.getCode(), trimmed);
                }
                for (String alias : catalogMapper.parseAliases(s.getAliasesJson())) {
                    if (TextUtils.normalizeLookup(alias).replaceAll("\\s+", "").equals(lookup)) {
                        return new SizeResolution(ResolutionKind.AMBIGUOUS, s.getCode(), trimmed);
                    }
                }
                continue;
            }
            if (s.getCode().equalsIgnoreCase(candidateCode)) {
                return new SizeResolution(ResolutionKind.CANONICAL, s.getCode(), s.getCode());
            }
            for (String alias : catalogMapper.parseAliases(s.getAliasesJson())) {
                if (TextUtils.normalizeLookup(alias).replaceAll("\\s+", "").equals(lookup)) {
                    return new SizeResolution(ResolutionKind.CANONICAL, s.getCode(), s.getCode());
                }
            }
        }
        return new SizeResolution(ResolutionKind.UNMAPPED, null, candidateCode);
    }

    private boolean isGreenFamilyDescriptor(String display, String code) {
        if ("AMBIGUOUS_GREEN".equalsIgnoreCase(code)) {
            return true;
        }
        String lookup = TextUtils.normalizeLookup(display);
        return lookup.contains("xanh");
    }

    private boolean isGreenFamilyVariant(ProductVariant variant, List<CatalogColor> colors) {
        String codeLookup = TextUtils.normalizeLookup(variant.getColorCode());
        if (GREEN_FAMILY_KEYWORDS.stream().anyMatch(codeLookup::contains)) {
            return true;
        }
        for (CatalogColor c : colors) {
            if (c.getCode().equalsIgnoreCase(variant.getColorCode())) {
                String nameLookup = TextUtils.normalizeLookup(c.getName());
                if (GREEN_FAMILY_KEYWORDS.stream().anyMatch(nameLookup::contains)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private enum ResolutionKind {
        NONE, CANONICAL, AMBIGUOUS, UNMAPPED
    }

    private record ColorResolution(ResolutionKind kind, String code, String display) {
    }

    private record SizeResolution(ResolutionKind kind, String code, String display) {
    }
}
