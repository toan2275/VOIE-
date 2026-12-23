package com.example.voie.service.impl;

import com.example.voie.entity.Permission;
import com.example.voie.entity.Role;
import com.example.voie.entity.RoleHasPermission;
import com.example.voie.entity.RolePermissionId;
import com.example.voie.entity.dto.request.UpsertRoleRequest;
import com.example.voie.entity.dto.response.PermissionItemResponse;
import com.example.voie.entity.dto.response.RoleItemResponse;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.repository.PermissionRepository;
import com.example.voie.repository.RoleHasPermissionRepository;
import com.example.voie.repository.RoleRepository;
import com.example.voie.service.AuditLogService;
import com.example.voie.service.PermissionCacheService;
import com.example.voie.service.RbacManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RbacManagementServiceImpl implements RbacManagementService {

    private static final String ADMIN_ROLE_CODE = "ROLE_ADMIN";
    private static final String ADMIN_MANAGE_PERM = "PERM_ADMIN_MANAGE";

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RoleHasPermissionRepository roleHasPermissionRepository;
    private final PermissionCacheService permissionCacheService;
    private final AuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public List<RoleItemResponse> getRoles() {
        Map<String, String> permCodeById = loadPermissionCodeById();
        return roleRepository.findAllByOrderByCodeAsc().stream()
                .map(role -> toRoleResponse(role, permCodeById))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PermissionItemResponse> getPermissions() {
        return permissionRepository.findAllByOrderByResourceAscCodeAsc().stream()
                .map(p -> PermissionItemResponse.builder()
                        .id(p.getId())
                        .code(p.getCode())
                        .name(p.getName())
                        .resource(p.getResource())
                        .action(p.getAction() != null ? p.getAction().name() : null)
                        .description(p.getDescription())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public RoleItemResponse upsertRole(UpsertRoleRequest request) {
        String normalizedCode = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (!normalizedCode.startsWith("ROLE_")) {
            normalizedCode = "ROLE_" + normalizedCode;
        }
        String finalCode = normalizedCode;

        Set<String> requestedPermCodes = new LinkedHashSet<>();
        if (request.getPermissionCodes() != null) {
            for (String code : request.getPermissionCodes()) {
                if (code != null && !code.isBlank()) {
                    requestedPermCodes.add(code.trim().toUpperCase(Locale.ROOT));
                }
            }
        }

        if (ADMIN_ROLE_CODE.equals(finalCode) && !requestedPermCodes.contains(ADMIN_MANAGE_PERM)) {
            throw new BadRequestException(
                    "Không thể gỡ quyền PERM_ADMIN_MANAGE khỏi vai trò quản trị mặc định ROLE_ADMIN.",
                    ErrorCode.COM_001
            );
        }

        List<Permission> matchedPerms = requestedPermCodes.isEmpty()
                ? List.of()
                : permissionRepository.findByCodeIn(requestedPermCodes);
        if (matchedPerms.size() != requestedPermCodes.size()) {
            throw new BadRequestException("Danh sách quyền chứa mã quyền không tồn tại trong hệ thống.", ErrorCode.PERM_009);
        }

        Map<String, String> permCodeById = loadPermissionCodeById();
        Role existing = roleRepository.findByCodeIgnoreCase(finalCode).orElse(null);
        List<String> previousPerms = existing != null ? getRolePermissionCodes(existing.getId(), permCodeById) : List.of();

        Role role = existing != null
                ? existing
                : Role.builder().code(finalCode).isDefault(false).build();
        role.setName(request.getName().trim());
        role.setDescription(request.getDescription() != null && !request.getDescription().isBlank()
                ? request.getDescription().trim()
                : null);

        Role savedRole = roleRepository.save(role);

        roleHasPermissionRepository.deleteById_RoleId(savedRole.getId());
        roleHasPermissionRepository.flush();
        for (Permission perm : matchedPerms) {
            roleHasPermissionRepository.save(RoleHasPermission.builder()
                    .id(RolePermissionId.builder()
                            .roleId(savedRole.getId())
                            .permissionId(perm.getId())
                            .build())
                    .build());
        }

        permissionCacheService.evictAllUsers();

        List<String> nextPermCodes = matchedPerms.stream().map(Permission::getCode).sorted().toList();
        auditLogService.record(
                "RBAC",
                existing == null ? "CREATE_ROLE" : "UPDATE_ROLE",
                "Role",
                savedRole.getId(),
                (existing == null ? "Tạo vai trò mới " : "Cập nhật quyền vai trò ") + savedRole.getCode(),
                existing == null ? null : Map.of("code", savedRole.getCode(), "permissions", previousPerms),
                Map.of("code", savedRole.getCode(), "name", savedRole.getName(), "permissions", nextPermCodes)
        );

        return RoleItemResponse.builder()
                .id(savedRole.getId())
                .code(savedRole.getCode())
                .name(savedRole.getName())
                .description(savedRole.getDescription())
                .isDefault(savedRole.getIsDefault())
                .permissions(nextPermCodes)
                .build();
    }

    private Map<String, String> loadPermissionCodeById() {
        Map<String, String> map = new HashMap<>();
        for (Permission perm : permissionRepository.findAll()) {
            map.put(perm.getId(), perm.getCode());
        }
        return map;
    }

    private List<String> getRolePermissionCodes(String roleId, Map<String, String> permCodeById) {
        return roleHasPermissionRepository.findById_RoleId(roleId).stream()
                .map(link -> permCodeById.get(link.getId().getPermissionId()))
                .filter(code -> code != null && !code.isBlank())
                .sorted()
                .toList();
    }

    private RoleItemResponse toRoleResponse(Role role, Map<String, String> permCodeById) {
        return RoleItemResponse.builder()
                .id(role.getId())
                .code(role.getCode())
                .name(role.getName())
                .description(role.getDescription())
                .isDefault(role.getIsDefault())
                .permissions(getRolePermissionCodes(role.getId(), permCodeById))
                .build();
    }
}
