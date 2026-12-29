package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.OrderStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ConversationSessionResponse {
    private String id;
    private String channel;
    private String externalThreadId;
    private String customerId;
    private String customerName;
    private ConversationStatus status;
    private String assignedTo;
    private String linkedDraftOrderId;
    private String linkedDraftOrderCode;
    private OrderStatus linkedDraftOrderStatus;
    private String previousDraftOrderId;
    private String previousDraftOrderCode;
    private OrderStatus previousDraftOrderStatus;
    private String previousOrderSummary;
    private String previousCustomerName;
    private String previousPhone;
    private String previousShippingAddress;
    private Integer unreadCount;
    private String lastMessagePreview;
    private String aiSummary;
    private String aiLastIntent;
    private String aiSuggestedReply;
    private String lastExtractedJson;
    private Integer currentOrderRound;
    private LocalDateTime lastMessageAt;
    private List<ConversationMessageResponse> messages;
}
