package com.example.voie.entity;

import com.example.voie.entity.enums.PostPlatform;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Entity
@Table(name = "channel_configs")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class ChannelConfig extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 30)
    private PostPlatform platform;

    @Column(name = "page_id", nullable = false, unique = true, length = 100)
    private String pageId;

    @Column(name = "page_name", nullable = false, length = 150)
    private String pageName;

    @Column(name = "access_token", length = 500)
    private String accessToken;

    @Column(name = "verify_token", length = 150)
    private String verifyToken;

    @Column(name = "webhook_enabled", nullable = false)
    @Builder.Default
    private Boolean webhookEnabled = false;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "DISCONNECTED";

    @Column(name = "last_sync_at")
    private LocalDateTime lastSyncAt;
}
