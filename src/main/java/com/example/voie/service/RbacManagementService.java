package com.example.voie.service;

import com.example.voie.entity.dto.request.UpsertRoleRequest;
import com.example.voie.entity.dto.response.PermissionItemResponse;
import com.example.voie.entity.dto.response.RoleItemResponse;

import java.util.List;

public interface RbacManagementService {
    List<RoleItemResponse> getRoles();
    List<PermissionItemResponse> getPermissions();
    RoleItemResponse upsertRole(UpsertRoleRequest request);
}
