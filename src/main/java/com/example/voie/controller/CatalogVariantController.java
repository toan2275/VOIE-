package com.example.voie.controller;

import com.example.voie.entity.dto.request.UpsertVariantRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ProductVariantResponse;
import com.example.voie.service.CatalogVariantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/catalog/variants")
@RequiredArgsConstructor
@Tag(name = "Catalog Variants", description = "SKU-Color-Size pricing & inventory variants")
public class CatalogVariantController {

    private final CatalogVariantService variantService;

    @GetMapping("/{sku}")
    @PreAuthorize("hasAuthority('PERM_CATALOG_READ')")
    @Operation(summary = "List price & stock variants by product SKU")
    public BaseResponse<List<ProductVariantResponse>> getVariantsBySku(@PathVariable String sku) {
        return BaseResponse.success(variantService.getVariantsByProductSku(sku));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_CATALOG_UPDATE')")
    @Operation(summary = "Create or update a SKU variant (price, stock, image)")
    public BaseResponse<ProductVariantResponse> upsertVariant(@Valid @RequestBody UpsertVariantRequest request) {
        return BaseResponse.success(variantService.upsertVariant(request), "Lưu biến thể sản phẩm thành công");
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_CATALOG_UPDATE')")
    @Operation(summary = "Delete a SKU variant by ID")
    public BaseResponse<Void> deleteVariant(@PathVariable String id) {
        String deletedSku = variantService.deleteVariant(id);
        return BaseResponse.success(null, "Đã xóa biến thể '" + deletedSku + "' thành công");
    }
}
