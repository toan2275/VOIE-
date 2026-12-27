package com.example.voie.entity.dto.response;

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
public class HitlFeedbackResponse {
    private String id;
    private String draftOrderId;
    private String draftOrderCode;
    private String rawText;
    private String engineUsed;
    private String predictedJson;
    private String correctedJson;
    private String correctedFields;
    private String reviewedBy;
    private Boolean exportedToDataset;
    private LocalDateTime createdAt;
}
