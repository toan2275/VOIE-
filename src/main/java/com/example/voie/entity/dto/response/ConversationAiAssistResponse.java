package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ConversationAiAssistResponse {
    private String understoodIntent;
    private String understoodIntentLabel;
    private String conversationSummary;
    private List<ProductAdviceItemResponse> productAdvice;
    private String replyMode;
    private String suggestedReply;
    private List<String> missingOrAmbiguousFields;
    private ReferencedOrderContext referencedOrder;
    private Boolean canAutoCreateOrder;
    private String roleBoundaryNote;
    private String providerUsed;
    private String fallbackReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public static class ReferencedOrderContext {
        private String orderId;
        private String orderCode;
        private String status;
        private String itemsSummary;
        private String customerName;
        private String phone;
        private String shippingAddress;
        private Integer totalAmountVnd;
        private String suggestedAction;
        private String actionLabel;
    }
}
