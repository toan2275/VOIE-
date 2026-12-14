package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.FieldStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class SuggestOrderItemRequest {

    @Size(max = 20)
    private String sku;

    @Size(max = 150)
    private String productName;

    @Size(max = 255)
    private String rawProductText;

    private Integer quantity;

    @Size(max = 50)
    private String color;

    @Size(max = 20)
    private String size;

    private Integer unitPriceVnd;

    private FieldStatus skuStatus;
}
