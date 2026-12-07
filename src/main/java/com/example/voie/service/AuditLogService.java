package com.example.voie.service;

import com.example.voie.entity.dto.response.AuditLogResponse;
import com.example.voie.entity.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface AuditLogService {
    PageResponse<AuditLogResponse> getAuditLogs(String moduleName, Pageable pageable);
}
