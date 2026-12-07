package com.example.voie.service.impl;

import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.StorageException;
import com.example.voie.repository.PermissionRepository;
import com.example.voie.service.PermissionCacheService;
import com.example.voie.service.RedisService;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class PermissionCacheServiceImpl implements PermissionCacheService {

    private static final String KEY_PREFIX = "user:permissions:";
    private static final long PERMISSION_CACHE_TTL_MINUTES = 15;

    private final RedisService redisService;
    private final PermissionRepository permissionRepository;

    @Override
    public Set<String> getPermissions(String userId) {
        if (userId == null || userId.isBlank()) {
            return Collections.emptySet();
        }

        String key = KEY_PREFIX + userId;
        try {
            var cached = redisService.getOptional(key, new TypeReference<Set<String>>() {});
            if (cached.isPresent()) {
                return cached.get();
            }
        } catch (Exception e) {
            log.debug("Permission cache read skipped for userId={}: {}", userId, e.getMessage());
        }

        Set<String> permissions;
        try {
            permissions = permissionRepository.getPermissionCodesByUserId(userId);
            if (permissions == null) {
                permissions = Collections.emptySet();
            }
        } catch (Exception e) {
            log.error("Failed to query permissions for userId={}: {}", userId, e.getMessage(), e);
            throw new StorageException(ErrorCode.PERM_013, HttpStatus.SERVICE_UNAVAILABLE);
        }

        try {
            redisService.saveWithTTL(key, permissions, PERMISSION_CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.debug("Permission cache save skipped for userId={}: {}", userId, e.getMessage());
        }

        return permissions;
    }

    @Override
    public void evictPermissions(String userId) {
        try {
            redisService.delete(KEY_PREFIX + userId);
        } catch (Exception e) {
            log.debug("Permission cache evict skipped for userId={}: {}", userId, e.getMessage());
        }
    }

    @Override
    public void evictAllUsers() {
        try {
            Set<String> keys = redisService.getAllKeys(KEY_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redisService.delete(keys);
            }
        } catch (Exception e) {
            log.debug("Permission cache evictAll skipped: {}", e.getMessage());
        }
    }
}
