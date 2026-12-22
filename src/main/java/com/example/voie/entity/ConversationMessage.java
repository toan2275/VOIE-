package com.example.voie.entity;

import com.example.voie.entity.enums.MessageSenderType;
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
@Table(name = "conversation_messages")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ConversationMessage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ConversationSession conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false, length = 20)
    private MessageSenderType senderType;

    @Column(name = "sender_name", length = 100)
    private String senderName;

    @Column(name = "message_text", nullable = false, length = 4000)
    private String messageText;

    @Column(name = "intent", length = 40)
    private String intent;

    @Column(name = "external_message_id", length = 120)
    private String externalMessageId;

    @Column(name = "is_ai_suggested", nullable = false)
    @Builder.Default
    private Boolean isAiSuggested = false;

    @Column(name = "sent_at", nullable = false)
    @Builder.Default
    private LocalDateTime sentAt = LocalDateTime.now();

    @Column(name = "order_round", nullable = false)
    @Builder.Default
    private Integer orderRound = 1;
}
