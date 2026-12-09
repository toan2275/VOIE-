package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class CreateHitlFeedbackRequest {
    private String draftOrderId;
    @NotBlank
    private String rawText;
    private String engineUsed;
    private String predictedJson;
    private String correctedJson;
    private String correctedFields;
}
