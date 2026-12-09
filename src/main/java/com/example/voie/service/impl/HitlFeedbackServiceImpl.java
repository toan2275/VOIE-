package com.example.voie.service.impl;

import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.repository.HitlFeedbackRepository;
import com.example.voie.security.SecurityUtils;
import com.example.voie.service.HitlFeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HitlFeedbackServiceImpl implements HitlFeedbackService {

    private final HitlFeedbackRepository hitlFeedbackRepository;

    @Override
    public PageResponse<HitlFeedbackResponse> getFeedbacks(Boolean exportedOnly, Pageable pageable) {
        // TODO: Triển khai danh sách mẫu HITL feedback để xuất dataset huấn luyện lại M2/M3
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public HitlFeedbackResponse recordFeedback(CreateHitlFeedbackRequest request) {
        // TODO: Lưu cặp nhãn trước/sau chỉnh sửa HITL vào DB
        return HitlFeedbackResponse.builder()
                .draftOrderId(request.getDraftOrderId())
                .rawText(request.getRawText())
                .engineUsed(request.getEngineUsed())
                .correctedFields(request.getCorrectedFields())
                .reviewedBy(SecurityUtils.getCurrentUsername())
                .exportedToDataset(false)
                .createdAt(LocalDateTime.now())
                .build();
    }
}
