package com.example.voie.controller;

import com.example.voie.entity.dto.request.ChangePasswordRequest;
import com.example.voie.entity.dto.request.CheckPermissionRequest;
import com.example.voie.entity.dto.request.LoginRequest;
import com.example.voie.entity.dto.request.RefreshTokenRequest;
import com.example.voie.entity.dto.request.RegisterRequest;
import com.example.voie.entity.dto.response.AuthResponse;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.CheckPermissionResponse;
import com.example.voie.entity.dto.response.MyPermissionsResponse;
import com.example.voie.entity.dto.response.RefreshTokenResponse;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.AuthService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "JWT authentication, token refresh, registration & RBAC permissions")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Authenticate and issue JWT access & refresh tokens")
    @RateLimit(
            key = "login",
            limit = 5,
            duration = 300,
            type = RateLimitType.IP,
            message = "Bạn đăng nhập quá nhiều lần, vui lòng thử lại sau.",
            failClosed = true
    )
    public ResponseEntity<BaseResponse<AuthResponse>> login(
            @RequestBody @Valid LoginRequest request,
            HttpServletRequest httpRequest) {
        String clientIp = extractClientIp(httpRequest);
        AuthResponse response = authService.authenticate(request, clientIp);
        return ResponseEntity.ok(BaseResponse.success(response, "Đăng nhập thành công"));
    }

    @PostMapping("/refresh-token")
    @Operation(summary = "Exchange a valid refresh token for a new access token")
    @RateLimit(
            key = "refresh-token",
            limit = 10,
            duration = 60,
            type = RateLimitType.USER,
            message = "Bạn làm mới phiên đăng nhập quá nhiều lần, vui lòng thử lại sau.",
            failClosed = true
    )
    public ResponseEntity<BaseResponse<RefreshTokenResponse>> refreshToken(
            @RequestBody @Valid RefreshTokenRequest request) {
        RefreshTokenResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(BaseResponse.success(response));
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new operator account with default USER role")
    @RateLimit(
            key = "register",
            limit = 10,
            duration = 3600,
            type = RateLimitType.IP,
            message = "Bạn đăng ký quá nhiều lần, vui lòng thử lại sau."
    )
    public ResponseEntity<BaseResponse<AuthResponse>> register(@RequestBody @Valid RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success(response, "Đăng ký tài khoản thành công"));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password for current authenticated user")
    public ResponseEntity<BaseResponse<String>> changePassword(@RequestBody @Valid ChangePasswordRequest request) {
        authService.changePassword(request);
        return ResponseEntity.ok(BaseResponse.success("Đổi mật khẩu thành công"));
    }

    @PostMapping("/check-permission")
    @Operation(summary = "Check if current user has permission for resource and action")
    public ResponseEntity<BaseResponse<CheckPermissionResponse>> checkPermission(
            @Valid @RequestBody CheckPermissionRequest request) {
        boolean allowed = authService.checkPermission(request.getResource(), request.getAction());
        return ResponseEntity.ok(BaseResponse.success(new CheckPermissionResponse(allowed)));
    }

    @GetMapping("/my-permissions")
    @Operation(summary = "List all effective permission codes for current authenticated user")
    public ResponseEntity<BaseResponse<MyPermissionsResponse>> getMyPermissions() {
        return ResponseEntity.ok(BaseResponse.success(authService.getMyPermissions()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout current user, revoke access token and evict RBAC permission cache")
    public ResponseEntity<BaseResponse<String>> logout(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        String rawToken = (authHeader != null && authHeader.startsWith("Bearer "))
                ? authHeader.substring(7).trim()
                : null;
        authService.logout(rawToken);
        return ResponseEntity.ok(BaseResponse.success("Đăng xuất thành công"));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank() && !"unknown".equalsIgnoreCase(forwardedFor)) {
            return forwardedFor.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank() && !"unknown".equalsIgnoreCase(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
