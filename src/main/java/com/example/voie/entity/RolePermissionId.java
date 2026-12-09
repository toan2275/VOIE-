package com.example.voie.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode
public class RolePermissionId implements Serializable {

    @Column(name = "role_id", nullable = false, length = 36, columnDefinition = "char(36)")
    private String roleId;

    @Column(name = "permission_id", nullable = false, length = 36, columnDefinition = "char(36)")
    private String permissionId;
}
