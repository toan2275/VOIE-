package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.ExtractionMethod;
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
public class CompareModelOutputResponse {
    private ExtractionMethod method;
    private String orderStatus;
    private List<TurnExtractionResponse> turns;
    private Map<String, FieldResultResponse> fields;
    private List<LineOrderItemResponse> lineItems;
    private List<OverrideHistoryResponse> overrideHistory;
    private List<ExtractionWarningResponse> conflictWarnings;
    private List<ExtractionWarningResponse> warnings;
    private double latencyMs;
}
