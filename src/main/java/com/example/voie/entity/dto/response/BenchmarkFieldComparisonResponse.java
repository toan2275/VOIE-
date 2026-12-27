package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class BenchmarkFieldComparisonResponse {
    private String field;
    private String goldStatus;
    private Object goldNormalized;
    private String predStatus;
    private Object predNormalized;
    private boolean statusMatched;
    private boolean valueMatched;
}
