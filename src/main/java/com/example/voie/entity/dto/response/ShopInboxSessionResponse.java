package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.ConversationStatus;
import com.example.voie.entity.enums.MessageSenderType;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Privacy-safe public customer view of a Shop Inbox conversation on /shop.
 * Exposes only conversation turns and public post reference, omitting internal AI prompts and staff CRM notes.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ShopInboxSessionResponse {
    private String conversationId;
    private String threadToken;
    private String salePostId;
    private String commentId;
    private String postCode;
    private String postTitle;
    private String customerName;
    private ConversationStatus status;
    private String linkedDraftOrderCode;
    private List<ShopInboxMessageItem> messages;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class ShopInboxMessageItem {
        private String id;
        private MessageSenderType senderType;
        private String senderName;
        private String messageText;
        private LocalDateTime sentAt;
    }
}
