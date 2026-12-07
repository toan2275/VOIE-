package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.FieldStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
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
public class LineOrderItemResponse {
    private int lineNo;
    private String turnId;

    @JsonProperty("ITEM")
    private String item;

    @JsonProperty("ATTR_COLOR")
    private String attrColor;

    @JsonProperty("ATTR_SIZE")
    private String attrSize;

    @JsonProperty("QTY")
    private Integer qty;

    @JsonProperty("ITEM_STATUS")
    private FieldStatus itemStatus;
}
