package com.example.voie.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "hitl_feedbacks")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class HitlFeedback extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "draft_order_id")
    private DraftOrder draftOrder;

    @Column(name = "raw_text", nullable = false, length = 4000)
    private String rawText;

    @Column(name = "engine_used", length = 50)
    private String engineUsed;

    @Column(name = "predicted_json", length = 4000)
    private String predictedJson;

    @Column(name = "corrected_json", length = 4000)
    private String correctedJson;

    @Column(name = "corrected_fields", length = 500)
    private String correctedFields;

    @Column(name = "reviewed_by", length = 50)
    private String reviewedBy;

    @Column(name = "exported_to_dataset", nullable = false)
    @Builder.Default
    private Boolean exportedToDataset = false;
}
