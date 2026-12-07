package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.UpsertRoleRequest;
import com.example.voie.entity.dto.response.PermissionItemResponse;
import com.example.voie.entity.dto.response.RoleItemResponse;
import com.example.voie.repository.PermissionRepository;
import com.example.voie.repository.RoleHasPermissionRepository;
import com.example.voie.repository.RoleRepository;
import com.example.voie.service.RbacManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RbacManagementServiceImpl implements RbacManagementService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RoleHasPermissionRepository roleHasPermissionRepository;

    @Override
    public List<RoleItemResponse> getRoles() {
        // TODO: Triển khai lấy tất cả Role kèm danh sách permission code
        return List.of();
    }

    @Override
    public List<PermissionItemResponse> getPermissions() {
        // TODO: Triển khai lấy toàn bộ danh mục Permission chuẩn hóa
        return List.of();
    }

    @Override
    public RoleItemResponse upsertRole(UpsertRoleRequest request) {
        // TODO: Triển khai tạo/cập nhật Role và RoleHasPermission
        return RoleItemResponse.builder()
                .code(request.getCode())
                .name(request.getName())
                .description(request.getDescription())
                .permissions(request.getPermissionCodes() != null ? request.getPermissionCodes() : List.of())
                .build();
    }
}
