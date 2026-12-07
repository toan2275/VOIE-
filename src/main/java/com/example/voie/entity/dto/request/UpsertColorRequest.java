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
public class UpsertColorRequest {

    @NotBlank(message = "Color code must not be blank")
    @Size(max = 30)
    private String code;

    @NotBlank(message = "Color name must not be blank")
    @Size(max = 100)
    private String name;

    private List<String> aliases;
}
