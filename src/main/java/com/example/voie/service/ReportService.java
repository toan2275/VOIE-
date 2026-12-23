package com.example.voie.service;

import com.example.voie.entity.dto.response.ReportDashboardResponse;
import com.example.voie.entity.dto.response.ReportSummaryResponse;

public interface ReportService {
    ReportSummaryResponse getOperationalSummary();

    ReportDashboardResponse getDashboardAnalytics(String range);
}
