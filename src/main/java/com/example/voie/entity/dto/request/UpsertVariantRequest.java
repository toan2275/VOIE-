package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpsertVariantRequest {
    @NotBlank
    private String productSku;
    @NotBlank
    private String variantSku;
    @NotBlank
    private String colorCode;
    @NotBlank
    private String sizeCode;
    @Min(0)
    private Integer priceVnd = 0;
    @Min(0)
    private Integer stockQuantity = 0;
    private String imageUrl;
    private Boolean active = true;
}
