package com.example.voie.entity.dto.response;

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
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class TurnExtractionResponse {
    private String id;
    private String text;
    private String originalText;
    private LlmPreprocessResponse llmPreprocess;
    private String intent;
    private List<SpanItemResponse> spans;
    private Map<String, FieldResultResponse> fields;
}
