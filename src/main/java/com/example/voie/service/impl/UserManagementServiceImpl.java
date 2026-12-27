package com.example.voie.service.impl;

import com.example.voie.entity.Account;
import com.example.voie.entity.AccountHasRole;
import com.example.voie.entity.AccountRoleId;
import com.example.voie.entity.Role;
import com.example.voie.entity.UserProfile;
import com.example.voie.entity.dto.request.AssignRolesRequest;
import com.example.voie.entity.dto.request.UpdateUserProfileRequest;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.UserAccountResponse;
import com.example.voie.entity.enums.AccountStatus;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ConflictException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.repository.AccountHasRoleRepository;
import com.example.voie.repository.AccountRepository;
import com.example.voie.repository.PermissionRepository;
import com.example.voie.repository.RoleRepository;
import com.example.voie.repository.UserProfileRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.AuditLogService;
import com.example.voie.service.PermissionCacheService;
import com.example.voie.service.UserManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserManagementServiceImpl implements UserManagementService {

    private static final String ADMIN_MANAGE_PERM = "PERM_ADMIN_MANAGE";

    private final AccountRepository accountRepository;
    private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;
    private final AccountHasRoleRepository accountHasRoleRepository;
    private final PermissionRepository permissionRepository;
    private final PermissionCacheService permissionCacheService;
    private final AuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public UserAccountResponse getCurrentUserProfile() {
        Account account = requireCurrentAccount();
        return toResponse(account, loadRoleLookupMap());
    }

    @Override
    @Transactional
    public UserAccountResponse updateCurrentUserProfile(UpdateUserProfileRequest request) {
        Account account = requireCurrentAccount();
        UserProfile profile = userProfileRepository.findByAccountId(account.getId())
                .orElseGet(() -> UserProfile.builder()
                        .accountId(account.getId())
                        .email(account.getUsername() + "@voie.local")
                        .build());

        if (isNonBlank(request.getEmail())) {
            String trimmedEmail = request.getEmail().trim();
            Optional<UserProfile> existingByEmail = userProfileRepository.findByEmailIgnoreCase(trimmedEmail);
            if (existingByEmail.isPresent() && !account.getId().equals(existingByEmail.get().getAccountId())) {
                throw new ConflictException(ErrorCode.AUTH_010);
            }
            profile.setEmail(trimmedEmail);
        }
        if (request.getFirstName() != null) {
            profile.setFirstName(trimToNull(request.getFirstName()));
        }
        if (request.getLastName() != null) {
            profile.setLastName(trimToNull(request.getLastName()));
        }
        if (request.getPhoneNumber() != null) {
            profile.setPhoneNumber(trimToNull(request.getPhoneNumber()));
        }
        if (request.getAddress() != null) {
            profile.setAddress(trimToNull(request.getAddress()));
        }

        UserProfile savedProfile = userProfileRepository.save(profile);
        auditLogService.record(
                "USER",
                "UPDATE_SELF_PROFILE",
                "UserProfile",
                account.getId(),
                "Người dùng " + account.getUsername() + " tự cập nhật hồ sơ cá nhân",
                null,
                Map.of(
                        "username", account.getUsername(),
                        "email", savedProfile.getEmail() != null ? savedProfile.getEmail() : ""
                )
        );
        return toResponse(account, loadRoleLookupMap());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserAccountResponse> getUsers(Pageable pageable) {
        Page<Account> page = accountRepository.findAll(pageable);
        Map<String, Role> roleMap = loadRoleLookupMap();
        List<UserAccountResponse> content = page.getContent().stream()
                .map(acc -> toResponse(acc, roleMap))
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional
    public UserAccountResponse updateUserStatus(String userId, AccountStatus status) {
        Account account = accountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản người dùng", ErrorCode.COM_004));

        String currentUsername = SecurityUtils.getCurrentUsername();
        if (status != AccountStatus.ACTIVE && account.getUsername().equalsIgnoreCase(currentUsername)) {
            throw new BadRequestException("Bạn không thể tự khóa hoặc ngưng hoạt động chính tài khoản của mình.", ErrorCode.COM_001);
        }
        if (status != AccountStatus.ACTIVE && account.getStatus() == AccountStatus.ACTIVE && isLastActiveAdmin(account.getId())) {
            throw new BadRequestException("Không thể khóa tài khoản quản trị viên (ADMIN) hoạt động cuối cùng của hệ thống.", ErrorCode.COM_001);
        }

        AccountStatus previousStatus = account.getStatus();
        account.setStatus(status);
        accountRepository.save(account);
        permissionCacheService.evictPermissions(account.getId());

        auditLogService.record(
                "USER",
                "UPDATE_STATUS",
                "Account",
                account.getId(),
                "Đổi trạng thái tài khoản " + account.getUsername() + " từ " + previousStatus + " sang " + status,
                Map.of("username", account.getUsername(), "status", previousStatus.name()),
                Map.of("username", account.getUsername(), "status", status.name())
        );

        return toResponse(account, loadRoleLookupMap());
    }

    @Override
    @Transactional
    public UserAccountResponse assignRoles(String userId, AssignRolesRequest request) {
        Account account = accountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản người dùng", ErrorCode.COM_004));

        Set<String> normalizedCodes = new LinkedHashSet<>();
        for (String code : request.getRoleCodes()) {
            if (isNonBlank(code)) {
                normalizedCodes.add(code.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (normalizedCodes.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn ít nhất 1 vai trò hợp lệ.", ErrorCode.ROLE_001);
        }

        List<Role> targetRoles = normalizedCodes.stream()
                .map(code -> roleRepository.findByCodeIgnoreCase(code)
                        .orElseThrow(() -> new NotFoundException("Không tìm thấy vai trò: " + code, ErrorCode.ROLE_001)))
                .toList();

        Map<String, Role> roleMap = loadRoleLookupMap();
        List<String> previousRoleCodes = getAccountRoleCodes(account.getId(), roleMap);

        boolean willKeepAdminPerm = targetRoles.stream()
                .anyMatch(r -> "ROLE_ADMIN".equalsIgnoreCase(r.getCode()));
        if (!willKeepAdminPerm && isLastActiveAdmin(account.getId())) {
            throw new BadRequestException(
                    "Không thể gỡ quyền quản trị (PERM_ADMIN_MANAGE) khỏi tài khoản Admin hoạt động cuối cùng.",
                    ErrorCode.COM_001
            );
        }

        accountHasRoleRepository.deleteById_AccountId(account.getId());
        accountHasRoleRepository.flush();
        for (Role role : targetRoles) {
            accountHasRoleRepository.save(AccountHasRole.builder()
                    .id(AccountRoleId.builder()
                            .accountId(account.getId())
                            .roleId(role.getId())
                            .build())
                    .build());
        }
        permissionCacheService.evictPermissions(account.getId());

        List<String> nextRoleCodes = targetRoles.stream().map(Role::getCode).toList();
        auditLogService.record(
                "USER",
                "ASSIGN_ROLES",
                "Account",
                account.getId(),
                "Cập nhật vai trò cho tài khoản " + account.getUsername() + ": " + String.join(", ", nextRoleCodes),
                Map.of("username", account.getUsername(), "roles", previousRoleCodes),
                Map.of("username", account.getUsername(), "roles", nextRoleCodes)
        );

        return toResponse(account, roleMap);
    }

    private Account requireCurrentAccount() {
        String username = SecurityUtils.getCurrentUsername();
        if (!isNonBlank(username)) {
            throw new NotFoundException("Không xác định được tài khoản đang đăng nhập", ErrorCode.AUTH_005);
        }
        return accountRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản: " + username, ErrorCode.COM_004));
    }

    private boolean isLastActiveAdmin(String targetAccountId) {
        Set<String> targetPerms = permissionRepository.getPermissionCodesByUserId(targetAccountId);
        if (!targetPerms.contains(ADMIN_MANAGE_PERM)) {
            return false;
        }
        long activeAdmins = accountRepository.findAll().stream()
                .filter(acc -> acc.getStatus() == AccountStatus.ACTIVE)
                .filter(acc -> permissionRepository.getPermissionCodesByUserId(acc.getId()).contains(ADMIN_MANAGE_PERM))
                .count();
        return activeAdmins <= 1;
    }

    private Map<String, Role> loadRoleLookupMap() {
        Map<String, Role> map = new HashMap<>();
        for (Role role : roleRepository.findAll()) {
            map.put(role.getId(), role);
        }
        return map;
    }

    private List<String> getAccountRoleCodes(String accountId, Map<String, Role> roleMap) {
        return accountHasRoleRepository.findById_AccountId(accountId).stream()
                .map(link -> roleMap.get(link.getId().getRoleId()))
                .filter(r -> r != null && r.getCode() != null)
                .map(Role::getCode)
                .sorted()
                .toList();
    }

    private UserAccountResponse toResponse(Account account, Map<String, Role> roleMap) {
        UserProfile profile = userProfileRepository.findByAccountId(account.getId()).orElse(null);
        return UserAccountResponse.builder()
                .id(account.getId())
                .username(account.getUsername())
                .status(account.getStatus())
                .firstName(profile != null ? profile.getFirstName() : null)
                .lastName(profile != null ? profile.getLastName() : null)
                .email(profile != null ? profile.getEmail() : null)
                .phoneNumber(profile != null ? profile.getPhoneNumber() : null)
                .address(profile != null ? profile.getAddress() : null)
                .roles(getAccountRoleCodes(account.getId(), roleMap))
                .build();
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
