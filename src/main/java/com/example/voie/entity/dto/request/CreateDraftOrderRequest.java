package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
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
public class CreateDraftOrderRequest {

    @NotBlank(message = "Raw message must not be blank")
    @Size(max = 4000)
    private String rawMessage;

    @Size(max = 100)
    private String customerName;

    @Size(max = 30)
    private String phone;

    @Size(max = 500)
    private String shippingAddress;

    @Size(max = 120)
    private String deliveryTime;

    @Size(max = 100)
    private String priceNote;

    @Size(max = 1000)
    private String orderNote;

    @Size(max = 50)
    private String extractionEngine;

    @Size(max = 36)
    private String sourceConversationId;

    @Size(max = 30)
    private String orderType;

    @Size(max = 36)
    private String exchangeFromOrderId;

    @Valid
    @NotEmpty(message = "Items must not be empty")
    private List<DraftOrderItemRequest> items;

    @Valid
    private List<EvidenceSpanRequest> evidenceSpans;
}
