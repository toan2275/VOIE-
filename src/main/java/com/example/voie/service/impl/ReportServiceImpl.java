package com.example.voie.service.impl;

import com.example.voie.entity.Customer;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.HitlFeedback;
import com.example.voie.entity.PostComment;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.response.ReportDashboardResponse;
import com.example.voie.entity.dto.response.ReportDashboardResponse.ChartPointItem;
import com.example.voie.entity.dto.response.ReportDashboardResponse.FeaturedCommentItem;
import com.example.voie.entity.dto.response.ReportDashboardResponse.KpiMetrics;
import com.example.voie.entity.dto.response.ReportDashboardResponse.RecentOrderItem;
import com.example.voie.entity.dto.response.ReportDashboardResponse.RecentPostItem;
import com.example.voie.entity.dto.response.ReportDashboardResponse.TopProductItem;
import com.example.voie.entity.dto.response.ReportSummaryResponse;
import com.example.voie.entity.dto.response.ReportSummaryResponse.DailyMetricPoint;
import com.example.voie.entity.dto.response.ReportSummaryResponse.RecentCommentSummary;
import com.example.voie.entity.dto.response.ReportSummaryResponse.RecentOrderSummary;
import com.example.voie.entity.dto.response.ReportSummaryResponse.TopProductStat;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.ConversationStatus;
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
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final int DEFAULT_SUMMARY_DAYS = 7;
    private static final int MAX_SUMMARY_DAYS = 30;
    private static final int SUMMARY_RECENT_LIMIT = 5;
    private static final DateTimeFormatter DAY_LABEL_FMT = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter MONTH_LABEL_FMT = DateTimeFormatter.ofPattern("MM/yyyy");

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
        int chartDays = (days == null || days <= 0) ? DEFAULT_SUMMARY_DAYS : Math.min(days, MAX_SUMMARY_DAYS);
        LocalDateTime cutoff = (days != null && days > 0)
                ? LocalDate.now().minusDays(chartDays - 1L).atStartOfDay()
                : null;

        List<DraftOrder> allOrders = draftOrderRepository.findAllWithItemsInRange(null, null);
        List<DraftOrder> scopedOrders = cutoff == null
                ? allOrders
                : allOrders.stream().filter(o -> o.getCreatedAt() != null && !o.getCreatedAt().isBefore(cutoff)).toList();
        List<PostComment> allComments = postCommentRepository.findWithDetailsInRange(null, null);
        List<PostComment> scopedComments = cutoff == null
                ? allComments
                : allComments.stream().filter(c -> c.getCreatedAt() != null && !c.getCreatedAt().isBefore(cutoff)).toList();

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
                totalRevenueVnd += resolveOrderAmountVnd(order);
                confirmedOrders.add(order);
            } else if (status == OrderStatus.PENDING_REVIEW) {
                pendingCount++;
            } else if (status == OrderStatus.REJECTED) {
                rejectedCount++;
            } else if (status == OrderStatus.CANCELLED || status == OrderStatus.RETURNED) {
                cancelledCount++;
            }
        }

        long totalOrders = scopedOrders.size();
        double conversionRate = totalOrders > 0 ? roundOneDecimal((confirmedCount * 100.0) / totalOrders) : 0.0;
        long totalComments = scopedComments.size();
        long processedComments = scopedComments.stream()
                .filter(c -> c.getReplyStatus() != CommentReplyStatus.PENDING)
                .count();

        List<Customer> customers = customerRepository.findAll();
        List<HitlFeedback> feedbacks = hitlFeedbackRepository.findAll();
        CatalogLookup catalogLookup = buildCatalogLookup();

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
                .dailySeries(buildSummaryDailySeries(allOrders, chartDays))
                .topProducts(buildSummaryTopProducts(confirmedOrders, catalogLookup))
                .recentComments(buildSummaryRecentComments(allComments))
                .recentOrders(buildSummaryRecentOrders(allOrders, catalogLookup))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReportDashboardResponse getDashboardAnalytics(String rawRange) {
        LocalDateTime now = LocalDateTime.now();
        RangeWindow window = resolveRangeWindow(rawRange, now);

        List<DraftOrder> orders = draftOrderRepository.findAllWithItemsInRange(window.startAt(), window.endAt());
        List<PostComment> comments = postCommentRepository.findWithDetailsInRange(window.startAt(), window.endAt());
        List<SalePost> posts = salePostRepository.findWithProductInRange(window.startAt(), window.endAt());

        List<DraftOrder> previousOrders = window.hasPrevious()
                ? draftOrderRepository.findAllWithItemsInRange(window.prevStartAt(), window.prevEndAt())
                : List.of();
        List<PostComment> previousComments = window.hasPrevious()
                ? postCommentRepository.findWithDetailsInRange(window.prevStartAt(), window.prevEndAt())
                : List.of();

        long activeConversations = conversationSessionRepository.countByStatusIn(
                List.of(ConversationStatus.OPEN, ConversationStatus.IN_PROGRESS)
        );

        CatalogLookup catalogLookup = buildCatalogLookup();

        KpiMetrics kpis = buildKpis(
                window,
                orders,
                comments,
                posts,
                previousOrders,
                previousComments,
                activeConversations
        );

        List<ChartPointItem> chartPoints = buildChartPoints(window, now, orders);
        List<TopProductItem> topProducts = buildTopProducts(orders, catalogLookup);
        List<FeaturedCommentItem> featuredComments = buildFeaturedComments(comments);
        List<RecentOrderItem> recentOrders = buildRecentOrders(orders, catalogLookup);
        List<RecentPostItem> recentPosts = buildRecentPosts(posts, catalogLookup);

        return ReportDashboardResponse.builder()
                .range(window.rangeKey())
                .rangeLabel(window.label())
                .generatedAt(now)
                .kpis(kpis)
                .chartPoints(chartPoints)
                .topProducts(topProducts)
                .featuredComments(featuredComments)
                .recentOrders(recentOrders)
                .recentPosts(recentPosts)
                .build();
    }

    private KpiMetrics buildKpis(
            RangeWindow window,
            List<DraftOrder> orders,
            List<PostComment> comments,
            List<SalePost> posts,
            List<DraftOrder> previousOrders,
            List<PostComment> previousComments,
            long activeConversations
    ) {
        long totalComments = comments.size();
        long prevComments = previousComments.size();

        long totalOrders = orders.size();
        long prevOrdersCount = previousOrders.size();

        long confirmedOrders = countByStatus(orders, OrderStatus.CONFIRMED);
        long pendingOrders = countByStatus(orders, OrderStatus.PENDING_REVIEW);
        long rejectedOrCancelled = countByStatus(orders, OrderStatus.REJECTED)
                + countByStatus(orders, OrderStatus.CANCELLED)
                + countByStatus(orders, OrderStatus.RETURNED);

        long commentOrders = comments.stream()
                .map(PostComment::getDraftOrder)
                .filter(d -> d != null && d.getId() != null)
                .map(DraftOrder::getId)
                .distinct()
                .count();

        long confirmedRevenue = sumRevenueByStatus(orders, OrderStatus.CONFIRMED);
        long prevConfirmedRevenue = sumRevenueByStatus(previousOrders, OrderStatus.CONFIRMED);
        long pipelineRevenue = sumRevenueByStatus(orders, OrderStatus.PENDING_REVIEW);

        double closeRate = totalOrders > 0
                ? roundOneDecimal((confirmedOrders * 100.0) / totalOrders)
                : 0.0;

        Double closeRateDelta = null;
        if (window.hasPrevious() && prevOrdersCount > 0) {
            long prevConfirmed = countByStatus(previousOrders, OrderStatus.CONFIRMED);
            double prevCloseRate = (prevConfirmed * 100.0) / prevOrdersCount;
            closeRateDelta = roundOneDecimal(closeRate - prevCloseRate);
        }

        return KpiMetrics.builder()
                .totalComments(totalComments)
                .previousComments(prevComments)
                .commentsDeltaPercent(window.hasPrevious() ? computePercentDelta(totalComments, prevComments) : null)
                .totalOrders(totalOrders)
                .previousOrders(prevOrdersCount)
                .ordersDeltaPercent(window.hasPrevious() ? computePercentDelta(totalOrders, prevOrdersCount) : null)
                .confirmedOrders(confirmedOrders)
                .pendingOrders(pendingOrders)
                .rejectedOrCancelledOrders(rejectedOrCancelled)
                .commentOrders(commentOrders)
                .confirmedRevenueVnd(confirmedRevenue)
                .previousConfirmedRevenueVnd(prevConfirmedRevenue)
                .revenueDeltaPercent(window.hasPrevious() ? computePercentDelta(confirmedRevenue, prevConfirmedRevenue) : null)
                .pipelineRevenueVnd(pipelineRevenue)
                .closeRatePercent(closeRate)
                .closeRateDeltaPoints(closeRateDelta)
                .totalPosts(posts.size())
                .activeConversations(activeConversations)
                .build();
    }

    private List<ChartPointItem> buildChartPoints(
            RangeWindow window,
            LocalDateTime now,
            List<DraftOrder> orders
    ) {
        if ("today".equals(window.rangeKey())) {
            return buildHourlyTodayChart(orders);
        }

        LocalDate endDate = now.toLocalDate();
        LocalDate startDate;
        if ("7d".equals(window.rangeKey())) {
            startDate = endDate.minusDays(6);
        } else if ("30d".equals(window.rangeKey())) {
            startDate = endDate.minusDays(29);
        } else {
            LocalDate earliestOrderDate = orders.stream()
                    .map(DraftOrder::getCreatedAt)
                    .filter(dt -> dt != null)
                    .map(LocalDateTime::toLocalDate)
                    .min(LocalDate::compareTo)
                    .orElse(endDate.minusDays(6));
            long spanDays = ChronoUnit.DAYS.between(earliestOrderDate, endDate);
            if (spanDays > 30) {
                return buildMonthlyChart(earliestOrderDate, endDate, orders);
            }
            startDate = earliestOrderDate.isBefore(endDate.minusDays(6))
                    ? earliestOrderDate
                    : endDate.minusDays(6);
        }

        Map<LocalDate, MutableBucket> buckets = new LinkedHashMap<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            buckets.put(d, new MutableBucket(d.toString(), d.format(DAY_LABEL_FMT)));
        }

        for (DraftOrder order : orders) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            LocalDate orderDate = order.getCreatedAt().toLocalDate();
            MutableBucket bucket = buckets.get(orderDate);
            if (bucket != null) {
                accumulateOrderBucket(bucket, order);
            }
        }

        return buckets.values().stream()
                .map(this::toChartPoint)
                .toList();
    }

    private List<ChartPointItem> buildHourlyTodayChart(List<DraftOrder> orders) {
        List<MutableBucket> slots = new ArrayList<>();
        String[] labels = {"00h", "04h", "08h", "12h", "16h", "20h"};
        for (int i = 0; i < labels.length; i++) {
            slots.add(new MutableBucket("H" + i, labels[i]));
        }

        for (DraftOrder order : orders) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            int slotIndex = Math.min(5, Math.max(0, order.getCreatedAt().getHour() / 4));
            accumulateOrderBucket(slots.get(slotIndex), order);
        }

        return slots.stream().map(this::toChartPoint).toList();
    }

    private List<ChartPointItem> buildMonthlyChart(
            LocalDate startDate,
            LocalDate endDate,
            List<DraftOrder> orders
    ) {
        YearMonth startMonth = YearMonth.from(startDate);
        YearMonth endMonth = YearMonth.from(endDate);
        Map<YearMonth, MutableBucket> buckets = new LinkedHashMap<>();
        for (YearMonth m = startMonth; !m.isAfter(endMonth); m = m.plusMonths(1)) {
            buckets.put(m, new MutableBucket(m.toString(), m.format(MONTH_LABEL_FMT)));
        }

        for (DraftOrder order : orders) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            YearMonth ym = YearMonth.from(order.getCreatedAt());
            MutableBucket bucket = buckets.get(ym);
            if (bucket != null) {
                accumulateOrderBucket(bucket, order);
            }
        }

        return buckets.values().stream().map(this::toChartPoint).toList();
    }

    private void accumulateOrderBucket(MutableBucket bucket, DraftOrder order) {
        bucket.orderCount++;
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            bucket.confirmedOrderCount++;
            bucket.revenueVnd += resolveOrderAmountVnd(order);
        }
    }

    private ChartPointItem toChartPoint(MutableBucket bucket) {
        double millions = Math.round((bucket.revenueVnd / 1_000_000.0) * 100.0) / 100.0;
        return ChartPointItem.builder()
                .bucketKey(bucket.key)
                .dateLabel(bucket.label)
                .orderCount(bucket.orderCount)
                .confirmedOrderCount(bucket.confirmedOrderCount)
                .revenueVnd(bucket.revenueVnd)
                .revenueMillions(millions)
                .build();
    }

    private List<TopProductItem> buildTopProducts(List<DraftOrder> orders, CatalogLookup lookup) {
        Map<String, ProductAccumulator> statsByKey = new LinkedHashMap<>();
        long totalConfirmedUnits = 0L;
        long totalPendingUnits = 0L;

        for (DraftOrder order : orders) {
            if (order.getStatus() == OrderStatus.CANCELLED
                    || order.getStatus() == OrderStatus.REJECTED
                    || order.getStatus() == OrderStatus.RETURNED) {
                continue;
            }
            boolean isConfirmed = order.getStatus() == OrderStatus.CONFIRMED;
            boolean isPending = order.getStatus() == OrderStatus.PENDING_REVIEW;
            if (!isConfirmed && !isPending) {
                continue;
            }

            for (DraftOrderItem item : order.getItems()) {
                int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 1;
                long unitPrice = item.getUnitPriceVnd() != null ? item.getUnitPriceVnd() : 0L;
                long lineAmount = unitPrice * qty;

                String sku = isNonBlank(item.getSku()) ? item.getSku().trim().toUpperCase(Locale.ROOT) : "";
                String productName = resolveItemDisplayName(item, lookup);
                String key = !sku.isEmpty() ? sku : "TEXT:" + productName.toLowerCase(Locale.ROOT);
                String categoryCode = isNonBlank(item.getCategoryCode())
                        ? item.getCategoryCode().trim().toUpperCase(Locale.ROOT)
                        : lookup.categoryBySku.getOrDefault(sku, "");
                String imageUrl = resolveItemImageUrl(item, sku, lookup);

                ProductAccumulator acc = statsByKey.computeIfAbsent(key, k ->
                        new ProductAccumulator(sku, productName, categoryCode, imageUrl)
                );
                if (!isNonBlank(acc.imageUrl) && isNonBlank(imageUrl)) {
                    acc.imageUrl = imageUrl;
                }
                if (isConfirmed) {
                    acc.soldQuantity += qty;
                    acc.revenueVnd += lineAmount;
                    totalConfirmedUnits += qty;
                } else {
                    acc.pendingQuantity += qty;
                    totalPendingUnits += qty;
                }
            }
        }

        final long shareDenom = totalConfirmedUnits > 0 ? totalConfirmedUnits : Math.max(totalPendingUnits, 1L);
        final boolean useConfirmedForShare = totalConfirmedUnits > 0;

        List<ProductAccumulator> sorted = statsByKey.values().stream()
                .sorted(Comparator
                        .comparingLong((ProductAccumulator a) -> a.soldQuantity).reversed()
                        .thenComparing(Comparator.comparingLong((ProductAccumulator a) -> a.pendingQuantity).reversed())
                        .thenComparing(Comparator.comparingLong((ProductAccumulator a) -> a.revenueVnd).reversed()))
                .limit(5)
                .toList();

        List<TopProductItem> result = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            ProductAccumulator acc = sorted.get(i);
            long basis = useConfirmedForShare ? acc.soldQuantity : acc.pendingQuantity;
            double share = roundOneDecimal((basis * 100.0) / shareDenom);
            result.add(TopProductItem.builder()
                    .rank(i + 1)
                    .sku(acc.sku)
                    .productName(acc.productName)
                    .categoryCode(acc.categoryCode)
                    .imageUrl(acc.imageUrl)
                    .soldQuantity(acc.soldQuantity)
                    .pendingQuantity(acc.pendingQuantity)
                    .revenueVnd(acc.revenueVnd)
                    .sharePercent(share)
                    .build());
        }
        return result;
    }

    private List<FeaturedCommentItem> buildFeaturedComments(List<PostComment> comments) {
        return comments.stream()
                .limit(6)
                .map(c -> FeaturedCommentItem.builder()
                        .id(c.getId())
                        .salePostId(c.getSalePost() != null ? c.getSalePost().getId() : null)
                        .postCode(c.getSalePost() != null ? c.getSalePost().getPostCode() : null)
                        .postTitle(c.getSalePost() != null ? c.getSalePost().getTitle() : null)
                        .authorName(c.getAuthorName())
                        .commentText(c.getCommentText())
                        .intent(c.getIntent())
                        .replyStatus(c.getReplyStatus())
                        .draftOrderId(c.getDraftOrder() != null ? c.getDraftOrder().getId() : null)
                        .draftOrderCode(c.getDraftOrder() != null ? c.getDraftOrder().getOrderCode() : null)
                        .draftOrderStatus(c.getDraftOrder() != null ? c.getDraftOrder().getStatus() : null)
                        .createdAt(c.getCreatedAt())
                        .build())
                .toList();
    }

    private List<RecentOrderItem> buildRecentOrders(List<DraftOrder> orders, CatalogLookup lookup) {
        return orders.stream()
                .limit(8)
                .map(o -> RecentOrderItem.builder()
                        .id(o.getId())
                        .orderCode(o.getOrderCode())
                        .customerName(isNonBlank(o.getCustomerName()) ? o.getCustomerName() : "Khách lẻ")
                        .phone(o.getPhone())
                        .productSummary(summarizeOrderProducts(o, lookup))
                        .itemCount(o.getItems() != null ? o.getItems().size() : 0)
                        .totalAmountVnd(resolveOrderAmountVnd(o))
                        .status(o.getStatus())
                        .extractionEngine(o.getExtractionEngine())
                        .createdAt(o.getCreatedAt())
                        .build())
                .toList();
    }

    private List<RecentPostItem> buildRecentPosts(List<SalePost> posts, CatalogLookup lookup) {
        List<SalePost> topPosts = posts.stream().limit(6).toList();
        if (topPosts.isEmpty()) {
            return List.of();
        }
        List<String> postIds = topPosts.stream().map(SalePost::getId).toList();
        Map<String, Long> commentCounts = toCountMap(postCommentRepository.countBySalePostIds(postIds));
        Map<String, Long> orderCommentCounts = toCountMap(postCommentRepository.countOrderCommentsBySalePostIds(postIds));

        return topPosts.stream()
                .map(sp -> {
                    String sku = sp.getProduct() != null ? sp.getProduct().getSku() : null;
                    String skuKey = sku != null ? sku.toUpperCase(Locale.ROOT) : "";
                    return RecentPostItem.builder()
                            .id(sp.getId())
                            .postCode(sp.getPostCode())
                            .title(sp.getTitle())
                            .platform(sp.getPlatform() != null ? sp.getPlatform().name() : null)
                            .status(sp.getStatus() != null ? sp.getStatus().name() : null)
                            .productSku(sku)
                            .productName(sp.getProduct() != null ? sp.getProduct().getName() : null)
                            .imageUrl(lookup.firstImageBySku.get(skuKey))
                            .priceVnd(sp.getPriceVnd())
                            .commentCount(commentCounts.getOrDefault(sp.getId(), 0L))
                            .orderCommentCount(orderCommentCounts.getOrDefault(sp.getId(), 0L))
                            .createdAt(sp.getCreatedAt())
                            .build();
                })
                .toList();
    }

    private CatalogLookup buildCatalogLookup() {
        CatalogLookup lookup = new CatalogLookup();
        for (Product product : productRepository.findAllWithCategory()) {
            if (!isNonBlank(product.getSku())) {
                continue;
            }
            String skuKey = product.getSku().trim().toUpperCase(Locale.ROOT);
            lookup.productNameBySku.put(skuKey, product.getName());
            if (product.getCategory() != null && isNonBlank(product.getCategory().getCategoryCode())) {
                lookup.categoryBySku.put(skuKey, product.getCategory().getCategoryCode().trim().toUpperCase(Locale.ROOT));
            }
        }
        for (ProductVariant variant : productVariantRepository.findAllWithProduct()) {
            String imageUrl = isNonBlank(variant.getImageUrl()) ? variant.getImageUrl().trim() : null;
            if (imageUrl == null) {
                continue;
            }
            lookup.imageByVariantId.put(variant.getId(), imageUrl);
            String skuKey = variant.getProduct() != null && isNonBlank(variant.getProduct().getSku())
                    ? variant.getProduct().getSku().trim().toUpperCase(Locale.ROOT)
                    : "";
            if (!skuKey.isEmpty()) {
                lookup.firstImageBySku.putIfAbsent(skuKey, imageUrl);
                String comboKey = buildVariantComboKey(skuKey, variant.getColorCode(), variant.getSizeCode());
                lookup.imageBySkuColorSize.putIfAbsent(comboKey, imageUrl);
            }
        }
        return lookup;
    }

    private String resolveItemDisplayName(DraftOrderItem item, CatalogLookup lookup) {
        if (isNonBlank(item.getSku())) {
            String catalogName = lookup.productNameBySku.get(item.getSku().trim().toUpperCase(Locale.ROOT));
            if (isNonBlank(catalogName)) {
                return catalogName;
            }
        }
        return isNonBlank(item.getRawProductText()) ? item.getRawProductText().trim() : "Sản phẩm VOIE";
    }

    private String resolveItemImageUrl(DraftOrderItem item, String sku, CatalogLookup lookup) {
        if (isNonBlank(item.getVariantId())) {
            String img = lookup.imageByVariantId.get(item.getVariantId().trim());
            if (isNonBlank(img)) {
                return img;
            }
        }
        if (!sku.isEmpty()) {
            String comboKey = buildVariantComboKey(sku, item.getColor(), item.getSize());
            String exact = lookup.imageBySkuColorSize.get(comboKey);
            if (isNonBlank(exact)) {
                return exact;
            }
            return lookup.firstImageBySku.get(sku);
        }
        return null;
    }

    private String buildVariantComboKey(String sku, String color, String size) {
        String c = isNonBlank(color) ? color.trim().toUpperCase(Locale.ROOT) : "";
        String s = isNonBlank(size) ? size.trim().toUpperCase(Locale.ROOT) : "";
        return sku + "|" + c + "|" + s;
    }

    private String summarizeOrderProducts(DraftOrder order, CatalogLookup lookup) {
        List<DraftOrderItem> items = order.getItems();
        if (items == null || items.isEmpty()) {
            return isNonBlank(order.getRawMessage()) ? order.getRawMessage().trim() : "Đơn hàng VOIE";
        }
        DraftOrderItem first = items.get(0);
        String name = resolveItemDisplayName(first, lookup);
        List<String> attrs = new ArrayList<>();
        if (isNonBlank(first.getColor())) {
            attrs.add(first.getColor().trim());
        }
        if (isNonBlank(first.getSize())) {
            attrs.add(first.getSize().trim());
        }
        int qty = first.getQuantity() != null && first.getQuantity() > 0 ? first.getQuantity() : 1;
        String base = attrs.isEmpty()
                ? "%s x%d".formatted(name, qty)
                : "%s (%s) x%d".formatted(name, String.join(", ", attrs), qty);
        if (items.size() > 1) {
            return "%s +%d SP".formatted(base, items.size() - 1);
        }
        return base;
    }

    private int resolveOrderAmountVnd(DraftOrder order) {
        if (order.getTotalAmountVnd() != null && order.getTotalAmountVnd() > 0) {
            return order.getTotalAmountVnd();
        }
        int sum = 0;
        if (order.getItems() != null) {
            for (DraftOrderItem item : order.getItems()) {
                int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 1;
                int unitPrice = item.getUnitPriceVnd() != null ? item.getUnitPriceVnd() : 0;
                sum += unitPrice * qty;
            }
        }
        return sum;
    }

    private long sumRevenueByStatus(List<DraftOrder> orders, OrderStatus status) {
        long sum = 0L;
        for (DraftOrder order : orders) {
            if (order.getStatus() == status) {
                sum += resolveOrderAmountVnd(order);
            }
        }
        return sum;
    }

    private long countByStatus(List<DraftOrder> orders, OrderStatus status) {
        long count = 0L;
        for (DraftOrder order : orders) {
            if (order.getStatus() == status) {
                count++;
            }
        }
        return count;
    }

    private Double computePercentDelta(long current, long previous) {
        if (previous <= 0L) {
            return null;
        }
        double delta = ((current - previous) * 100.0) / previous;
        return roundOneDecimal(delta);
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private Map<String, Long> toCountMap(List<Object[]> rows) {
        Map<String, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] != null && row[1] != null) {
                map.put(String.valueOf(row[0]), ((Number) row[1]).longValue());
            }
        }
        return map;
    }

    private RangeWindow resolveRangeWindow(String rawRange, LocalDateTime now) {
        String key = rawRange == null ? "7d" : rawRange.trim().toLowerCase(Locale.ROOT);
        LocalDate today = now.toLocalDate();
        return switch (key) {
            case "today" -> new RangeWindow(
                    "today",
                    "Hôm nay",
                    today.atStartOfDay(),
                    now,
                    today.minusDays(1).atStartOfDay(),
                    today.atStartOfDay().minusNanos(1)
            );
            case "30d" -> new RangeWindow(
                    "30d",
                    "30 ngày qua",
                    today.minusDays(29).atStartOfDay(),
                    now,
                    today.minusDays(59).atStartOfDay(),
                    today.minusDays(29).atStartOfDay().minusNanos(1)
            );
            case "all" -> new RangeWindow(
                    "all",
                    "Tất cả",
                    null,
                    null,
                    null,
                    null
            );
            default -> new RangeWindow(
                    "7d",
                    "7 ngày qua",
                    today.minusDays(6).atStartOfDay(),
                    now,
                    today.minusDays(13).atStartOfDay(),
                    today.minusDays(6).atStartOfDay().minusNanos(1)
            );
        };
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private record RangeWindow(
            String rangeKey,
            String label,
            LocalDateTime startAt,
            LocalDateTime endAt,
            LocalDateTime prevStartAt,
            LocalDateTime prevEndAt
    ) {
        boolean hasPrevious() {
            return prevStartAt != null && prevEndAt != null;
        }
    }

    private static final class MutableBucket {
        final String key;
        final String label;
        long orderCount = 0L;
        long confirmedOrderCount = 0L;
        long revenueVnd = 0L;

        MutableBucket(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    private static final class ProductAccumulator {
        final String sku;
        final String productName;
        final String categoryCode;
        String imageUrl;
        long soldQuantity = 0L;
        long pendingQuantity = 0L;
        long revenueVnd = 0L;

        ProductAccumulator(String sku, String productName, String categoryCode, String imageUrl) {
            this.sku = sku;
            this.productName = productName;
            this.categoryCode = categoryCode;
            this.imageUrl = imageUrl;
        }
    }

    private List<DailyMetricPoint> buildSummaryDailySeries(List<DraftOrder> orders, int chartDays) {
        LocalDate today = LocalDate.now();
        Map<LocalDate, long[]> buckets = new LinkedHashMap<>();
        for (int i = chartDays - 1; i >= 0; i--) {
            buckets.put(today.minusDays(i), new long[]{0L, 0L, 0L});
        }
        for (DraftOrder order : orders) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            long[] bucket = buckets.get(order.getCreatedAt().toLocalDate());
            if (bucket == null) {
                continue;
            }
            bucket[0]++;
            if (order.getStatus() == OrderStatus.CONFIRMED) {
                bucket[1]++;
                bucket[2] += resolveOrderAmountVnd(order);
            }
        }
        List<DailyMetricPoint> series = new ArrayList<>(buckets.size());
        for (Map.Entry<LocalDate, long[]> entry : buckets.entrySet()) {
            LocalDate day = entry.getKey();
            long[] val = entry.getValue();
            series.add(DailyMetricPoint.builder()
                    .dateLabel(day.format(DAY_LABEL_FMT))
                    .isoDate(day.toString())
                    .orderCount(val[0])
                    .confirmedCount(val[1])
                    .revenueVnd(val[2])
                    .build());
        }
        return series;
    }

    private List<TopProductStat> buildSummaryTopProducts(List<DraftOrder> confirmedOrders, CatalogLookup lookup) {
        return buildTopProducts(confirmedOrders, lookup).stream()
                .map(item -> TopProductStat.builder()
                        .sku(item.getSku())
                        .productName(item.getProductName())
                        .imageUrl(item.getImageUrl())
                        .soldQty(item.getSoldQuantity())
                        .revenueVnd(item.getRevenueVnd())
                        .sharePercent(item.getSharePercent())
                        .build())
                .toList();
    }

    private List<RecentCommentSummary> buildSummaryRecentComments(List<PostComment> comments) {
        List<PostComment> latest = comments.stream()
                .sorted(Comparator.comparing(PostComment::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(SUMMARY_RECENT_LIMIT)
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
                    .max(Comparator.comparing(ConversationSession::getLastMessageAt, Comparator.nullsLast(Comparator.naturalOrder())))
                    .map(ConversationSession::getId)
                    .orElse(null);
        }
        return null;
    }

    private List<RecentOrderSummary> buildSummaryRecentOrders(List<DraftOrder> orders, CatalogLookup lookup) {
        return orders.stream()
                .sorted(Comparator.comparing(DraftOrder::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(SUMMARY_RECENT_LIMIT)
                .map(o -> RecentOrderSummary.builder()
                        .id(o.getId())
                        .orderCode(o.getOrderCode())
                        .customerName(isNonBlank(o.getCustomerName())
                                ? o.getCustomerName()
                                : (o.getPhone() != null ? o.getPhone() : "Chưa rõ tên"))
                        .productSummary(summarizeOrderProducts(o, lookup))
                        .totalAmountVnd(o.getTotalAmountVnd())
                        .status(o.getStatus() != null ? o.getStatus().name() : OrderStatus.PENDING_REVIEW.name())
                        .createdAt(o.getCreatedAt())
                        .build())
                .toList();
    }

    private Map<String, Long> buildCustomerTierBreakdown(List<Customer> customers) {
        Map<String, Long> breakdown = new LinkedHashMap<>();
        breakdown.put("BRONZE", 0L);
        breakdown.put("SILVER", 0L);
        breakdown.put("GOLD", 0L);
        breakdown.put("DIAMOND", 0L);
        for (Customer c : customers) {
            String tier = c.getTier() == null ? "BRONZE" : switch (c.getTier().trim().toUpperCase(Locale.ROOT)) {
                case "DIAMOND" -> "DIAMOND";
                case "GOLD", "VIP" -> "GOLD";
                case "SILVER", "RETURNING" -> "SILVER";
                default -> "BRONZE";
            };
            breakdown.put(tier, breakdown.getOrDefault(tier, 0L) + 1L);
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

    private static final class CatalogLookup {
        final Map<String, String> productNameBySku = new HashMap<>();
        final Map<String, String> categoryBySku = new HashMap<>();
        final Map<String, String> imageByVariantId = new HashMap<>();
        final Map<String, String> imageBySkuColorSize = new HashMap<>();
        final Map<String, String> firstImageBySku = new HashMap<>();
    }
}
