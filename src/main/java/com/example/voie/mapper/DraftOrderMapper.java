package com.example.voie.mapper;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.OrderEvidenceSpan;
import com.example.voie.entity.dto.response.DraftOrderItemResponse;
import com.example.voie.entity.dto.response.DraftOrderResponse;
import com.example.voie.entity.dto.response.OrderEvidenceSpanResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DraftOrderMapper {

    public DraftOrderResponse toResponse(DraftOrder order) {
        List<DraftOrderItemResponse> itemResponses = order.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        List<OrderEvidenceSpanResponse> spanResponses = order.getEvidenceSpans().stream()
                .map(this::toSpanResponse)
                .toList();

        return DraftOrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .rawMessage(order.getRawMessage())
                .customerName(order.getCustomerName())
                .phone(order.getPhone())
                .shippingAddress(order.getShippingAddress())
                .deliveryTime(order.getDeliveryTime())
                .priceNote(order.getPriceNote())
                .orderNote(order.getOrderNote())
                .status(order.getStatus())
                .extractionEngine(order.getExtractionEngine())
                .needsManualReview(order.getNeedsManualReview())
                .totalAmountVnd(order.getTotalAmountVnd())
                .orderType(order.getOrderType())
                .exchangeFromOrderId(order.getExchangeFromOrderId())
                .exchangeFromOrderCode(order.getExchangeFromOrderCode())
                .returnReason(order.getReturnReason())
                .cancelReason(order.getCancelReason())
                .cancelledBy(order.getCancelledBy())
                .cancelledAt(order.getCancelledAt())
                .reviewedBy(order.getReviewedBy())
                .reviewedAt(order.getReviewedAt())
                .createdAt(order.getCreatedAt())
                .items(itemResponses)
                .evidenceSpans(spanResponses)
                .build();
    }

    public DraftOrderItemResponse toItemResponse(DraftOrderItem item) {
        return DraftOrderItemResponse.builder()
                .id(item.getId())
                .sku(item.getSku())
                .variantId(item.getVariantId())
                .categoryCode(item.getCategoryCode())
                .rawProductText(item.getRawProductText())
                .quantity(item.getQuantity())
                .quantityStatus(item.getQuantityStatus())
                .color(item.getColor())
                .size(item.getSize())
                .unitPriceVnd(item.getUnitPriceVnd())
                .skuStatus(item.getSkuStatus())
                .build();
    }

    public OrderEvidenceSpanResponse toSpanResponse(OrderEvidenceSpan span) {
        return OrderEvidenceSpanResponse.builder()
                .id(span.getId())
                .label(span.getLabel())
                .startOffset(span.getStartOffset())
                .endOffset(span.getEndOffset())
                .spanText(span.getSpanText())
                .confidence(span.getConfidence())
                .build();
    }
}
