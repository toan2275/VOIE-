package com.example.voie.service;

import com.example.voie.entity.dto.request.UpsertColorRequest;
import com.example.voie.entity.dto.request.UpsertProductRequest;
import com.example.voie.entity.dto.response.CatalogOverviewResponse;
import com.example.voie.entity.dto.response.CategoryResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.ProductResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CatalogService {

    CatalogOverviewResponse getCatalogOverview();

    List<CategoryResponse> getAllCategories();

    PageResponse<ProductResponse> searchProducts(String categoryCode, String keyword, Boolean active, Pageable pageable);

    ProductResponse getProductBySku(String sku);

    String generateNextProductSku(String categoryKey);

    CatalogOverviewResponse upsertProduct(UpsertProductRequest request);

    CatalogOverviewResponse upsertColor(UpsertColorRequest request);

    CatalogOverviewResponse deleteProductBySku(String sku);

    CatalogOverviewResponse updateProductStatus(String sku, boolean active);

    CatalogOverviewResponse deleteColorByCode(String code);

    long countCategories();

    long countActiveProducts();
}
