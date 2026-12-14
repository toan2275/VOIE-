package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
public class SuggestQuestionRequest {

    @NotBlank(message = "Field is required")
    private String field;

    @NotBlank(message = "Status is required")
    private String status;

    private String rawValue;

    private String customerName;

    private String productSku;

    @Valid
    private List<SuggestOrderItemRequest> items;

    private String phone;

    private String shippingAddress;

    private String deliveryTime;

    private String priceNote;

    private Integer totalAmountVnd;

    private String draftOrderCode;

    private String draftOrderId;

    private Boolean useLlm;

    private LlmOptionsRequest llm;
}
