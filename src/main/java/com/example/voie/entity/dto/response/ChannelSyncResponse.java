package com.example.voie.entity.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class ChannelSyncResponse {
    private String channelId;
    private String pageId;
    private String pageName;
    private int syncedPosts;
    private int syncedComments;
    private int skippedComments;
    private LocalDateTime syncedAt;
    private String message;
}
