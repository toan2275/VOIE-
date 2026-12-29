package com.example.voie.entity.dto.response;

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
@NoArgsConstructor
@AllArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class DraftOrderResponse {
    private String id;
    private String orderCode;
    private String rawMessage;
    private String customerName;
    private String phone;
    private String shippingAddress;
    private String deliveryTime;
    private String priceNote;
    private String orderNote;
    private OrderStatus status;
    private String extractionEngine;
    private Boolean needsManualReview;
    private Integer totalAmountVnd;
    private String orderType;
    private String exchangeFromOrderId;
    private String exchangeFromOrderCode;
    private String returnReason;
    private String cancelReason;
    private String cancelledBy;
    private LocalDateTime cancelledAt;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private List<DraftOrderItemResponse> items;
    private List<OrderEvidenceSpanResponse> evidenceSpans;
}
