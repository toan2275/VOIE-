package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.FieldStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class LineOrderItemResponse {
    private int lineNo;
    private String turnId;
    private String sku;
    private String categoryCode;
    private String rawProductText;

    @JsonProperty("ITEM")
    private String item;

    @JsonProperty("ATTR_COLOR")
    private String attrColor;

    private String colorCode;
    private FieldStatus colorStatus;

    @JsonProperty("ATTR_SIZE")
    private String attrSize;

    private String sizeCode;
    private FieldStatus sizeStatus;

    @JsonProperty("QTY")
    private Integer qty;

    private FieldStatus qtyStatus;

    @JsonProperty("ITEM_STATUS")
    private FieldStatus itemStatus;

    private String variantId;
    private String variantSku;
    private Integer unitPriceVnd;
    private Integer currentStock;
    private Boolean outOfStock;
    private Integer lineTotalVnd;
    private String stockWarning;
}
