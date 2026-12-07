package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.EntityLabel;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class OrderEvidenceSpanResponse {
    private String id;
    private EntityLabel label;
    private Integer startOffset;
    private Integer endOffset;
    private String spanText;
    private Double confidence;
}
