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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class LlmPreprocessResponse {
    private String originalText;
    private String normalizedText;
    private boolean changed;
    private String providerUsed;
    private SpanSourceMode spanSourceMode;
    private List<OffsetMappingSegment> offsetMap;
    private Boolean cached;
    private String note;
    private String fallbackReason;
}
