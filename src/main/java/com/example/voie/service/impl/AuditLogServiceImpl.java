package com.example.voie.service.impl;

import com.example.voie.entity.dto.response.AuditLogResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.repository.AuditLogRepository;
import com.example.voie.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Override
    public PageResponse<AuditLogResponse> getAuditLogs(String moduleName, Pageable pageable) {
        // TODO: Triển khai lọc và phân trang nhật ký thao tác hệ thống
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }
}
