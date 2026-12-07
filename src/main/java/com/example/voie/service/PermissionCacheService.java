package com.example.voie.service;

import java.util.Set;

public interface PermissionCacheService {

    Set<String> getPermissions(String userId);

    void evictPermissions(String userId);

    void evictAllUsers();
}
