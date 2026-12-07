package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.UpsertVariantRequest;
import com.example.voie.entity.dto.response.ProductVariantResponse;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.CatalogVariantService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CatalogVariantServiceImpl implements CatalogVariantService {

    private final ProductVariantRepository variantRepository;
    private final ProductRepository productRepository;

    @Override
    public List<ProductVariantResponse> getVariantsByProductSku(String productSku) {
        // TODO: Triển khai truy vấn biến thể giá/tồn kho theo SKU
        return List.of();
    }

    @Override
    public ProductVariantResponse upsertVariant(UpsertVariantRequest request) {
        // TODO: Kiểm tra product/màu/size và lưu biến thể vào DB
        return ProductVariantResponse.builder()
                .productSku(request.getProductSku())
                .variantSku(request.getVariantSku())
                .colorCode(request.getColorCode())
                .sizeCode(request.getSizeCode())
                .priceVnd(request.getPriceVnd())
                .stockQuantity(request.getStockQuantity())
                .imageUrl(request.getImageUrl())
                .active(Boolean.TRUE.equals(request.getActive()))
                .build();
    }
}
