package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.SpanSourceMode;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class TurnExtractionResponse {
    private String id;
    private String sender;
    private String text;
    private String originalText;
    private SpanSourceMode spanSourceMode;
    private LlmPreprocessResponse llmPreprocess;
    private String intent;
    private Boolean cancelIntentDetected;
    private EvidenceSpanResponse cancelEvidenceSpan;
    private List<SpanItemResponse> spans;
    private Map<String, FieldResultResponse> fields;
}
