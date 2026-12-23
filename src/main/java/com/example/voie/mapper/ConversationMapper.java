package com.example.voie.mapper;

import com.example.voie.entity.ConversationMessage;
import com.example.voie.entity.ConversationSession;
import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.dto.response.ConversationMessageResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Maps conversation entities and linked draft order states to API response DTOs.
 */
@Component
public class ConversationMapper {

    public ConversationSessionResponse toSessionResponse(
            ConversationSession session,
            List<ConversationMessageResponse> messages) {
        DraftOrder linkedOrder = session.getLinkedDraftOrder();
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
            case CONFIRMED, REJECTED -> ConversationStatus.CLOSED;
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
                || order.getStatus() == OrderStatus.CANCELLED;
    }
}
