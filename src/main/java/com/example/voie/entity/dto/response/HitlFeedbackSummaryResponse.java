package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class HitlFeedbackSummaryResponse {
    private long totalCount;
    private long pendingExportCount;
    private long exportedCount;
    private Map<String, Long> fieldErrorBreakdown;
    private Map<String, Long> engineBreakdown;
}
