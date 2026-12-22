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
public class AuditLogResponse {
    private String id;
    private String actorUsername;
    private String moduleName;
    private String actionName;
    private String entityType;
    private String entityId;
    private String summary;
    private String beforeJson;
    private String afterJson;
    private LocalDateTime createdAt;
}
