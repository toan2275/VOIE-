package com.example.voie.entity.dto.response;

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
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class BenchmarkLiveSampleResultResponse {
    private String id;
    private String phenomenon;
    private String text;
    private String orderStatus;
    private int matchedFields;
    private int totalComparableFields;
    private boolean recordExactMatch;
    private boolean statusMatch;
    private boolean falseFill;
    private double latencyMs;
    private List<BenchmarkFieldComparisonResponse> comparisons;
    private ExtractResponse extraction;
}
