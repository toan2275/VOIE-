package com.example.voie.service.impl;

import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.Customer;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.HitlFeedback;
import com.example.voie.entity.PostComment;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.dto.response.ReportSummaryResponse;
import com.example.voie.entity.dto.response.ReportSummaryResponse.DailyMetricPoint;
import com.example.voie.entity.dto.response.ReportSummaryResponse.RecentCommentSummary;
import com.example.voie.entity.dto.response.ReportSummaryResponse.RecentOrderSummary;
import com.example.voie.entity.dto.response.ReportSummaryResponse.TopProductStat;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.repository.ConversationSessionRepository;
import com.example.voie.repository.CustomerRepository;
import com.example.voie.repository.DraftOrderRepository;
import com.example.voie.repository.HitlFeedbackRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.ProductRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final int DEFAULT_CHART_DAYS = 7;
    private static final int MAX_CHART_DAYS = 30;
    private static final int RECENT_LIMIT = 5;
    private static final int TOP_PRODUCTS_LIMIT = 5;
    private static final DateTimeFormatter SHORT_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM");

    private final DraftOrderRepository draftOrderRepository;
    private final SalePostRepository salePostRepository;
    private final PostCommentRepository postCommentRepository;
    private final CustomerRepository customerRepository;
    private final HitlFeedbackRepository hitlFeedbackRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ConversationSessionRepository conversationSessionRepository;

    @Override
    @Transactional(readOnly = true)
    public ReportSummaryResponse getOperationalSummary(Integer days) {
        int chartDays = resolveChartDays(days);
        LocalDateTime cutoff = (days != null && days > 0)
                ? LocalDate.now().minusDays(chartDays - 1L).atStartOfDay()
                : null;

        List<DraftOrder> allOrders = draftOrderRepository.findAll();
        List<DraftOrder> scopedOrders = filterOrdersByCutoff(allOrders, cutoff);
        List<PostComment> allComments = postCommentRepository.findAll();
        List<PostComment> scopedComments = filterCommentsByCutoff(allComments, cutoff);

        long confirmedCount = 0L;
        long pendingCount = 0L;
        long rejectedCount = 0L;
        long cancelledCount = 0L;
        long totalRevenueVnd = 0L;
        List<DraftOrder> confirmedOrders = new ArrayList<>();

        for (DraftOrder order : scopedOrders) {
            OrderStatus status = order.getStatus();
            if (status == OrderStatus.CONFIRMED) {
                confirmedCount++;
                totalRevenueVnd += safeOrderRevenue(order);
                confirmedOrders.add(order);
            } else if (status == OrderStatus.PENDING_REVIEW) {
                pendingCount++;
            } else if (status == OrderStatus.REJECTED) {
                rejectedCount++;
            } else if (status == OrderStatus.CANCELLED) {
                cancelledCount++;
            }
        }

        long totalOrders = scopedOrders.size();
        double conversionRate = totalOrders > 0
                ? roundOneDecimal((confirmedCount * 100.0) / totalOrders)
                : 0.0;

        long totalComments = scopedComments.size();
        long processedComments = scopedComments.stream()
                .filter(c -> c.getReplyStatus() != CommentReplyStatus.PENDING)
                .count();

        List<Customer> customers = customerRepository.findAll();
        List<HitlFeedback> feedbacks = hitlFeedbackRepository.findAll();

        return ReportSummaryResponse.builder()
                .totalDraftOrders(totalOrders)
                .confirmedOrders(confirmedCount)
                .pendingOrders(pendingCount)
                .rejectedOrders(rejectedCount)
                .cancelledOrders(cancelledCount)
                .totalRevenueVnd(totalRevenueVnd)
                .conversionRatePercent(conversionRate)
                .totalSalePosts(salePostRepository.count())
                .totalComments(totalComments)
                .totalCommentsProcessed(processedComments)
                .totalCustomers((long) customers.size())
                .customerTierBreakdown(buildCustomerTierBreakdown(customers))
                .fieldErrorBreakdown(buildFieldErrorBreakdown(feedbacks))
                .dailySeries(buildDailySeries(allOrders, chartDays))
                .topProducts(buildTopProducts(confirmedOrders))
                .recentComments(buildRecentComments(allComments))
                .recentOrders(buildRecentOrders(allOrders))
                .build();
    }

    private int resolveChartDays(Integer days) {
        if (days == null || days <= 0) {
            return DEFAULT_CHART_DAYS;
        }
        return Math.min(days, MAX_CHART_DAYS);
    }

    private List<DraftOrder> filterOrdersByCutoff(List<DraftOrder> orders, LocalDateTime cutoff) {
        if (cutoff == null) {
            return orders;
        }
        return orders.stream()
                .filter(o -> o.getCreatedAt() != null && !o.getCreatedAt().isBefore(cutoff))
                .toList();
    }

    private List<PostComment> filterCommentsByCutoff(List<PostComment> comments, LocalDateTime cutoff) {
        if (cutoff == null) {
            return comments;
        }
        return comments.stream()
                .filter(c -> c.getCreatedAt() != null && !c.getCreatedAt().isBefore(cutoff))
                .toList();
    }

    private List<DailyMetricPoint> buildDailySeries(List<DraftOrder> orders, int chartDays) {
        LocalDate today = LocalDate.now();
        Map<LocalDate, long[]> buckets = new LinkedHashMap<>();
        for (int i = chartDays - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            buckets.put(day, new long[]{0L, 0L, 0L}); // [orderCount, confirmedCount, revenueVnd]
        }

        for (DraftOrder order : orders) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            LocalDate day = order.getCreatedAt().toLocalDate();
            long[] bucket = buckets.get(day);
            if (bucket == null) {
                continue;
            }
            bucket[0]++;
            if (order.getStatus() == OrderStatus.CONFIRMED) {
                bucket[1]++;
                bucket[2] += safeOrderRevenue(order);
            }
        }

        List<DailyMetricPoint> series = new ArrayList<>(buckets.size());
        for (Map.Entry<LocalDate, long[]> entry : buckets.entrySet()) {
            LocalDate day = entry.getKey();
            long[] val = entry.getValue();
            series.add(DailyMetricPoint.builder()
                    .dateLabel(day.format(SHORT_DATE_FMT))
                    .isoDate(day.toString())
                    .orderCount(val[0])
                    .confirmedCount(val[1])
                    .revenueVnd(val[2])
                    .build());
        }
        return series;
    }

    private List<TopProductStat> buildTopProducts(List<DraftOrder> confirmedOrders) {
        Map<String, ProductAccumulator> accMap = new HashMap<>();
        long totalSoldQty = 0L;

        for (DraftOrder order : confirmedOrders) {
            if (order.getItems() == null) {
                continue;
            }
            for (DraftOrderItem item : order.getItems()) {
                int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 1;
                long lineRev = item.getUnitPriceVnd() != null ? (long) item.getUnitPriceVnd() * qty : 0L;
                String sku = item.getSku() != null && !item.getSku().isBlank()
                        ? item.getSku().trim().toUpperCase()
                        : null;
                String key = sku != null ? sku : normalizeFallbackKey(item.getRawProductText());
                String displayName = item.getRawProductText() != null && !item.getRawProductText().isBlank()
                        ? item.getRawProductText().trim()
                        : (sku != null ? sku : "Sản phẩm chưa gắn SKU");

                ProductAccumulator acc = accMap.computeIfAbsent(key, k -> new ProductAccumulator(sku, displayName));
                acc.soldQty += qty;
                acc.revenueVnd += lineRev;
                totalSoldQty += qty;
            }
        }

        if (accMap.isEmpty()) {
            return List.of();
        }

        Map<String, Product> productBySku = new HashMap<>();
        for (Product product : productRepository.findAll()) {
            if (product.getSku() != null) {
                productBySku.put(product.getSku().toUpperCase(), product);
            }
        }
        Map<String, String> imageByProductId = resolveProductImages();

        final long denominator = Math.max(1L, totalSoldQty);
        return accMap.values().stream()
                .sorted(Comparator.comparingLong((ProductAccumulator a) -> a.soldQty)
                        .thenComparingLong(a -> a.revenueVnd)
                        .reversed())
                .limit(TOP_PRODUCTS_LIMIT)
                .map(acc -> {
                    Product prod = acc.sku != null ? productBySku.get(acc.sku) : null;
                    String name = prod != null ? prod.getName() : acc.fallbackName;
                    String imageUrl = prod != null ? imageByProductId.get(prod.getId()) : null;
                    double share = roundOneDecimal((acc.soldQty * 100.0) / denominator);
                    return TopProductStat.builder()
                            .sku(acc.sku)
                            .productName(name)
                            .imageUrl(imageUrl)
                            .soldQty(acc.soldQty)
                            .revenueVnd(acc.revenueVnd)
                            .sharePercent(share)
                            .build();
                })
                .toList();
    }

    private Map<String, String> resolveProductImages() {
        Map<String, String> imageByProductId = new HashMap<>();
        for (ProductVariant variant : productVariantRepository.findAll()) {
            if (variant.getProduct() == null || variant.getImageUrl() == null || variant.getImageUrl().isBlank()) {
                continue;
            }
            String productId = variant.getProduct().getId();
            if (Boolean.TRUE.equals(variant.getActive()) || !imageByProductId.containsKey(productId)) {
                imageByProductId.putIfAbsent(productId, variant.getImageUrl().trim());
            }
        }
        return imageByProductId;
    }

    private List<RecentCommentSummary> buildRecentComments(List<PostComment> comments) {
        List<PostComment> latest = comments.stream()
                .sorted(Comparator.comparing(
                        PostComment::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(RECENT_LIMIT)
                .toList();
        if (latest.isEmpty()) {
            return List.of();
        }
        List<ConversationSession> allSessions = conversationSessionRepository.findAll();
        return latest.stream()
                .map(c -> RecentCommentSummary.builder()
                        .id(c.getId())
                        .postId(c.getSalePost() != null ? c.getSalePost().getId() : null)
                        .postCode(c.getSalePost() != null ? c.getSalePost().getPostCode() : null)
                        .conversationId(resolveConversationIdForComment(c, allSessions))
                        .authorName(c.getAuthorName())
                        .commentText(c.getCommentText())
                        .replyStatus(c.getReplyStatus() != null ? c.getReplyStatus().name() : "PENDING")
                        .createdAt(c.getCreatedAt())
                        .build())
                .toList();
    }

    private String resolveConversationIdForComment(PostComment comment, List<ConversationSession> sessions) {
        String draftOrderId = comment.getDraftOrder() != null ? comment.getDraftOrder().getId() : null;
        if (draftOrderId != null) {
            for (ConversationSession s : sessions) {
                if (s.getLinkedDraftOrder() != null && draftOrderId.equals(s.getLinkedDraftOrder().getId())) {
                    return s.getId();
                }
            }
        }
        String commentId = comment.getId();
        for (ConversationSession s : sessions) {
            if (s.getExternalThreadId() != null && commentId != null && s.getExternalThreadId().contains(commentId)) {
                return s.getId();
            }
        }
        String author = comment.getAuthorName() != null ? comment.getAuthorName().trim() : "";
        if (!author.isEmpty()) {
            return sessions.stream()
                    .filter(s -> s.getCustomerName() != null && s.getCustomerName().trim().equalsIgnoreCase(author))
                    .max(Comparator.comparing(
                            ConversationSession::getLastMessageAt,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .map(ConversationSession::getId)
                    .orElse(null);
        }
        return null;
    }

    private List<RecentOrderSummary> buildRecentOrders(List<DraftOrder> orders) {
        return orders.stream()
                .sorted(Comparator.comparing(
                        DraftOrder::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(RECENT_LIMIT)
                .map(o -> RecentOrderSummary.builder()
                        .id(o.getId())
                        .orderCode(o.getOrderCode())
                        .customerName(o.getCustomerName() != null && !o.getCustomerName().isBlank()
                                ? o.getCustomerName()
                                : (o.getPhone() != null ? o.getPhone() : "Chưa rõ tên"))
                        .productSummary(summarizeOrderItems(o.getItems()))
                        .totalAmountVnd(o.getTotalAmountVnd())
                        .status(o.getStatus() != null ? o.getStatus().name() : OrderStatus.PENDING_REVIEW.name())
                        .createdAt(o.getCreatedAt())
                        .build())
                .toList();
    }

    private String summarizeOrderItems(List<DraftOrderItem> items) {
        if (items == null || items.isEmpty()) {
            return "—";
        }
        DraftOrderItem first = items.get(0);
        String qtyPart = first.getQuantity() != null ? first.getQuantity() + "x " : "";
        String base = qtyPart + (first.getRawProductText() != null ? first.getRawProductText() : (first.getSku() != null ? first.getSku() : "Áo"));
        if (items.size() > 1) {
            return base + " (+" + (items.size() - 1) + " SP)";
        }
        return base;
    }

    private Map<String, Long> buildCustomerTierBreakdown(List<Customer> customers) {
        Map<String, Long> breakdown = new LinkedHashMap<>();
        breakdown.put("BRONZE", 0L);
        breakdown.put("SILVER", 0L);
        breakdown.put("GOLD", 0L);
        breakdown.put("DIAMOND", 0L);

        for (Customer c : customers) {
            String normalized = normalizeTier(c.getTier());
            breakdown.put(normalized, breakdown.getOrDefault(normalized, 0L) + 1L);
        }
        return breakdown;
    }

    private Map<String, Long> buildFieldErrorBreakdown(List<HitlFeedback> feedbacks) {
        Map<String, Long> counts = new HashMap<>();
        for (HitlFeedback fb : feedbacks) {
            String raw = fb.getCorrectedFields();
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String cleaned = raw.replace("[", "").replace("]", "").replace("\"", "");
            for (String token : cleaned.split(",")) {
                String field = token.trim();
                if (!field.isEmpty()) {
                    counts.put(field, counts.getOrDefault(field, 0L) + 1L);
                }
            }
        }
        Map<String, Long> sorted = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> sorted.put(e.getKey(), e.getValue()));
        return sorted;
    }

    private String normalizeTier(String rawTier) {
        if (rawTier == null || rawTier.isBlank()) {
            return "BRONZE";
        }
        return switch (rawTier.trim().toUpperCase()) {
            case "DIAMOND" -> "DIAMOND";
            case "GOLD", "VIP" -> "GOLD";
            case "SILVER", "RETURNING" -> "SILVER";
            default -> "BRONZE";
        };
    }

    private long safeOrderRevenue(DraftOrder order) {
        return order.getTotalAmountVnd() != null && order.getTotalAmountVnd() > 0
                ? order.getTotalAmountVnd()
                : 0L;
    }

    private String normalizeFallbackKey(String text) {
        return text == null || text.isBlank() ? "UNKNOWN" : text.trim().toLowerCase();
    }

    private double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private static final class ProductAccumulator {
        final String sku;
        final String fallbackName;
        long soldQty;
        long revenueVnd;

        ProductAccumulator(String sku, String fallbackName) {
            this.sku = sku;
            this.fallbackName = fallbackName;
        }
    }
}
