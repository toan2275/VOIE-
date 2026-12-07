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
public class ReportSummaryResponse {
    private Long totalDraftOrders;
    private Long confirmedOrders;
    private Long pendingOrders;
    private Long rejectedOrders;
    private Long totalSalePosts;
    private Long totalCommentsProcessed;
    private Long totalCustomers;
    private Map<String, Long> fieldErrorBreakdown;
}
