package com.example.voie.controller;

import com.example.voie.entity.dto.request.UpsertRoleRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.PermissionItemResponse;
import com.example.voie.entity.dto.response.RoleItemResponse;
import com.example.voie.service.RbacManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/rbac")
@RequiredArgsConstructor
@Tag(name = "RBAC Administration (Skeleton)", description = "Roles & permissions matrix administration")
public class RbacController {

    private final RbacManagementService rbacManagementService;

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "[Skeleton] List all roles with mapped permission codes")
    public BaseResponse<List<RoleItemResponse>> getRoles() {
        return BaseResponse.success(rbacManagementService.getRoles());
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "[Skeleton] List all system permissions")
    public BaseResponse<List<PermissionItemResponse>> getPermissions() {
        return BaseResponse.success(rbacManagementService.getPermissions());
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "[Skeleton] Create or update role and permission assignments")
    public BaseResponse<RoleItemResponse> upsertRole(@Valid @RequestBody UpsertRoleRequest request) {
        return BaseResponse.success(rbacManagementService.upsertRole(request));
    }
}
