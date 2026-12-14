package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ProductAdviceItemResponse {
    private String sku;
    private String productName;
    private String categoryCode;
    private Integer minPriceVnd;
    private Integer maxPriceVnd;
    private Integer totalAvailableStock;
    private List<String> availableVariants;
    private Boolean outOfStock;
}
