package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.ExtractionMethod;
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
public class ExtractRequest {

    @NotBlank(message = "Text must not be blank")
    @Size(max = 4000)
    private String text;

    @Builder.Default
    private ExtractionMethod method = ExtractionMethod.M3_hybrid_ner_norm;

    private boolean useLlm;

    private LlmOptionsRequest llm;
}
