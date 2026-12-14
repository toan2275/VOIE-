package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.MessageSenderType;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class AppendConversationMessageRequest {
    @NotNull
    private MessageSenderType senderType;
    private String senderName;
    @NotBlank
    private String messageText;
    private String intent;
    private Boolean isAiSuggested;
}
