package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.ConversationStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpdateConversationStatusRequest {

    @NotNull(message = "Conversation status is required")
    private ConversationStatus status;

    private String assignedTo;
}
