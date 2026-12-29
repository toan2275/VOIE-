package com.example.voie.mapper;

import com.example.voie.entity.ConversationMessage;
import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.DraftOrderItem;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.OrderStatus;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Maps conversation entities and linked draft order states to API response DTOs.
 */
@Component
public class ConversationMapper {

    public ConversationSessionResponse toSessionResponse(
            ConversationSession session,
            List<ConversationMessageResponse> messages) {
        DraftOrder linkedOrder = session.getLinkedDraftOrder();
        DraftOrder previousOrder = session.getPreviousDraftOrder();
        DraftOrder referenceOrder = linkedOrder != null ? linkedOrder : previousOrder;
        return ConversationSessionResponse.builder()
                .id(session.getId())
                .channel(session.getChannel())
                .externalThreadId(session.getExternalThreadId())
                .customerId(session.getCustomer() != null ? session.getCustomer().getId() : null)
                .customerName(session.getCustomerName())
                .status(session.getStatus())
                .assignedTo(session.getAssignedTo())
                .linkedDraftOrderId(linkedOrder != null ? linkedOrder.getId() : null)
                .linkedDraftOrderCode(linkedOrder != null ? linkedOrder.getOrderCode() : null)
                .linkedDraftOrderStatus(linkedOrder != null ? linkedOrder.getStatus() : null)
                .previousDraftOrderId(previousOrder != null ? previousOrder.getId() : null)
                .previousDraftOrderCode(previousOrder != null ? previousOrder.getOrderCode() : null)
                .previousDraftOrderStatus(previousOrder != null ? previousOrder.getStatus() : null)
                .previousOrderSummary(summarizeOrder(referenceOrder))
                .previousCustomerName(referenceOrder != null ? referenceOrder.getCustomerName() : null)
                .previousPhone(referenceOrder != null ? referenceOrder.getPhone() : null)
                .previousShippingAddress(referenceOrder != null ? referenceOrder.getShippingAddress() : null)
                .unreadCount(session.getUnreadCount())
                .lastMessagePreview(session.getLastMessagePreview())
                .aiSummary(session.getAiSummary())
                .aiLastIntent(session.getAiLastIntent())
                .aiSuggestedReply(session.getAiSuggestedReply())
                .lastExtractedJson(session.getLastExtractedJson())
                .currentOrderRound(resolveActiveRound(session))
                .lastMessageAt(session.getLastMessageAt())
                .messages(messages)
                .build();
    }

    public String summarizeOrder(DraftOrder order) {
        if (order == null) {
            return null;
        }
        if (!Hibernate.isInitialized(order.getItems()) && order.getItems() == null) {
            return "#" + order.getOrderCode();
        }
        try {
            List<DraftOrderItem> items = order.getItems();
            if (items == null || items.isEmpty()) {
                return "#" + order.getOrderCode();
            }
            return items.stream()
                    .map(it -> {
                        StringBuilder sb = new StringBuilder();
                        if (it.getQuantity() != null && it.getQuantity() > 0) {
                            sb.append(it.getQuantity()).append("x ");
                        }
                        sb.append(it.getRawProductText() != null ? it.getRawProductText() : (it.getSku() != null ? it.getSku() : "Sản phẩm"));
                        if (it.getColor() != null || it.getSize() != null) {
                            sb.append(" (")
                                    .append(it.getColor() != null ? it.getColor() : "?")
                                    .append("/")
                                    .append(it.getSize() != null ? it.getSize() : "?")
                                    .append(")");
                        }
                        return sb.toString();
                    })
                    .collect(Collectors.joining(", "));
        } catch (Exception ex) {
            return "#" + order.getOrderCode();
        }
    }

    public ConversationMessageResponse toMessageResponse(ConversationMessage msg) {
        return ConversationMessageResponse.builder()
                .id(msg.getId())
                .senderType(msg.getSenderType())
                .senderName(msg.getSenderName())
                .messageText(msg.getMessageText())
                .intent(msg.getIntent())
                .externalMessageId(msg.getExternalMessageId())
                .isAiSuggested(msg.getIsAiSuggested())
                .orderRound(msg.getOrderRound() != null ? msg.getOrderRound() : 1)
                .sentAt(msg.getSentAt())
                .build();
    }

    public ConversationStatus mapConversationStatusForOrder(DraftOrder order) {
        if (order == null || order.getStatus() == null) {
            return ConversationStatus.IN_PROGRESS;
        }
        return switch (order.getStatus()) {
            case PENDING_REVIEW -> ConversationStatus.CONVERTED_TO_ORDER;
            case RETURN_REQUESTED -> ConversationStatus.OPEN;
            case CONFIRMED, REJECTED, RETURNED -> ConversationStatus.CLOSED;
            case CANCELLED -> ConversationStatus.IN_PROGRESS;
        };
    }

    public int resolveActiveRound(ConversationSession session) {
        return session != null && session.getCurrentOrderRound() != null && session.getCurrentOrderRound() > 0
                ? session.getCurrentOrderRound()
                : 1;
    }

    public boolean isTerminalOrder(DraftOrder order) {
        if (order == null || order.getStatus() == null) {
            return false;
        }
        return order.getStatus() == OrderStatus.CONFIRMED
                || order.getStatus() == OrderStatus.REJECTED
                || order.getStatus() == OrderStatus.CANCELLED
                || order.getStatus() == OrderStatus.RETURNED;
    }
}
