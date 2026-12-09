package com.example.voie.repository;

import com.example.voie.entity.RoleHasPermission;
import com.example.voie.entity.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoleHasPermissionRepository extends JpaRepository<RoleHasPermission, RolePermissionId> {
}
