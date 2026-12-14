package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.FieldStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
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
public class DraftOrderItemRequest {

    @Size(max = 20)
    private String sku;

    @Size(max = 36)
    private String variantId;

    @Size(max = 20)
    private String categoryCode;

    @NotBlank(message = "Raw product text must not be blank")
    @Size(max = 255)
    private String rawProductText;

    private Integer quantity;

    private Integer unitPriceVnd;

    @Size(max = 50)
    private String color;

    @Size(max = 20)
    private String size;

    private FieldStatus skuStatus;
}
