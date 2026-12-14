package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class CreateConversationRequest {

    @Size(max = 30)
    @Builder.Default
    private String channel = "PANCAKE";

    @NotBlank(message = "Customer name is required")
    @Size(max = 120)
    private String customerName;

    @Size(max = 4000)
    private String initialMessage;

    @Size(max = 50)
    private String assignedTo;
}
