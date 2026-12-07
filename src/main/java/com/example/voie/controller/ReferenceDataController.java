package com.example.voie.controller;

import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.service.ReferenceDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Reference Data", description = "Quick samples, Pancake demo conversations & benchmark metrics")
public class ReferenceDataController {

    private final ReferenceDataService referenceDataService;

    @GetMapping("/samples")
    @Operation(summary = "Get curated UC-01..UC-04 quick extraction sample messages")
    public ResponseEntity<BaseResponse<Map<String, Object>>> getSamples() {
        return ResponseEntity.ok(BaseResponse.success(referenceDataService.getQuickSamples()));
    }

    @GetMapping("/conversations")
    @Operation(summary = "Get 18 Pancake-style multi-turn sample conversations")
    public ResponseEntity<BaseResponse<Map<String, Object>>> getConversations() {
        return ResponseEntity.ok(BaseResponse.success(referenceDataService.getConversations()));
    }

    @GetMapping("/benchmarks")
    @Operation(summary = "Get M1/M2/M3 experimental evaluation benchmarks on val/test_internal/test_independent")
    public ResponseEntity<BaseResponse<Map<String, Object>>> getBenchmarks() {
        return ResponseEntity.ok(BaseResponse.success(referenceDataService.getBenchmarks()));
    }
}
