package com.example.voie.entity;

import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.PostPlatform;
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
@Table(name = "post_comments")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class PostComment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_post_id", nullable = false)
    private SalePost salePost;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_comment_id")
    private PostComment parentComment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "draft_order_id")
    private DraftOrder draftOrder;

    @Column(name = "external_comment_id", unique = true, length = 100)
    private String externalCommentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 30)
    @Builder.Default
    private PostPlatform platform = PostPlatform.INTERNAL;

    @Column(name = "author_name", nullable = false, length = 100)
    private String authorName;

    @Column(name = "author_external_id", length = 100)
    private String authorExternalId;

    @Column(name = "comment_text", nullable = false, length = 4000)
    private String commentText;

    @Enumerated(EnumType.STRING)
    @Column(name = "intent", nullable = false, length = 40)
    private CommentIntent intent;

    @Enumerated(EnumType.STRING)
    @Column(name = "reply_status", nullable = false, length = 30)
    @Builder.Default
    private CommentReplyStatus replyStatus = CommentReplyStatus.PENDING;

    @Column(name = "ai_reply_text", length = 2000)
    private String aiReplyText;

    @Column(name = "ai_provider_used", length = 40)
    private String aiProviderUsed;

    @Column(name = "ai_confidence_note", length = 500)
    private String aiConfidenceNote;

    @Column(name = "extracted_summary_json", length = 4000)
    private String extractedSummaryJson;

    @Column(name = "fb_reply_comment_id", length = 100)
    private String fbReplyCommentId;

    @Column(name = "replied_at")
    private LocalDateTime repliedAt;
}
