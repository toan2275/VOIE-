package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.MessageSenderType;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ConversationMessageResponse {
    private String id;
    private MessageSenderType senderType;
    private String senderName;
    private String messageText;
    private String intent;
    private String externalMessageId;
    private Boolean isAiSuggested;
    private Integer orderRound;
    private LocalDateTime sentAt;
}
