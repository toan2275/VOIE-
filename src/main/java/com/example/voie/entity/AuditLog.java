package com.example.voie.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class AuditLog extends BaseEntity {

    @Column(name = "actor_username", nullable = false, length = 50)
    private String actorUsername;

    @Column(name = "module_name", nullable = false, length = 50)
    private String moduleName;

    @Column(name = "action_name", nullable = false, length = 50)
    private String actionName;

    @Column(name = "entity_type", nullable = false, length = 60)
    private String entityType;

    @Column(name = "entity_id", length = 64)
    private String entityId;

    @Column(name = "summary", nullable = false, length = 500)
    private String summary;

    @Column(name = "before_json", length = 4000)
    private String beforeJson;

    @Column(name = "after_json", length = 4000)
    private String afterJson;
}
