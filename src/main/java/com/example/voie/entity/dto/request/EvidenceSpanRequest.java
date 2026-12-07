package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.EntityLabel;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class EvidenceSpanRequest {

    @NotNull(message = "Label is required")
    private EntityLabel label;

    @NotNull(message = "Start offset is required")
    @Min(0)
    private Integer startOffset;

    @NotNull(message = "End offset is required")
    @Min(1)
    private Integer endOffset;

    @NotBlank(message = "Span text must not be blank")
    @Size(max = 500)
    private String spanText;

    private Double confidence;
}
