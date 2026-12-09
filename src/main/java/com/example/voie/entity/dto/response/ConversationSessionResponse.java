package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.ConversationStatus;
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
public class ConversationSessionResponse {
    private String id;
    private String channel;
    private String externalThreadId;
    private String customerName;
    private ConversationStatus status;
    private String assignedTo;
    private String linkedDraftOrderId;
    private LocalDateTime lastMessageAt;
    private List<ConversationMessageResponse> messages;
}
