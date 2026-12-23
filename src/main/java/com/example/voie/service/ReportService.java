package com.example.voie.service;

import com.example.voie.entity.dto.response.ReportDashboardResponse;
import com.example.voie.entity.dto.response.ReportSummaryResponse;

public interface ReportService {
    default ReportSummaryResponse getOperationalSummary() {
        return getOperationalSummary(null);
    }

    ReportSummaryResponse getOperationalSummary(Integer days);

    ReportDashboardResponse getDashboardAnalytics(String range);
}
