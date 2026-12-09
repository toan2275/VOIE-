package com.example.voie.service.impl;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Category;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.request.UpsertColorRequest;
import com.example.voie.entity.dto.request.UpsertProductRequest;
import com.example.voie.entity.dto.response.CatalogOverviewResponse;
import com.example.voie.entity.dto.response.CategoryResponse;
import com.example.voie.entity.dto.response.ColorResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.ProductResponse;
import com.example.voie.entity.dto.response.SizeResponse;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.mapper.CatalogMapper;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.CategoryRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.CatalogService;
import com.example.voie.utils.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CatalogServiceImpl implements CatalogService {

    private static final Map<String, Integer> CANONICAL_SIZE_ORDER = Map.of(
            "S", 1,
            "M", 2,
            "L", 3,
            "XL", 4,
            "XXL", 5,
            "FREESIZE", 6
    );

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogColorRepository colorRepository;
    private final CatalogSizeRepository sizeRepository;
    private final ProductVariantRepository variantRepository;
    private final CatalogMapper catalogMapper;

    @Override
    @Transactional(readOnly = true)
    public CatalogOverviewResponse getCatalogOverview() {
        return buildOverview(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAllByOrderByCategoryCodeAsc().stream()
                .map(catalogMapper::toCategoryResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> searchProducts(
            String categoryCode,
            String keyword,
            Boolean active,
            Pageable pageable) {
        String normalizedCategory = normalizeCodeOrNull(categoryCode);
        String normalizedKeyword = keyword == null ? "" : TextUtils.normalizeLookup(keyword);

        List<ProductResponse> matched = productRepository.findAllWithCategory().stream()
                .filter(product -> active == null || Boolean.TRUE.equals(product.getActive()) == active)
                .filter(product -> matchesCategory(product, normalizedCategory))
                .filter(product -> catalogMapper.matchesKeyword(product, normalizedKeyword))
                .map(catalogMapper::toProductResponse)
                .toList();

        int pageNumber = Math.max(pageable.getPageNumber(), 0);
        int pageSize = Math.max(pageable.getPageSize(), 1);
        int fromIndex = Math.min(pageNumber * pageSize, matched.size());
        int toIndex = Math.min(fromIndex + pageSize, matched.size());

        List<ProductResponse> pageSlice = matched.subList(fromIndex, toIndex);
        Page<ProductResponse> page = new PageImpl<>(pageSlice, pageable, matched.size());
        return PageResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductBySku(String sku) {
        String normalizedSku = requireNormalizedCode(
                sku,
                "Mã SKU sản phẩm không được để trống.",
                ErrorCode.PROD_003
        );
        Product product = productRepository.findBySkuWithCategory(normalizedSku)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy sản phẩm có mã SKU '" + normalizedSku + "' trong danh mục.",
                        ErrorCode.PROD_001
                ));
        return catalogMapper.toProductResponse(product);
    }

    @Override
    @Transactional(readOnly = true)
    public String generateNextProductSku(String categoryKey) {
        Category category = resolveCategory(categoryKey);
        return buildNextAvailableSku(category);
    }

    @Override
    @Transactional
    public CatalogOverviewResponse upsertProduct(UpsertProductRequest request) {
        String cleanedName = requireCleanText(
                request.getName(),
                "Tên sản phẩm không được để trống.",
                ErrorCode.PROD_003
        );
        Category category = resolveCategory(request.getCategoryId());
        String normalizedSku = (request.getSku() == null || request.getSku().isBlank())
                ? buildNextAvailableSku(category)
                : request.getSku().trim().toUpperCase(Locale.ROOT);
        String serializedAliases = catalogMapper.serializeAliases(request.getAliases());

        Product product = productRepository.findBySkuWithCategory(normalizedSku)
                .orElseGet(() -> Product.builder()
                        .sku(normalizedSku)
                        .active(true)
                        .build());

        product.setSku(normalizedSku);
        product.setCategory(category);
        product.setName(cleanedName);
        product.setAliasesJson(serializedAliases);
        if (product.getId() == null) {
            product.setActive(true);
        }

        Product saved = productRepository.saveAndFlush(product);
        return buildOverview(catalogMapper.toProductResponse(saved));
    }

    @Override
    @Transactional
    public CatalogOverviewResponse upsertColor(UpsertColorRequest request) {
        String normalizedCode = requireNormalizedCode(
                request.getCode(),
                "Mã màu sắc không được để trống.",
                ErrorCode.COL_001
        );
        String cleanedName = requireCleanText(
                request.getName(),
                "Tên màu sắc không được để trống.",
                ErrorCode.COL_001
        );

        CatalogColor color = colorRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseGet(() -> CatalogColor.builder()
                        .code(normalizedCode)
                        .ambiguous(false)
                        .build());

        boolean targetAmbiguous = request.getAmbiguous() != null
                ? request.getAmbiguous()
                : Boolean.TRUE.equals(color.getAmbiguous());
        String cleanedReason = cleanOptionalText(request.getReason());
        if (cleanedReason == null && request.getAmbiguous() == null) {
            cleanedReason = color.getAmbiguousReason();
        }

        validateAmbiguousColorRule(color, targetAmbiguous, cleanedReason);

        color.setCode(normalizedCode);
        color.setName(cleanedName);
        color.setAliasesJson(catalogMapper.serializeAliases(request.getAliases()));
        color.setAmbiguous(targetAmbiguous);
        color.setAmbiguousReason(targetAmbiguous ? cleanedReason : null);

        CatalogColor saved = colorRepository.saveAndFlush(color);
        return buildOverview(catalogMapper.toColorResponse(saved));
    }

    @Override
    @Transactional
    public CatalogOverviewResponse deleteProductBySku(String sku) {
        return updateProductStatus(sku, false);
    }

    @Override
    @Transactional
    public CatalogOverviewResponse updateProductStatus(String sku, boolean active) {
        String normalizedSku = requireNormalizedCode(
                sku,
                "Mã SKU sản phẩm không được để trống.",
                ErrorCode.PROD_003
        );
        Product product = productRepository.findBySkuWithCategory(normalizedSku)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy sản phẩm có mã SKU '" + normalizedSku + "' trong danh mục.",
                        ErrorCode.PROD_001
                ));

        boolean currentlyActive = Boolean.TRUE.equals(product.getActive());
        if (currentlyActive == active) {
            String stateText = active ? "đang kinh doanh" : "ngừng kinh doanh";
            throw new BadRequestException(
                    "Sản phẩm có mã SKU '" + normalizedSku + "' hiện đã ở trạng thái " + stateText + ".",
                    ErrorCode.PROD_003
            );
        }

        product.setActive(active);
        productRepository.save(product);

        List<ProductVariant> variants = variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId());
        if (!variants.isEmpty()) {
            variants.forEach(variant -> variant.setActive(active));
            variantRepository.saveAll(variants);
        }

        productRepository.flush();
        return buildOverview(catalogMapper.toProductResponse(product));
    }

    @Override
    @Transactional
    public CatalogOverviewResponse deleteColorByCode(String code) {
        String normalizedCode = requireNormalizedCode(
                code,
                "Mã màu sắc không được để trống.",
                ErrorCode.COL_001
        );
        CatalogColor color = colorRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy màu sắc với mã '" + normalizedCode + "' trong danh mục.",
                        ErrorCode.COL_002
                ));
        if (variantRepository.existsByColorCodeIgnoreCase(color.getCode())) {
            throw new BadRequestException(
                    "Không thể xóa màu '" + color.getName() + "' (" + color.getCode()
                            + ") vì đang có biến thể sản phẩm sử dụng màu này. Vui lòng xóa hoặc đổi màu các biến thể liên quan trước.",
                    ErrorCode.COL_001
            );
        }

        colorRepository.delete(color);
        colorRepository.flush();
        return buildOverview(null);
    }

    @Override
    @Transactional(readOnly = true)
    public long countCategories() {
        return categoryRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveProducts() {
        return productRepository.findAllActiveWithCategory().size();
    }

    private CatalogOverviewResponse buildOverview(Object savedItem) {
        List<CategoryResponse> categories = categoryRepository.findAllByOrderByCategoryCodeAsc().stream()
                .map(catalogMapper::toCategoryResponse)
                .toList();

        List<ProductResponse> products = productRepository.findAllActiveWithCategory().stream()
                .map(catalogMapper::toProductResponse)
                .toList();

        List<ColorResponse> colors = colorRepository.findAllByOrderByCodeAsc().stream()
                .sorted(Comparator
                        .comparing((CatalogColor c) -> Boolean.TRUE.equals(c.getAmbiguous()))
                        .thenComparing(CatalogColor::getCode, String.CASE_INSENSITIVE_ORDER))
                .map(catalogMapper::toColorResponse)
                .toList();

        List<SizeResponse> sizes = sizeRepository.findAllByOrderByCodeAsc().stream()
                .sorted(Comparator
                        .comparing((CatalogSize s) -> Boolean.TRUE.equals(s.getAmbiguous()))
                        .thenComparingInt(s -> CANONICAL_SIZE_ORDER.getOrDefault(s.getCode().toUpperCase(Locale.ROOT), 99))
                        .thenComparing(CatalogSize::getCode, String.CASE_INSENSITIVE_ORDER))
                .map(catalogMapper::toSizeResponse)
                .toList();

        return CatalogOverviewResponse.builder()
                .saved(savedItem)
                .categories(categories)
                .products(products)
                .colors(colors)
                .sizes(sizes)
                .build();
    }

    private Category resolveCategory(String rawCategoryKey) {
        if (rawCategoryKey == null || rawCategoryKey.isBlank()) {
            throw new BadRequestException("Nhóm sản phẩm không được để trống.", ErrorCode.CAT_001);
        }
        String trimmed = rawCategoryKey.trim();
        return categoryRepository.findByCategoryCodeIgnoreCase(trimmed)
                .or(() -> categoryRepository.findById(trimmed))
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy nhóm sản phẩm với mã '" + trimmed + "'. Vui lòng chọn nhóm áo hợp lệ trong danh mục.",
                        ErrorCode.CAT_001
                ));
    }

    private void validateAmbiguousColorRule(CatalogColor existingColor, boolean targetAmbiguous, String cleanedReason) {
        if (targetAmbiguous && (cleanedReason == null || cleanedReason.isBlank())) {
            throw new BadRequestException(
                    "Màu sắc ở trạng thái mơ hồ bắt buộc phải nhập lý do mơ hồ để AI gợi ý câu hỏi CSKH.",
                    ErrorCode.COL_001
            );
        }
        if (targetAmbiguous
                && existingColor.getId() != null
                && !Boolean.TRUE.equals(existingColor.getAmbiguous())
                && variantRepository.existsByColorCodeIgnoreCase(existingColor.getCode())) {
            throw new BadRequestException(
                    "Không thể chuyển màu '" + existingColor.getName() + "' sang trạng thái mơ hồ vì đang có biến thể sản phẩm sử dụng màu này.",
                    ErrorCode.COL_001
            );
        }
    }

    private boolean matchesCategory(Product product, String normalizedCategory) {
        if (normalizedCategory == null) {
            return true;
        }
        Category category = product.getCategory();
        if (category == null) {
            return false;
        }
        return normalizedCategory.equalsIgnoreCase(category.getCategoryCode())
                || normalizedCategory.equalsIgnoreCase(category.getId());
    }

    private String requireNormalizedCode(String raw, String errorMessage, ErrorCode errorCode) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException(errorMessage, errorCode);
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String requireCleanText(String raw, String errorMessage, ErrorCode errorCode) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException(errorMessage, errorCode);
        }
        return TextUtils.toNfc(raw).replaceAll("\\s+", " ").trim();
    }

    private String cleanOptionalText(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return TextUtils.toNfc(raw).replaceAll("\\s+", " ").trim();
    }

    private String normalizeCodeOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Auto-generates the next sequential SKU for a category across ALL products (including inactive ones),
     * e.g. CAT-AK with AK-01, AK-02 (inactive), AK-03 -> AK-04.
     */
    private String buildNextAvailableSku(Category category) {
        String prefix = extractCategorySkuPrefix(category);
        Pattern pattern = Pattern.compile("^" + Pattern.quote(prefix) + "-(\\d+)$", Pattern.CASE_INSENSITIVE);
        int maxNumber = 0;

        for (Product existing : productRepository.findBySkuStartingWithIgnoreCase(prefix + "-")) {
            if (existing.getSku() == null) {
                continue;
            }
            Matcher matcher = pattern.matcher(existing.getSku().trim());
            if (matcher.matches()) {
                try {
                    int num = Integer.parseInt(matcher.group(1));
                    if (num > maxNumber) {
                        maxNumber = num;
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore non-32-bit suffixes
                }
            }
        }

        int nextNumber = maxNumber + 1;
        String candidate = formatSequentialSku(prefix, nextNumber);
        while (productRepository.findBySkuWithCategory(candidate).isPresent()) {
            nextNumber++;
            candidate = formatSequentialSku(prefix, nextNumber);
        }
        return candidate;
    }

    private String extractCategorySkuPrefix(Category category) {
        String code = category.getCategoryCode().trim().toUpperCase(Locale.ROOT);
        if (code.startsWith("CAT-") && code.length() > 4) {
            return code.substring(4);
        }
        return code;
    }

    private String formatSequentialSku(String prefix, int number) {
        return String.format("%s-%02d", prefix, number);
    }
}
