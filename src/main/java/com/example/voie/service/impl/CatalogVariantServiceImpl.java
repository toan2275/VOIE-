package com.example.voie.service.impl;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.request.UpsertVariantRequest;
import com.example.voie.entity.dto.response.ProductVariantResponse;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ConflictException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.mapper.CatalogMapper;
import com.example.voie.repository.CatalogColorRepository;
import com.example.voie.repository.CatalogSizeRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.CatalogVariantService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CatalogVariantServiceImpl implements CatalogVariantService {

    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;
    private final CatalogColorRepository colorRepository;
    private final CatalogSizeRepository sizeRepository;
    private final CatalogMapper catalogMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariantResponse> getVariantsByProductSku(String productSku) {
        Product product = resolveProduct(productSku);
        return variantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId()).stream()
                .map(catalogMapper::toVariantResponse)
                .toList();
    }

    @Override
    @Transactional
    public ProductVariantResponse upsertVariant(UpsertVariantRequest request) {
        Product product = resolveProduct(request.getProductSku());
        CatalogColor color = resolveCanonicalColor(request.getColorCode());
        CatalogSize size = resolveCanonicalSize(request.getSizeCode());
        String requestedVariantSku = catalogMapper.normalizeCodeOrNull(request.getVariantSku());
        String normalizedVariantSku = requestedVariantSku != null
                ? requestedVariantSku
                : String.format("%s-%s-%s", product.getSku(), color.getCode(), size.getCode()).toUpperCase(Locale.ROOT);
        validatePriceAndStock(request.getPriceVnd(), request.getStockQuantity());

        ProductVariant variant = resolveOrPrepareVariant(
                product,
                normalizedVariantSku,
                color,
                size,
                Boolean.TRUE.equals(request.getCreateOnly())
        );
        variant.setProduct(product);
        variant.setVariantSku(normalizedVariantSku);
        variant.setColorCode(color.getCode());
        variant.setSizeCode(size.getCode());
        variant.setPriceVnd(request.getPriceVnd());
        variant.setStockQuantity(request.getStockQuantity());
        variant.setImageUrl(catalogMapper.trimToNull(request.getImageUrl()));
        variant.setActive(request.getActive() == null || request.getActive());

        ProductVariant saved = variantRepository.saveAndFlush(variant);
        return catalogMapper.toVariantResponse(saved);
    }

    @Override
    @Transactional
    public ProductVariantResponse updateVariantStatus(String variantId, boolean active) {
        ProductVariant variant = resolveVariantById(variantId);
        boolean currentlyActive = Boolean.TRUE.equals(variant.getActive());
        if (currentlyActive == active) {
            String stateText = active ? "đang bán" : "tạm ngưng bán";
            throw new BadRequestException(
                    "Phân loại '" + variant.getVariantSku() + "' hiện đã ở trạng thái " + stateText + ".",
                    ErrorCode.VAR_003
            );
        }
        variant.setActive(active);
        ProductVariant saved = variantRepository.saveAndFlush(variant);
        return catalogMapper.toVariantResponse(saved);
    }

    @Override
    @Transactional
    public String deleteVariant(String variantId) {
        ProductVariant variant = resolveVariantById(variantId);
        if (!Boolean.TRUE.equals(variant.getActive())) {
            throw new BadRequestException(
                    "Phân loại '" + variant.getVariantSku() + "' hiện đã ở trạng thái tạm ngưng bán.",
                    ErrorCode.VAR_003
            );
        }
        variant.setActive(false);
        variantRepository.saveAndFlush(variant);
        return variant.getVariantSku();
    }

    private ProductVariant resolveVariantById(String variantId) {
        if (variantId == null || variantId.isBlank()) {
            throw new BadRequestException("Mã định danh phân loại không được để trống.", ErrorCode.VAR_003);
        }
        String trimmedId = variantId.trim();
        return variantRepository.findById(trimmedId)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy phân loại sản phẩm với mã ID '" + trimmedId + "'.",
                        ErrorCode.VAR_001
                ));
    }

    private Product resolveProduct(String rawSku) {
        String normalizedSku = catalogMapper.requireUpperCode(rawSku, "Mã SKU sản phẩm không được để trống.", ErrorCode.VAR_003);
        return productRepository.findBySkuWithCategory(normalizedSku)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy sản phẩm có mã SKU '" + normalizedSku + "' trong danh mục.",
                        ErrorCode.PROD_001
                ));
    }

    private CatalogColor resolveCanonicalColor(String rawColorCode) {
        String normalizedCode = catalogMapper.requireUpperCode(rawColorCode, "Mã màu sắc không được để trống.", ErrorCode.VAR_003);
        CatalogColor color = colorRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy màu sắc với mã '" + normalizedCode + "' trong danh mục.",
                        ErrorCode.COL_002
                ));
        if (Boolean.TRUE.equals(color.getAmbiguous())) {
            throw new BadRequestException(
                    "Màu '" + color.getName() + "' (" + color.getCode() + ") là nhóm màu mơ hồ, chỉ được chọn màu chuẩn để tạo phân loại tồn kho.",
                    ErrorCode.VAR_003
            );
        }
        return color;
    }

    private CatalogSize resolveCanonicalSize(String rawSizeCode) {
        String normalizedCode = catalogMapper.requireUpperCode(rawSizeCode, "Mã kích cỡ không được để trống.", ErrorCode.VAR_003);
        CatalogSize size = sizeRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new NotFoundException(
                        "Không tìm thấy kích cỡ với mã '" + normalizedCode + "' trong danh mục.",
                        ErrorCode.SIZE_001
                ));
        if (Boolean.TRUE.equals(size.getAmbiguous())) {
            throw new BadRequestException(
                    "Kích cỡ '" + size.getCode() + "' là kích cỡ mơ hồ, chỉ được chọn size chuẩn (S, M, L, XL, XXL, FREESIZE) để tạo phân loại.",
                    ErrorCode.VAR_003
            );
        }
        return size;
    }

    private void validatePriceAndStock(Integer priceVnd, Integer stockQuantity) {
        if (priceVnd == null || priceVnd < 0) {
            throw new BadRequestException("Giá bán (VNĐ) phải lớn hơn hoặc bằng 0.", ErrorCode.VAR_003);
        }
        if (stockQuantity == null || stockQuantity < 0) {
            throw new BadRequestException("Số lượng tồn kho phải lớn hơn hoặc bằng 0.", ErrorCode.VAR_003);
        }
    }

    private ProductVariant resolveOrPrepareVariant(
            Product product,
            String variantSku,
            CatalogColor color,
            CatalogSize size,
            boolean createOnly) {
        Optional<ProductVariant> existingBySku = variantRepository.findByVariantSkuIgnoreCase(variantSku);
        Optional<ProductVariant> existingByCombo = variantRepository
                .findByProduct_IdAndColorCodeIgnoreCaseAndSizeCodeIgnoreCase(
                        product.getId(),
                        color.getCode(),
                        size.getCode()
                );

        if (existingBySku.isPresent()) {
            ProductVariant bySku = existingBySku.get();
            if (!Objects.equals(bySku.getProduct().getId(), product.getId())) {
                throw new ConflictException(
                        "Mã phân loại '" + variantSku + "' đã được sử dụng cho sản phẩm '" + bySku.getProduct().getSku() + "'.",
                        ErrorCode.VAR_002
                );
            }
            if (existingByCombo.isPresent() && !Objects.equals(existingByCombo.get().getId(), bySku.getId())) {
                throw new ConflictException(
                        "Tổ hợp sản phẩm '" + product.getSku() + "' – màu '" + color.getName() + "' – size '" + size.getCode()
                                + "' đã tồn tại ở phân loại '" + existingByCombo.get().getVariantSku() + "'.",
                        ErrorCode.VAR_002
                );
            }
            if (createOnly) {
                throwDuplicateOnCreate(bySku);
            }
            return bySku;
        }

        if (existingByCombo.isPresent()) {
            ProductVariant byCombo = existingByCombo.get();
            if (createOnly) {
                throwDuplicateOnCreate(byCombo);
            }
            throw new ConflictException(
                    "Tổ hợp sản phẩm '" + product.getSku() + "' – màu '" + color.getName() + "' – size '" + size.getCode()
                            + "' đã tồn tại với mã phân loại '" + byCombo.getVariantSku()
                            + "'. Vui lòng cập nhật phân loại này thay vì tạo trùng.",
                    ErrorCode.VAR_002
            );
        }

        return ProductVariant.builder()
                .product(product)
                .variantSku(variantSku)
                .colorCode(color.getCode())
                .sizeCode(size.getCode())
                .active(true)
                .build();
    }

    private void throwDuplicateOnCreate(ProductVariant existing) {
        if (!Boolean.TRUE.equals(existing.getActive())) {
            throw new ConflictException(
                    "Phân loại '" + existing.getVariantSku()
                            + "' hiện đang tạm ngưng bán. Bạn có muốn mở bán lại với thông tin vừa nhập không?",
                    ErrorCode.VAR_004
            );
        }
        throw new ConflictException(
                "Phân loại '" + existing.getVariantSku()
                        + "' hiện đang mở bán. Vui lòng dùng chức năng Sửa để cập nhật giá hoặc tồn kho.",
                ErrorCode.VAR_002
        );
    }
}
