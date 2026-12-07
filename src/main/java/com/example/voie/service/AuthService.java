package com.example.voie.service;

import com.example.voie.entity.dto.request.ChangePasswordRequest;
import com.example.voie.entity.dto.request.LoginRequest;
import com.example.voie.entity.dto.request.RefreshTokenRequest;
import com.example.voie.entity.dto.request.RegisterRequest;
import com.example.voie.entity.dto.response.AuthResponse;
import com.example.voie.entity.dto.response.MyPermissionsResponse;
import com.example.voie.entity.dto.response.RefreshTokenResponse;
import com.example.voie.entity.enums.ActionType;

public interface AuthService {

    AuthResponse authenticate(LoginRequest request, String clientIp);

    RefreshTokenResponse refreshToken(RefreshTokenRequest request);

    AuthResponse register(RegisterRequest request);

    void changePassword(ChangePasswordRequest request);

    boolean checkPermission(String resource, ActionType action);

    MyPermissionsResponse getMyPermissions();

    void logout(String rawAccessToken);
}
