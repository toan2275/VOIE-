package com.example.voie.service.impl;

import com.example.voie.entity.Account;
import com.example.voie.entity.Role;
import com.example.voie.entity.UserProfile;
import com.example.voie.entity.dto.request.ChangePasswordRequest;
import com.example.voie.entity.dto.request.LoginRequest;
import com.example.voie.entity.dto.request.RefreshTokenRequest;
import com.example.voie.entity.dto.request.RegisterRequest;
import com.example.voie.entity.dto.response.AuthResponse;
import com.example.voie.entity.dto.response.MyPermissionsResponse;
import com.example.voie.entity.dto.response.RefreshTokenResponse;
import com.example.voie.entity.enums.ActionType;
import com.example.voie.exception.AuthenticationFailedException;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ConflictException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.exception.UnauthorizedException;
import com.example.voie.mapper.AccountHasRoleMapper;
import com.example.voie.mapper.AuthMapper;
import com.example.voie.mapper.UserProfileMapper;
import com.example.voie.repository.AccountHasRoleRepository;
import com.example.voie.repository.AccountRepository;
import com.example.voie.repository.RoleRepository;
import com.example.voie.repository.UserProfileRepository;
import com.example.voie.security.JwtProvider;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.AuthService;
import com.example.voie.service.PermissionCacheService;
import com.example.voie.service.RedisService;
import com.example.voie.utils.PermissionCodeUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AccountRepository accountRepository;
    private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;
    private final AccountHasRoleRepository accountHasRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final AuthMapper authMapper;
    private final UserProfileMapper userProfileMapper;
    private final PermissionCacheService permissionCacheService;
    private final RedisService redisService;

    @Override
    @Transactional(readOnly = true)
    public AuthResponse authenticate(LoginRequest request, String clientIp) {
        String username = request.getUsername().trim();
        log.debug("Authentication attempt for username: {} from IP: {}", username, clientIp);

        Account account = accountRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationFailedException(ErrorCode.AUTH_001));

        if (!passwordEncoder.matches(request.getPassword(), account.getPassword())) {
            log.warn("Authentication failed - invalid password for username: {}", username);
            throw new AuthenticationFailedException(ErrorCode.AUTH_001);
        }

        validateAccountStatus(account);

        List<String> roles = roleRepository.findRoleNamesByUsername(account.getUsername());
        String accessToken = jwtProvider.buildAccessToken(account, roles);
        String refreshToken = jwtProvider.buildRefreshToken(account);
        preloadPermissionCache(account.getId());

        log.info("User authenticated successfully: {} from IP: {}", account.getUsername(), clientIp);

        return authMapper.toResponse(
                accessToken,
                refreshToken,
                jwtProvider.getExpirationAccessToken(accessToken),
                jwtProvider.getExpirationRefreshToken(refreshToken),
                clientIp,
                account.getUsername(),
                roles
        );
    }

    @Override
    @Transactional(readOnly = true)
    public RefreshTokenResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();
        if (!jwtProvider.validateToken(refreshToken) || !jwtProvider.isRefreshToken(refreshToken)) {
            throw new UnauthorizedException(ErrorCode.AUTH_006);
        }

        String username = jwtProvider.getUsernameFromToken(refreshToken);
        Account account = accountRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.AUTH_006));
        validateAccountStatus(account);

        List<String> roles = roleRepository.findRoleNamesByUsername(username);
        String newAccessToken = jwtProvider.buildAccessToken(account, roles);

        log.info("Access token refreshed successfully for user: {}", username);
        return authMapper.toRefreshResponse(
                newAccessToken,
                jwtProvider.getExpirationAccessToken(newAccessToken)
        );
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedUsername = request.getUsername().trim();
        log.info("Registering new user: {}", normalizedUsername);

        if (request.getConfirmPassword() != null && !request.getConfirmPassword().isBlank()
                && !Objects.equals(request.getPassword(), request.getConfirmPassword())) {
            throw new BadRequestException("Xác nhận mật khẩu không khớp", ErrorCode.COM_001);
        }

        if (accountRepository.existsByUsername(normalizedUsername)) {
            throw new ConflictException(ErrorCode.AUTH_002);
        }

        String resolvedEmail = (request.getEmail() != null && !request.getEmail().isBlank())
                ? request.getEmail().trim().toLowerCase()
                : normalizedUsername + "@voie.local";
        if (userProfileRepository.existsByEmail(resolvedEmail)) {
            throw new ConflictException(ErrorCode.AUTH_010);
        }

        Role defaultRole = roleRepository.findByIsDefaultTrue()
                .orElseThrow(() -> new NotFoundException(ErrorCode.ROLE_001));

        Account savedAccount = accountRepository.save(
                authMapper.toAccount(request, passwordEncoder.encode(request.getPassword()))
        );
        accountHasRoleRepository.save(AccountHasRoleMapper.toAccountHasRole(savedAccount, defaultRole));

        UserProfile profile = userProfileMapper.toUserProfile(request, savedAccount);
        userProfileRepository.save(profile);

        List<String> roles = List.of(defaultRole.getName());
        String accessToken = jwtProvider.buildAccessToken(savedAccount, roles);
        String refreshToken = jwtProvider.buildRefreshToken(savedAccount);
        preloadPermissionCache(savedAccount.getId());

        return authMapper.toResponse(
                accessToken,
                refreshToken,
                jwtProvider.getExpirationAccessToken(accessToken),
                jwtProvider.getExpirationRefreshToken(refreshToken),
                null,
                savedAccount.getUsername(),
                roles
        );
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        String username = SecurityUtils.getCurrentUsername();
        if (username == null) {
            throw new UnauthorizedException(ErrorCode.AUTH_005);
        }

        Account account = accountRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException(ErrorCode.AUTH_005));

        if (!passwordEncoder.matches(request.getOldPassword(), account.getPassword())) {
            throw new BadRequestException(ErrorCode.RESET_005);
        }
        if (request.getNewPassword() == null || request.getNewPassword().length() < 6) {
            throw new BadRequestException(ErrorCode.RESET_003);
        }
        if (passwordEncoder.matches(request.getNewPassword(), account.getPassword())) {
            throw new BadRequestException(ErrorCode.RESET_004);
        }

        account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        accountRepository.save(account);
        log.info("Password changed successfully for user: {}", username);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean checkPermission(String resource, ActionType action) {
        String accountId = SecurityUtils.getCurrentAccountId();
        if (accountId == null) {
            throw new UnauthorizedException(ErrorCode.AUTH_005);
        }
        String permissionCode = PermissionCodeUtils.generateCode(resource, action);
        Set<String> permissions = permissionCacheService.getPermissions(accountId);
        return permissions != null && permissions.contains(permissionCode);
    }

    @Override
    @Transactional(readOnly = true)
    public MyPermissionsResponse getMyPermissions() {
        String accountId = SecurityUtils.getCurrentAccountId();
        if (accountId == null) {
            throw new UnauthorizedException(ErrorCode.AUTH_005);
        }
        Set<String> permissions = permissionCacheService.getPermissions(accountId);
        List<String> permissionCodes = permissions == null
                ? List.of()
                : permissions.stream().sorted(Comparator.naturalOrder()).toList();
        return MyPermissionsResponse.builder()
                .permissions(permissionCodes)
                .build();
    }

    @Override
    public void logout(String rawAccessToken) {
        String accountId = SecurityUtils.getCurrentAccountId();
        String username = SecurityUtils.getCurrentUsername();
        if (accountId != null && !accountId.isBlank()) {
            permissionCacheService.evictPermissions(accountId);
        }
        if (rawAccessToken != null && !rawAccessToken.isBlank() && jwtProvider.validateToken(rawAccessToken)) {
            long ttlSeconds = jwtProvider.getRemainingTtlSeconds(rawAccessToken);
            if (ttlSeconds > 0) {
                String blacklistKey = "jwt:blacklist:" + jwtProvider.getTokenFingerprint(rawAccessToken);
                redisService.saveWithTTL(blacklistKey, Boolean.TRUE, ttlSeconds, TimeUnit.SECONDS);
            }
        }
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        log.info("User logged out cleanly: {}", username != null ? username : "anonymous");
    }

    private void validateAccountStatus(Account account) {
        switch (account.getStatus()) {
            case INACTIVE -> throw new AuthenticationFailedException(ErrorCode.AUTH_009);
            case SUSPENDED -> throw new AuthenticationFailedException(ErrorCode.AUTH_007);
            case ACTIVE -> {
            }
            default -> throw new AuthenticationFailedException(ErrorCode.AUTH_001);
        }
    }

    private void preloadPermissionCache(String accountId) {
        try {
            permissionCacheService.getPermissions(accountId);
        } catch (Exception e) {
            log.warn("Failed to preload permission cache for accountId={}: {}", accountId, e.getMessage());
        }
    }
}
