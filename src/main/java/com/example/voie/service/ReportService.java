package com.example.voie.service;

import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.response.AuditLogResponse;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.ReportSummaryResponse;
import org.springframework.data.domain.Pageable;

public interface ReportService {
    ReportSummaryResponse getOperationalSummary();
}
