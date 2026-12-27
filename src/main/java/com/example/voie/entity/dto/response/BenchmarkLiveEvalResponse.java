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
public class BenchmarkLiveEvalResponse {
    private String engine;
    private String phenomenonFilter;
    private int totalSamples;
    private int recordExactMatchCount;
    private double recordExactMatchRate;
    private double fieldStatusAccuracy;
    private double normalizedExactMatch;
    private double falseFillRate;
    private double totalLatencyMs;
    private double avgLatencyMs;
    private List<BenchmarkLiveSampleResultResponse> results;
}
