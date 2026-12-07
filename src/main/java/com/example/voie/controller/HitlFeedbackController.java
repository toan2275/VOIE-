package com.example.voie.controller;

import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.service.HitlFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/hitl-feedback")
@RequiredArgsConstructor
@Tag(name = "HITL Feedback & Dataset (Skeleton)", description = "Human-in-the-loop correction capture for NER retraining")
public class HitlFeedbackController {

    private final HitlFeedbackService hitlFeedbackService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "[Skeleton] List collected HITL correction samples")
    public BaseResponse<PageResponse<HitlFeedbackResponse>> getFeedbacks(
            @RequestParam(required = false) Boolean exportedOnly,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return BaseResponse.success(hitlFeedbackService.getFeedbacks(exportedOnly, PageRequest.of(page, size)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "[Skeleton] Record human correction feedback for training dataset")
    public BaseResponse<HitlFeedbackResponse> recordFeedback(@Valid @RequestBody CreateHitlFeedbackRequest request) {
        return BaseResponse.success(hitlFeedbackService.recordFeedback(request), "Đã ghi nhận mẫu HITL feedback (skeleton)");
    }
}
