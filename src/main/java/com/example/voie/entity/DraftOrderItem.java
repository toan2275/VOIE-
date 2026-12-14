package com.example.voie.entity;

import com.example.voie.entity.enums.FieldStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "draft_order_items")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class DraftOrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "draft_order_id", nullable = false)
    private DraftOrder draftOrder;

    @Column(name = "sku", length = 20)
    private String sku;

    @Column(name = "variant_id", length = 36, columnDefinition = "char(36)")
    private String variantId;

    @Column(name = "category_code", length = 20)
    private String categoryCode;

    @Column(name = "raw_product_text", nullable = false, length = 255)
    private String rawProductText;

    @Column(name = "quantity")
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "quantity_status", nullable = false, length = 30)
    private FieldStatus quantityStatus;

    @Column(name = "color", length = 50)
    private String color;

    @Column(name = "size", length = 20)
    private String size;

    @Column(name = "unit_price_vnd")
    private Integer unitPriceVnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "sku_status", nullable = false, length = 30)
    private FieldStatus skuStatus;
}
