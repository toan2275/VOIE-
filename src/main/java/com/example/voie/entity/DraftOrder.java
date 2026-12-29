package com.example.voie.entity;

import com.example.voie.entity.enums.OrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "draft_orders")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class DraftOrder extends BaseEntity {

    @Column(name = "order_code", nullable = false, unique = true, length = 32)
    private String orderCode;

    @Column(name = "raw_message", nullable = false, length = 4000)
    private String rawMessage;

    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "shipping_address", length = 500)
    private String shippingAddress;

    @Column(name = "delivery_time", length = 120)
    private String deliveryTime;

    @Column(name = "price_note", length = 100)
    private String priceNote;

    @Column(name = "order_note", length = 1000)
    private String orderNote;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private OrderStatus status = OrderStatus.PENDING_REVIEW;

    @Column(name = "extraction_engine", length = 50)
    private String extractionEngine;

    @Column(name = "needs_manual_review", nullable = false)
    @Builder.Default
    private Boolean needsManualReview = true;

    @Column(name = "total_amount_vnd")
    private Integer totalAmountVnd;

    @Column(name = "order_type", nullable = false, length = 30)
    @Builder.Default
    private String orderType = "STANDARD";

    @Column(name = "exchange_from_order_id", length = 36, columnDefinition = "char(36)")
    private String exchangeFromOrderId;

    @Column(name = "exchange_from_order_code", length = 32)
    private String exchangeFromOrderCode;

    @Column(name = "return_reason", length = 500)
    private String returnReason;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "cancelled_by", length = 50)
    private String cancelledBy;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "reviewed_by", length = 50)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "draftOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DraftOrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "draftOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderEvidenceSpan> evidenceSpans = new ArrayList<>();

    public void addItem(DraftOrderItem item) {
        items.add(item);
        item.setDraftOrder(this);
    }

    public void addEvidenceSpan(OrderEvidenceSpan span) {
        evidenceSpans.add(span);
        span.setDraftOrder(this);
    }
}
