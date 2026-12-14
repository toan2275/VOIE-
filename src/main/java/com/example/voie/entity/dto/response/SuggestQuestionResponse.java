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
public class SuggestQuestionResponse {
    private String field;
    private String status;
    private String mode;
    private String question;
    private Integer estimatedTotalVnd;
    private Boolean outOfStock;
    private List<String> stockWarnings;
    private String providerUsed;
    private String fallbackReason;
}
