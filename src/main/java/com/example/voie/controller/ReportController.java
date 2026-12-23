package com.example.voie.controller;

import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ReportDashboardResponse;
import com.example.voie.entity.dto.response.ReportSummaryResponse;
import com.example.voie.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Operational Reports", description = "Server-side analytics for orders, revenue, AI comments, CRM & Pancake operations")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Get real-time operational & dashboard metrics summary from MySQL")
    public BaseResponse<ReportSummaryResponse> getSummary(
            @RequestParam(required = false) Integer days) {
        return BaseResponse.success(reportService.getOperationalSummary(days));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('PERM_ORDER_READ')")
    @Operation(summary = "Get aggregated dashboard analytics (KPIs, daily series, top products, comments, recent orders)")
    public BaseResponse<ReportDashboardResponse> getDashboard(
            @RequestParam(defaultValue = "7d") String range) {
        return BaseResponse.success(reportService.getDashboardAnalytics(range));
    }
}
