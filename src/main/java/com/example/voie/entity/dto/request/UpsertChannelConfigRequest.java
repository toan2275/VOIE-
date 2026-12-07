package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.PostPlatform;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpsertChannelConfigRequest {
    @NotNull
    private PostPlatform platform;
    @NotBlank
    private String pageId;
    @NotBlank
    private String pageName;
    private String accessToken;
    private String verifyToken;
    private Boolean webhookEnabled = false;
}
