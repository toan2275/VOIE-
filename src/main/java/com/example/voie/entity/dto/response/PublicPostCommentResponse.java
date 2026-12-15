package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Privacy-safe public view of a comment under a sale post (for the public /shop storefront).
 * Omits phone numbers, shipping addresses, draft order codes, and unapproved AI reply drafts.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class PublicPostCommentResponse {
    private String id;
    private String salePostId;
    private String parentCommentId;
    private String authorName;
    private String commentText;
    private String shopReplyText;
    private LocalDateTime repliedAt;
    private LocalDateTime createdAt;
}
