package com.example.voie.service.impl;

import com.example.voie.entity.AuditLog;
import com.example.voie.entity.dto.response.AuditLogResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.repository.AuditLogRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.AuditLogService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private static final int MAX_JSON_LENGTH = 4000;
    private static final int MAX_SUMMARY_LENGTH = 500;
    private static final String MASKED_VALUE = "***MASKED***";
    private static final List<String> SENSITIVE_KEY_TOKENS = List.of(
            "password", "token", "secret", "apikey", "api_key", "authorization"
    );

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(String moduleName, Pageable pageable) {
        Page<AuditLog> page = (moduleName != null && !moduleName.isBlank())
                ? auditLogRepository.findByModuleNameIgnoreCaseOrderByCreatedAtDesc(moduleName.trim(), pageable)
                : auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);

        List<AuditLogResponse> content = page.getContent().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.from(page, content);
    }

    @Override
    @Transactional
    public void record(
            String moduleName,
            String actionName,
            String entityType,
            String entityId,
            String summary,
            Object beforeState,
            Object afterState) {
        try {
            String actor = SecurityUtils.getCurrentUsername();
            if (actor == null || actor.isBlank()) {
                actor = "system";
            }
            AuditLog entry = AuditLog.builder()
                    .actorUsername(actor)
                    .moduleName(normalizeCode(moduleName, "SYSTEM"))
                    .actionName(normalizeCode(actionName, "UPDATE"))
                    .entityType(normalizeCode(entityType, "ENTITY"))
                    .entityId(entityId)
                    .summary(truncate(summary != null ? summary.trim() : actionName, MAX_SUMMARY_LENGTH))
                    .beforeJson(serializeMasked(beforeState))
                    .afterJson(serializeMasked(afterState))
                    .build();
            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.warn("Không thể ghi AuditLog [{} / {}]: {}", moduleName, actionName, ex.getMessage());
        }
    }

    private String serializeMasked(Object value) {
        if (value == null) {
            return null;
        }
        try {
            JsonNode tree = objectMapper.valueToTree(value);
            maskSensitiveNodes(tree);
            return truncate(objectMapper.writeValueAsString(tree), MAX_JSON_LENGTH);
        } catch (Exception ex) {
            return truncate(String.valueOf(value), MAX_JSON_LENGTH);
        }
    }

    private void maskSensitiveNodes(JsonNode node) {
        if (node == null) {
            return;
        }
        if (node.isObject()) {
            ObjectNode obj = (ObjectNode) node;
            Iterator<Map.Entry<String, JsonNode>> fields = obj.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                if (isSensitiveKey(entry.getKey())) {
                    obj.put(entry.getKey(), MASKED_VALUE);
                } else {
                    maskSensitiveNodes(entry.getValue());
                }
            }
        } else if (node.isArray()) {
            ArrayNode arr = (ArrayNode) node;
            for (JsonNode child : arr) {
                maskSensitiveNodes(child);
            }
        }
    }

    private boolean isSensitiveKey(String key) {
        if (key == null) {
            return false;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        for (String token : SENSITIVE_KEY_TOKENS) {
            if (lower.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeCode(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen - 3) + "...";
    }

    private AuditLogResponse toResponse(AuditLog entity) {
        return AuditLogResponse.builder()
                .id(entity.getId())
                .actorUsername(entity.getActorUsername())
                .moduleName(entity.getModuleName())
                .actionName(entity.getActionName())
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .summary(entity.getSummary())
                .beforeJson(entity.getBeforeJson())
                .afterJson(entity.getAfterJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
