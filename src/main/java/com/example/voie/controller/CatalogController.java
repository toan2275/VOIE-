package com.example.voie.controller;

import com.example.voie.entity.dto.request.UpsertColorRequest;
import com.example.voie.entity.dto.request.UpsertProductRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.CatalogOverviewResponse;
import com.example.voie.entity.dto.response.CategoryResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.ProductResponse;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.CatalogService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/catalog")
@RequiredArgsConstructor
@Tag(name = "Catalog", description = "Voie shirt categories, grounded SKUs, colors and sizes")
@RateLimit(key = "catalog", limit = 120, duration = 60, type = RateLimitType.IP)
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping
    @Operation(summary = "Get full catalog overview (categories, products, colors, sizes)")
    public ResponseEntity<BaseResponse<CatalogOverviewResponse>> getCatalogOverview() {
        return ResponseEntity.ok(BaseResponse.success(catalogService.getCatalogOverview()));
    }

    @GetMapping("/categories")
    @Operation(summary = "List all shirt categories")
    public ResponseEntity<BaseResponse<List<CategoryResponse>>> getCategories() {
        return ResponseEntity.ok(BaseResponse.success(catalogService.getAllCategories()));
    }

    @GetMapping("/products")
    @Operation(summary = "Search active products by category code or keyword")
    public ResponseEntity<BaseResponse<PageResponse<ProductResponse>>> getProducts(
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("sku").ascending());
        return ResponseEntity.ok(BaseResponse.success(catalogService.searchProducts(categoryCode, keyword, pageable)));
    }

    @GetMapping("/products/{sku}")
    @Operation(summary = "Get product details by SKU")
    public ResponseEntity<BaseResponse<ProductResponse>> getProductBySku(@PathVariable String sku) {
        return ResponseEntity.ok(BaseResponse.success(catalogService.getProductBySku(sku)));
    }

    @PostMapping("/products")
    @PreAuthorize("hasAuthority('PERM_CATALOG_UPDATE')")
    @Operation(summary = "Create or update a shirt product SKU")
    public ResponseEntity<BaseResponse<CatalogOverviewResponse>> upsertProduct(
            @Valid @RequestBody UpsertProductRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                catalogService.upsertProduct(request),
                "Cập nhật sản phẩm vào catalog thành công"));
    }

    @PutMapping("/products/{sku}")
    @PreAuthorize("hasAuthority('PERM_CATALOG_UPDATE')")
    @Operation(summary = "Update a shirt product by SKU")
    public ResponseEntity<BaseResponse<CatalogOverviewResponse>> updateProductBySku(
            @PathVariable String sku,
            @Valid @RequestBody UpsertProductRequest request) {
        request.setSku(sku);
        return ResponseEntity.ok(BaseResponse.success(
                catalogService.upsertProduct(request),
                "Cập nhật sản phẩm vào catalog thành công"));
    }

    @PostMapping("/colors")
    @PreAuthorize("hasAuthority('PERM_CATALOG_UPDATE')")
    @Operation(summary = "Create or update a catalog color")
    public ResponseEntity<BaseResponse<CatalogOverviewResponse>> upsertColor(
            @Valid @RequestBody UpsertColorRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                catalogService.upsertColor(request),
                "Cập nhật màu sắc vào catalog thành công"));
    }
}
