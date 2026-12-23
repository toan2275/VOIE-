package com.example.voie.controller;

import com.example.voie.entity.dto.request.AssignRolesRequest;
import com.example.voie.entity.dto.request.UpdateUserProfileRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.UserAccountResponse;
import com.example.voie.entity.enums.AccountStatus;
import com.example.voie.service.UserManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users & Profiles", description = "User profile management and staff account administration")
public class UserController {

    private final UserManagementService userManagementService;

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user profile")
    public BaseResponse<UserAccountResponse> getMyProfile() {
        return BaseResponse.success(userManagementService.getCurrentUserProfile());
    }

    @PutMapping("/me")
    @Operation(summary = "Update current authenticated user profile")
    public BaseResponse<UserAccountResponse> updateMyProfile(@Valid @RequestBody UpdateUserProfileRequest request) {
        return BaseResponse.success(userManagementService.updateCurrentUserProfile(request), "Cập nhật hồ sơ cá nhân thành công");
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_USER_READ')")
    @Operation(summary = "List all user accounts with roles")
    public BaseResponse<PageResponse<UserAccountResponse>> getUsers(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return BaseResponse.success(userManagementService.getUsers(PageRequest.of(page, size)));
    }

    @PatchMapping("/{userId}/status")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Update account status and evict Redis permission cache")
    public BaseResponse<UserAccountResponse> updateUserStatus(
            @PathVariable String userId,
            @RequestParam AccountStatus status) {
        return BaseResponse.success(userManagementService.updateUserStatus(userId, status), "Cập nhật trạng thái tài khoản thành công");
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Assign roles to a user account and evict Redis permission cache")
    public BaseResponse<UserAccountResponse> assignRoles(
            @PathVariable String userId,
            @Valid @RequestBody AssignRolesRequest request) {
        return BaseResponse.success(userManagementService.assignRoles(userId, request));
    }
}
