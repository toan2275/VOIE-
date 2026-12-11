package com.example.voie.mapper;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Category;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.response.CategoryResponse;
import com.example.voie.entity.dto.response.ColorResponse;
import com.example.voie.entity.dto.response.ProductResponse;
import com.example.voie.entity.dto.response.ProductVariantResponse;
import com.example.voie.entity.dto.response.SizeResponse;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.utils.TextUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Clean mapper & alias normalization helper for Catalog and Product Variants (Module 1).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogMapper {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

    public List<String> parseAliases(String aliasesJson) {
        if (aliasesJson == null || aliasesJson.isBlank()) {
            return List.of();
        }
        try {
            List<String> raw = objectMapper.readValue(aliasesJson, STRING_LIST_TYPE);
            return raw == null ? List.of() : raw.stream()
                    .filter(item -> item != null && !item.isBlank())
                    .map(item -> TextUtils.toNfc(item).replaceAll("\\s+", " ").trim())
                    .toList();
        } catch (JsonProcessingException ex) {
            log.warn("Failed to parse aliases_json: {}", ex.getMessage());
            return List.of();
        }
    }

    /**
     * BR-1.1: Normalize via TextUtils.normalizeLookup for deduplication before saving JSON,
     * preserving clean lowercase NFC Vietnamese text for readable display and accurate lookup.
     */
    public List<String> normalizeAndDeduplicateAliases(List<String> rawAliases) {
        if (rawAliases == null || rawAliases.isEmpty()) {
            return List.of();
        }
        Map<String, String> uniqueByLookup = new LinkedHashMap<>();
        for (String alias : rawAliases) {
            if (alias == null) {
                continue;
            }
            String cleanedDisplay = TextUtils.toNfc(alias)
                    .toLowerCase(Locale.ROOT)
                    .replaceAll("\\s+", " ")
                    .trim();
            String lookupKey = TextUtils.normalizeLookup(cleanedDisplay);
            if (!lookupKey.isEmpty()) {
                uniqueByLookup.putIfAbsent(lookupKey, cleanedDisplay);
            }
        }
        return new ArrayList<>(uniqueByLookup.values());
    }

    public String serializeAliases(List<String> rawAliases) {
        List<String> deduplicated = normalizeAndDeduplicateAliases(rawAliases);
        try {
            return objectMapper.writeValueAsString(deduplicated);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Không thể chuyển đổi danh sách từ đồng nghĩa sang JSON", ex);
        }
    }

    public boolean matchesKeyword(Product product, String normalizedKeyword) {
        if (normalizedKeyword == null || normalizedKeyword.isEmpty()) {
            return true;
        }
        if (containsNormalized(product.getSku(), normalizedKeyword)
                || containsNormalized(product.getName(), normalizedKeyword)) {
            return true;
        }
        for (String alias : parseAliases(product.getAliasesJson())) {
            if (containsNormalized(alias, normalizedKeyword)) {
                return true;
            }
        }
        Category category = product.getCategory();
        if (category != null) {
            if (containsNormalized(category.getCategoryCode(), normalizedKeyword)
                    || containsNormalized(category.getCategoryName(), normalizedKeyword)) {
                return true;
            }
            if (normalizedKeyword.length() >= 2) {
                for (String alias : parseAliases(category.getAliasesJson())) {
                    if (matchesWholeTerm(alias, normalizedKeyword)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public CategoryResponse toCategoryResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .categoryId(category.getCategoryCode())
                .categoryCode(category.getCategoryCode())
                .categoryName(category.getCategoryName())
                .aliases(parseAliases(category.getAliasesJson()))
                .build();
    }

    public ProductResponse toProductResponse(Product product) {
        Category category = product.getCategory();
        return ProductResponse.builder()
                .id(product.getId())
                .sku(product.getSku())
                .categoryId(category != null ? category.getCategoryCode() : null)
                .categoryCode(category != null ? category.getCategoryCode() : null)
                .categoryName(category != null ? category.getCategoryName() : null)
                .name(product.getName())
                .aliases(parseAliases(product.getAliasesJson()))
                .active(Boolean.TRUE.equals(product.getActive()))
                .build();
    }

    public ColorResponse toColorResponse(CatalogColor color) {
        return ColorResponse.builder()
                .id(color.getId())
                .code(color.getCode())
                .name(color.getName())
                .aliases(parseAliases(color.getAliasesJson()))
                .ambiguous(Boolean.TRUE.equals(color.getAmbiguous()))
                .reason(color.getAmbiguousReason())
                .build();
    }

    public SizeResponse toSizeResponse(CatalogSize size) {
        return SizeResponse.builder()
                .id(size.getId())
                .code(size.getCode())
                .aliases(parseAliases(size.getAliasesJson()))
                .ambiguous(Boolean.TRUE.equals(size.getAmbiguous()))
                .reason(size.getAmbiguousReason())
                .build();
    }

    public ProductVariantResponse toVariantResponse(ProductVariant variant) {
        Product product = variant.getProduct();
        return ProductVariantResponse.builder()
                .id(variant.getId())
                .productSku(product != null ? product.getSku() : null)
                .productName(product != null ? product.getName() : null)
                .variantSku(variant.getVariantSku())
                .colorCode(variant.getColorCode())
                .sizeCode(variant.getSizeCode())
                .priceVnd(variant.getPriceVnd())
                .stockQuantity(variant.getStockQuantity())
                .imageUrl(variant.getImageUrl())
                .active(Boolean.TRUE.equals(variant.getActive()))
                .build();
    }

    public String requireUpperCode(String raw, String errorMessage, ErrorCode errorCode) {
        String normalized = normalizeCodeOrNull(raw);
        if (normalized == null) {
            throw new BadRequestException(errorMessage, errorCode);
        }
        return normalized;
    }

    public String normalizeCodeOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    public String requireCleanText(String raw, String errorMessage, ErrorCode errorCode) {
        String cleaned = cleanOptionalText(raw);
        if (cleaned == null) {
            throw new BadRequestException(errorMessage, errorCode);
        }
        return cleaned;
    }

    public String cleanOptionalText(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return TextUtils.toNfc(raw).replaceAll("\\s+", " ").trim();
    }

    public String trimToNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }

    private boolean containsNormalized(String candidate, String normalizedKeyword) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        return TextUtils.normalizeLookup(candidate).contains(normalizedKeyword);
    }

    /**
     * Matches category-level aliases only on word/phrase boundaries so single letters
     * like "k" don't unexpectedly pull in unrelated rows via hidden category aliases (e.g. "tank top").
     */
    private boolean matchesWholeTerm(String candidate, String normalizedKeyword) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        String normalizedCandidate = TextUtils.normalizeLookup(candidate);
        if (normalizedCandidate.equals(normalizedKeyword)) {
            return true;
        }
        String paddedCandidate = " " + normalizedCandidate + " ";
        return paddedCandidate.contains(" " + normalizedKeyword + " ");
    }
}
