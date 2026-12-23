package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.OrderStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ReportDashboardResponse {

    private String range;
    private String rangeLabel;
    private LocalDateTime generatedAt;
    private KpiMetrics kpis;
    private List<ChartPointItem> chartPoints;
    private List<TopProductItem> topProducts;
    private List<FeaturedCommentItem> featuredComments;
    private List<RecentOrderItem> recentOrders;
    private List<RecentPostItem> recentPosts;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class KpiMetrics {
        private long totalComments;
        private long previousComments;
        private Double commentsDeltaPercent;

        private long totalOrders;
        private long previousOrders;
        private Double ordersDeltaPercent;

        private long confirmedOrders;
        private long pendingOrders;
        private long rejectedOrCancelledOrders;
        private long commentOrders;

        private long confirmedRevenueVnd;
        private long previousConfirmedRevenueVnd;
        private Double revenueDeltaPercent;
        private long pipelineRevenueVnd;

        private double closeRatePercent;
        private Double closeRateDeltaPoints;

        private long totalPosts;
        private long activeConversations;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class ChartPointItem {
        private String bucketKey;
        private String dateLabel;
        private long orderCount;
        private long confirmedOrderCount;
        private long revenueVnd;
        private double revenueMillions;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class TopProductItem {
        private int rank;
        private String sku;
        private String productName;
        private String categoryCode;
        private String imageUrl;
        private long soldQuantity;
        private long pendingQuantity;
        private long revenueVnd;
        private double sharePercent;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class FeaturedCommentItem {
        private String id;
        private String salePostId;
        private String postCode;
        private String postTitle;
        private String authorName;
        private String commentText;
        private CommentIntent intent;
        private CommentReplyStatus replyStatus;
        private String draftOrderId;
        private String draftOrderCode;
        private OrderStatus draftOrderStatus;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class RecentOrderItem {
        private String id;
        private String orderCode;
        private String customerName;
        private String phone;
        private String productSummary;
        private int itemCount;
        private Integer totalAmountVnd;
        private OrderStatus status;
        private String extractionEngine;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class RecentPostItem {
        private String id;
        private String postCode;
        private String title;
        private String platform;
        private String status;
        private String productSku;
        private String productName;
        private String imageUrl;
        private Integer priceVnd;
        private long commentCount;
        private long orderCommentCount;
        private LocalDateTime createdAt;
    }
}
