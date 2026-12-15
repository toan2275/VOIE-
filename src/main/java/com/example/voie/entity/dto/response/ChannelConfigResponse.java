package com.example.voie.entity.dto.response;

import com.example.voie.entity.enums.PostPlatform;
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
public class ChannelConfigResponse {
    private String id;
    private PostPlatform platform;
    private String pageId;
    private String pageName;
    /**
     * Masked access token (e.g. EAAG...****7890) — plaintext token is never exposed in API responses (BR-10.4).
     */
    private String accessToken;
    private boolean hasAccessToken;
    private String verifyToken;
    private Boolean webhookEnabled;
    private String status;
    private LocalDateTime lastSyncAt;
}
