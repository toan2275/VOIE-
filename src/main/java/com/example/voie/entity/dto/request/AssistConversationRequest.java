package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class AssistConversationRequest {

    private String conversationId;

    private String customerName;

    @Valid
    @NotEmpty(message = "Turns must not be empty")
    private List<TurnInputRequest> turns;

    private Boolean useLlm;

    private LlmOptionsRequest llm;

    private String postTitle;

    private String postContent;

    private Integer postPriceVnd;

    private String existingOrderId;

    private String existingOrderCode;

    private String existingOrderStatus;

    private String existingOrderItemsSummary;

    private String existingCustomerName;

    private String existingPhone;

    private String existingShippingAddress;

    private Integer existingTotalAmountVnd;
}
