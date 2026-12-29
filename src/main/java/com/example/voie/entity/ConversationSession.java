package com.example.voie.entity;

import com.example.voie.entity.enums.ConversationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

import java.time.LocalDateTime;

@Entity
@Table(name = "conversations")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ConversationSession extends BaseEntity {

    @Column(name = "channel", nullable = false, length = 30)
    @Builder.Default
    private String channel = "PANCAKE";

    @Column(name = "external_thread_id", unique = true, length = 120)
    private String externalThreadId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(name = "customer_name", nullable = false, length = 120)
    private String customerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ConversationStatus status = ConversationStatus.OPEN;

    @Column(name = "assigned_to", length = 50)
    private String assignedTo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_draft_order_id")
    private DraftOrder linkedDraftOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_draft_order_id")
    private DraftOrder previousDraftOrder;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @Column(name = "unread_count", nullable = false)
    @Builder.Default
    private Integer unreadCount = 0;

    @Column(name = "last_message_preview", length = 500)
    private String lastMessagePreview;

    @Column(name = "ai_summary", length = 2000)
    private String aiSummary;

    @Column(name = "ai_last_intent", length = 50)
    private String aiLastIntent;

    @Column(name = "ai_suggested_reply", length = 2000)
    private String aiSuggestedReply;

    @Column(name = "last_extracted_json", length = 4000)
    private String lastExtractedJson;

    @Column(name = "current_order_round", nullable = false)
    @Builder.Default
    private Integer currentOrderRound = 1;
}
