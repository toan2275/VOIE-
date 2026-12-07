package com.example.voie.mapper;

import com.example.voie.entity.CatalogColor;
import com.example.voie.entity.CatalogSize;
import com.example.voie.entity.Category;
import com.example.voie.entity.Product;
import com.example.voie.entity.dto.response.CategoryResponse;
import com.example.voie.entity.dto.response.ColorResponse;
import com.example.voie.entity.dto.response.ProductResponse;
import com.example.voie.entity.dto.response.SizeResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogMapper {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;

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
        return ProductResponse.builder()
                .id(product.getId())
                .sku(product.getSku())
                .categoryId(product.getCategory().getCategoryCode())
                .categoryCode(product.getCategory().getCategoryCode())
                .categoryName(product.getCategory().getCategoryName())
                .name(product.getName())
                .aliases(parseAliases(product.getAliasesJson()))
                .active(product.getActive())
                .build();
    }

    public ColorResponse toColorResponse(CatalogColor color) {
        return ColorResponse.builder()
                .id(color.getId())
                .code(color.getCode())
                .name(color.getName())
                .aliases(parseAliases(color.getAliasesJson()))
                .ambiguous(color.getAmbiguous())
                .reason(color.getAmbiguousReason())
                .build();
    }

    public SizeResponse toSizeResponse(CatalogSize size) {
        return SizeResponse.builder()
                .id(size.getId())
                .code(size.getCode())
                .aliases(parseAliases(size.getAliasesJson()))
                .ambiguous(size.getAmbiguous())
                .reason(size.getAmbiguousReason())
                .build();
    }

    public List<String> parseAliases(String aliasesJson) {
        if (aliasesJson == null || aliasesJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(aliasesJson, STRING_LIST_TYPE);
        } catch (Exception ex) {
            log.warn("Failed to parse aliases_json: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    public String writeAliases(List<String> aliases) {
        try {
            return objectMapper.writeValueAsString(aliases == null ? Collections.emptyList() : aliases);
        } catch (Exception ex) {
            log.warn("Failed to serialize aliases_json: {}", ex.getMessage());
            return "[]";
        }
    }
}
