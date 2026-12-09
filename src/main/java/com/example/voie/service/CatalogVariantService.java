package com.example.voie.service;

import com.example.voie.entity.dto.request.UpsertVariantRequest;
import com.example.voie.entity.dto.response.ProductVariantResponse;

import java.util.List;

public interface CatalogVariantService {
    List<ProductVariantResponse> getVariantsByProductSku(String productSku);
    ProductVariantResponse upsertVariant(UpsertVariantRequest request);
    String deleteVariant(String variantId);
}
