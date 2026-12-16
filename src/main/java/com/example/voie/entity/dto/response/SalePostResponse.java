package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class SalePostResponse {
    private String id;
    private String postCode;
    private String externalPostId;
    private PostPlatform platform;
    private String productSku;
    private String productName;
    private String categoryCode;
    private String imageUrl;
    private List<String> imageUrls;
    private String title;
    private String content;
    private Integer priceVnd;
    private Boolean autoReplyEnabled;
    private Boolean autoCreateOrderEnabled;
    private PostStatus status;
    private long commentCount;
    private long pendingCommentCount;
    private long orderCommentCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
