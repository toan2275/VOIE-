package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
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
    private Long cancelledOrders;
    private Long totalRevenueVnd;
    private Double conversionRatePercent;
    private Long totalSalePosts;
    private Long totalComments;
    private Long totalCommentsProcessed;
    private Long totalCustomers;
    private Map<String, Long> customerTierBreakdown;
    private Map<String, Long> fieldErrorBreakdown;
    private List<DailyMetricPoint> dailySeries;
    private List<TopProductStat> topProducts;
    private List<RecentCommentSummary> recentComments;
    private List<RecentOrderSummary> recentOrders;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class DailyMetricPoint {
        private String dateLabel;
        private String isoDate;
        private Long orderCount;
        private Long confirmedCount;
        private Long revenueVnd;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class TopProductStat {
        private String sku;
        private String productName;
        private String imageUrl;
        private Long soldQty;
        private Long revenueVnd;
        private Double sharePercent;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class RecentCommentSummary {
        private String id;
        private String postId;
        private String postCode;
        private String conversationId;
        private String authorName;
        private String commentText;
        private String replyStatus;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class RecentOrderSummary {
        private String id;
        private String orderCode;
        private String customerName;
        private String productSummary;
        private Integer totalAmountVnd;
        private String status;
        private LocalDateTime createdAt;
    }
}
