package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.ExtractionMethod;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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
public class ExtractTurnsRequest {

    @Valid
    @NotEmpty(message = "Turns must not be empty")
    private List<TurnInputRequest> turns;

    @Builder.Default
    private ExtractionMethod method = ExtractionMethod.M3_hybrid_ner_norm;

    private boolean useLlm;

    private LlmOptionsRequest llm;
}
