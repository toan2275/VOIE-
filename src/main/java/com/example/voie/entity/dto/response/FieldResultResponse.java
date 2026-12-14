package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.FieldStatus;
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
public class FieldResultResponse {
    private String value;
    private Object normalizedValue;
    private FieldStatus status;
    private String ambiguousReason;
    private List<EvidenceSpanResponse> evidenceSpans;
}
