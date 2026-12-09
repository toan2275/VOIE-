package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.AssignRolesRequest;
import com.example.voie.entity.dto.request.UpdateUserProfileRequest;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.UserAccountResponse;
import com.example.voie.entity.enums.AccountStatus;
import com.example.voie.repository.AccountRepository;
import com.example.voie.repository.RoleRepository;
import com.example.voie.repository.UserProfileRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.UserManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserManagementServiceImpl implements UserManagementService {

    private final AccountRepository accountRepository;
    private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;

    @Override
    public UserAccountResponse getCurrentUserProfile() {
        // TODO: Truy vấn đầy đủ Account + UserProfile từ DB theo SecurityUtils
        return UserAccountResponse.builder()
                .username(SecurityUtils.getCurrentUsername())
                .status(AccountStatus.ACTIVE)
                .roles(List.of())
                .build();
    }

    @Override
    public UserAccountResponse updateCurrentUserProfile(UpdateUserProfileRequest request) {
        // TODO: Cập nhật thông tin UserProfile vào DB
        return UserAccountResponse.builder()
                .username(SecurityUtils.getCurrentUsername())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phoneNumber(request.getPhoneNumber())
                .address(request.getAddress())
                .status(AccountStatus.ACTIVE)
                .build();
    }

    @Override
    public PageResponse<UserAccountResponse> getUsers(Pageable pageable) {
        // TODO: Triển khai danh sách tài khoản phân trang kèm roles
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public UserAccountResponse updateUserStatus(String userId, AccountStatus status) {
        // TODO: Triển khai khóa/mở khóa tài khoản và xóa cache quyền
        return UserAccountResponse.builder().id(userId).status(status).build();
    }

    @Override
    public UserAccountResponse assignRoles(String userId, AssignRolesRequest request) {
        // TODO: Triển khai gán danh sách Role cho tài khoản và refresh permission cache
        return UserAccountResponse.builder().id(userId).roles(request.getRoleCodes()).build();
    }
}
