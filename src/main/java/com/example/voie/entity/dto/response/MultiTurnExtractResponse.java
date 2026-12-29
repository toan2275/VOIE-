package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.ExtractionMethod;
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
public class MultiTurnExtractResponse {
    private ExtractionMethod method;
    private SpanSourceMode spanSourceMode;
    private String orderStatus;
    private Boolean cancelIntentDetected;
    private EvidenceSpanResponse cancelEvidenceSpan;
    private Boolean returnIntentDetected;
    private EvidenceSpanResponse returnEvidenceSpan;
    private Boolean exchangeIntentDetected;
    private EvidenceSpanResponse exchangeEvidenceSpan;
    private Integer estimatedTotalVnd;
    private Boolean outOfStock;
    private List<TurnExtractionResponse> turns;
    private Map<String, FieldResultResponse> fields;
    private List<LineOrderItemResponse> lineItems;
    private List<OverrideHistoryResponse> overrideHistory;
    private List<ExtractionWarningResponse> conflictWarnings;
    private List<ExtractionWarningResponse> warnings;
}
