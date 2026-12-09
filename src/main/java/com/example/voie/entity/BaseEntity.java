package com.example.voie.entity;

import com.example.voie.security.SecurityUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * BaseEntity: Abstract base class for persistent entities with UUID and audit fields (aligned with WH-BE).
 */
@Getter
@Setter
@MappedSuperclass
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public abstract class BaseEntity {

    @Id
    @Column(
            name = "id",
            nullable = false,
            updatable = false,
            length = 36,
            columnDefinition = "char(36)"
    )
    private String id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by", length = 50, updatable = false)
    private String createdBy;

    @Column(name = "updated_by", length = 50)
    private String updatedBy;

    @PrePersist
    protected void onCreate() {
        this.id = this.id == null ? UUID.randomUUID().toString() : this.id;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        String currentActor = Optional.ofNullable(SecurityUtils.getCurrentUsername()).orElse("system");
        if (this.createdBy == null || this.createdBy.isBlank()) {
            this.createdBy = currentActor;
        }
        if (this.updatedBy == null || this.updatedBy.isBlank()) {
            this.updatedBy = currentActor;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        String currentActor = SecurityUtils.getCurrentUsername();
        if (currentActor != null && !currentActor.isBlank()) {
            this.updatedBy = currentActor;
        }
    }
}
