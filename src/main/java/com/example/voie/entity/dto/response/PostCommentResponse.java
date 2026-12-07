package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.OrderStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class PostCommentResponse {
    private String id;
    private String salePostId;
    private String postCode;
    private String parentCommentId;
    private String draftOrderId;
    private String draftOrderCode;
    private OrderStatus draftOrderStatus;
    private String externalCommentId;
    private PostPlatform platform;
    private String authorName;
    private String authorExternalId;
    private String commentText;
    private CommentIntent intent;
    private CommentReplyStatus replyStatus;
    private String aiReplyText;
    private String aiProviderUsed;
    private String aiConfidenceNote;
    private Map<String, Object> extractedFields;
    private String fbReplyCommentId;
    private LocalDateTime repliedAt;
    private LocalDateTime createdAt;
}
