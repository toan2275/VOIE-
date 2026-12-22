package com.example.voie.service;

import com.example.voie.entity.dto.response.ReportSummaryResponse;

public interface ReportService {
    ReportSummaryResponse getOperationalSummary(Integer days);
}
