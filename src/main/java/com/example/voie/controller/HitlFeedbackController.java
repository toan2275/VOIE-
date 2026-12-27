package com.example.voie.controller;

import com.example.voie.entity.dto.request.CreateHitlFeedbackRequest;
import com.example.voie.entity.dto.request.ExportHitlDatasetRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.HitlFeedbackExportResponse;
import com.example.voie.entity.dto.response.HitlFeedbackResponse;
import com.example.voie.entity.dto.response.HitlFeedbackSummaryResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.service.HitlFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/hitl-feedback")
@Tag(name = "HITL Feedback & Dataset", description = "Human-in-the-loop correction capture and JSONL dataset export for M3 retraining")
public class HitlFeedbackController {

    private final HitlFeedbackService hitlFeedbackService;

    public HitlFeedbackController(HitlFeedbackService hitlFeedbackService) {
        this.hitlFeedbackService = hitlFeedbackService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "List collected HITL correction samples with filter and search")
    public BaseResponse<PageResponse<HitlFeedbackResponse>> getFeedbacks(
            @RequestParam(required = false) Boolean exportedOnly,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return BaseResponse.success(hitlFeedbackService.getFeedbacks(exportedOnly, keyword, PageRequest.of(page, size)));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "Get HITL dataset summary metrics and corrected field distribution")
    public BaseResponse<HitlFeedbackSummaryResponse> getSummary() {
        return BaseResponse.success(hitlFeedbackService.getSummary());
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "Record human correction feedback for training dataset")
    public BaseResponse<HitlFeedbackResponse> recordFeedback(@Valid @RequestBody CreateHitlFeedbackRequest request) {
        return BaseResponse.success(hitlFeedbackService.recordFeedback(request), "Đã lưu mẫu HITL feedback vào dataset");
    }

    @PostMapping("/export")
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "Export HITL feedback samples as JSONL dataset and mark exported")
    public BaseResponse<HitlFeedbackExportResponse> exportDataset(
            @RequestBody(required = false) ExportHitlDatasetRequest request) {
        HitlFeedbackExportResponse result = hitlFeedbackService.exportDataset(request);
        return BaseResponse.success(result, "Đã xuất " + result.getExportedCount() + " mẫu HITL sang định dạng JSONL");
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_ORDER_REVIEW')")
    @Operation(summary = "Delete a HITL feedback sample")
    public BaseResponse<Void> deleteFeedback(@PathVariable String id) {
        hitlFeedbackService.deleteFeedback(id);
        return BaseResponse.success(null, "Đã xóa mẫu HITL feedback");
    }
}
