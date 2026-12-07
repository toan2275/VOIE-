package com.example.voie.utils;

import com.example.voie.entity.enums.ActionType;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;

/**
 * Central helper for building and normalizing permission codes ({@code PERM_<RESOURCE>_<ACTION>}).
 */
public final class PermissionCodeUtils {

    private PermissionCodeUtils() {
    }

    public static String generateCode(String resource, ActionType action) {
        if (action == null) {
            throw new BadRequestException(ErrorCode.PERM_010);
        }
        return "PERM_" + normalizeResource(resource) + "_" + action.name();
    }

    public static String normalizeResource(String resource) {
        if (resource == null || resource.isBlank()) {
            throw new BadRequestException(ErrorCode.PERM_009);
        }
        String normalized = resource.trim().toUpperCase();
        if (!normalized.matches("^[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*$")) {
            throw new BadRequestException(ErrorCode.PERM_009);
        }
        return normalized;
    }
}
