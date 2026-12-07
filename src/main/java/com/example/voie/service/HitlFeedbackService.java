package com.example.voie.service;

import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface HitlFeedbackService {
    PageResponse<HitlFeedbackResponse> getFeedbacks(Boolean exportedOnly, Pageable pageable);
    HitlFeedbackResponse recordFeedback(CreateHitlFeedbackRequest request);
}
