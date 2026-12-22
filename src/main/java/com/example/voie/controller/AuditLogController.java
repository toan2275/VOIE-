package com.example.voie.controller;

import com.example.voie.entity.dto.response.AuditLogResponse;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Audit Logs", description = "System activity & compliance audit trail")
public class AuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ADMIN_MANAGE')")
    @Operation(summary = "Query system audit logs by module with pagination")
    public BaseResponse<PageResponse<AuditLogResponse>> getAuditLogs(
            @RequestParam(required = false) String moduleName,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return BaseResponse.success(auditLogService.getAuditLogs(moduleName, PageRequest.of(page, size)));
    }
}
