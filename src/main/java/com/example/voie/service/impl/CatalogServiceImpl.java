package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.UpsertColorRequest;
import com.example.voie.entity.dto.request.UpsertProductRequest;
import com.example.voie.entity.dto.response.CatalogOverviewResponse;
import com.example.voie.entity.dto.response.CategoryResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.ProductResponse;
import com.example.voie.repository.CategoryRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CatalogServiceImpl implements CatalogService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Override
    public CatalogOverviewResponse getCatalogOverview() {
        // TODO: Triển khai truy vấn overview danh mục, sản phẩm, màu sắc & kích cỡ
        return CatalogOverviewResponse.builder()
                .categories(List.of())
                .products(List.of())
                .colors(List.of())
                .sizes(List.of())
                .build();
    }

    @Override
    public List<CategoryResponse> getAllCategories() {
        // TODO: Triển khai danh sách nhóm áo
        return List.of();
    }

    @Override
    public PageResponse<ProductResponse> searchProducts(String categoryCode, String keyword, Pageable pageable) {
        // TODO: Triển khai tìm kiếm & phân trang sản phẩm
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public ProductResponse getProductBySku(String sku) {
        // TODO: Triển khai lấy chi tiết sản phẩm theo SKU
        return ProductResponse.builder().sku(sku).build();
    }

    @Override
    public CatalogOverviewResponse upsertProduct(UpsertProductRequest request) {
        // TODO: Triển khai lưu/cập nhật sản phẩm SKU vào DB
        ProductResponse savedStub = ProductResponse.builder()
                .sku(request.getSku())
                .categoryCode(request.getCategoryId())
                .name(request.getName())
                .aliases(request.getAliases() != null ? request.getAliases() : List.of())
                .active(true)
                .build();
        return CatalogOverviewResponse.builder()
                .saved(savedStub)
                .categories(List.of())
                .products(List.of())
                .colors(List.of())
                .sizes(List.of())
                .build();
    }

    @Override
    public CatalogOverviewResponse upsertColor(UpsertColorRequest request) {
        // TODO: Triển khai lưu/cập nhật màu sắc vào DB
        return getCatalogOverview();
    }

    @Override
    public long countCategories() {
        return categoryRepository.count();
    }

    @Override
    public long countActiveProducts() {
        return productRepository.count();
    }
}
