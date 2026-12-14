package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.FieldStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class DraftOrderItemResponse {
    private String id;
    private String sku;
    private String variantId;
    private String categoryCode;
    private String rawProductText;
    private Integer quantity;
    private FieldStatus quantityStatus;
    private String color;
    private String size;
    private Integer unitPriceVnd;
    private FieldStatus skuStatus;
}
