package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ProductVariantResponse {
    private String id;
    private String productSku;
    private String productName;
    private String variantSku;
    private String colorCode;
    private String sizeCode;
    private Integer priceVnd;
    private Integer stockQuantity;
    private String imageUrl;
    private Boolean active;
}
