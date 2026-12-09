package com.example.voie.service;

import com.example.voie.entity.dto.request.AssignRolesRequest;
import com.example.voie.entity.dto.request.UpdateUserProfileRequest;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.UserAccountResponse;
import com.example.voie.entity.enums.AccountStatus;
import org.springframework.data.domain.Pageable;

public interface UserManagementService {
    UserAccountResponse getCurrentUserProfile();
    UserAccountResponse updateCurrentUserProfile(UpdateUserProfileRequest request);
    PageResponse<UserAccountResponse> getUsers(Pageable pageable);
    UserAccountResponse updateUserStatus(String userId, AccountStatus status);
    UserAccountResponse assignRoles(String userId, AssignRolesRequest request);
}
