package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpsertProductRequest {

    @NotBlank(message = "SKU must not be blank")
    @Size(max = 20)
    private String sku;

    @NotBlank(message = "Category ID must not be blank")
    @Size(max = 20)
    private String categoryId;

    @NotBlank(message = "Name must not be blank")
    @Size(max = 150)
    private String name;

    private List<String> aliases;
}
