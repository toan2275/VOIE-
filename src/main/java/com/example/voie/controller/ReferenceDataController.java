package com.example.voie.controller;

import com.example.voie.entity.dto.request.BenchmarkEvaluateRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.BenchmarkLiveEvalResponse;
import com.example.voie.service.ReferenceDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Reference & Benchmark Data", description = "Curated quick samples, conversations, historical M1/M2/M3 benchmarks and live M3 evaluator")
public class ReferenceDataController {

    private final ReferenceDataService referenceDataService;

    @GetMapping("/samples")
    @Operation(summary = "List curated quick test samples across 8 NLP phenomena")
    public BaseResponse<Map<String, Object>> getSamples() {
        return BaseResponse.success(referenceDataService.getQuickSamples());
    }

    @GetMapping("/conversations")
    @Operation(summary = "Get multi-turn sample conversation documentation dataset")
    public BaseResponse<Map<String, Object>> getConversations() {
        return BaseResponse.success(referenceDataService.getConversations());
    }

    @GetMapping("/benchmarks")
    @Operation(summary = "Get M1/M2/M3 experimental benchmark report metrics across splits and slices")
    public BaseResponse<Map<String, Object>> getBenchmarks() {
        return BaseResponse.success(referenceDataService.getBenchmarks());
    }

    @PostMapping("/benchmarks/evaluate")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Run live M3 extraction benchmark evaluation on gold sample suite or custom text")
    public BaseResponse<BenchmarkLiveEvalResponse> evaluateLiveM3(
            @Valid @RequestBody(required = false) BenchmarkEvaluateRequest request) {
        return BaseResponse.success(
                referenceDataService.evaluateLiveM3(request),
                "Đã hoàn tất đánh giá trực tiếp engine M3"
        );
    }
}
