package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.ActionType;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class CheckPermissionRequest {

    @NotBlank(message = "Resource is required")
    @Pattern(
            regexp = "^[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*$",
            message = "Resource must use canonical UPPER_SNAKE_CASE format"
    )
    private String resource;

    @NotNull(message = "Action is required")
    private ActionType action;
}
