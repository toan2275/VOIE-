package com.example.voie.controller;

import com.example.voie.entity.dto.request.CompareRequest;
import com.example.voie.entity.dto.request.ExtractRequest;
import com.example.voie.entity.dto.request.ExtractTurnsRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.CompareResponse;
import com.example.voie.entity.dto.response.ExtractResponse;
import com.example.voie.entity.dto.response.MultiTurnExtractResponse;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.ExtractionService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Order Extraction", description = "Single-message & multi-turn Vietnamese order information extraction")
@RateLimit(key = "extraction", limit = 60, duration = 60, type = RateLimitType.USER)
public class ExtractionController {

    private final ExtractionService extractionService;

    @PostMapping("/extract")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Extract order fields & evidence spans from a single message")
    public ResponseEntity<BaseResponse<ExtractResponse>> extractSingle(@Valid @RequestBody ExtractRequest request) {
        return ResponseEntity.ok(BaseResponse.success(extractionService.extractSingle(request)));
    }

    @PostMapping("/extract-turns")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Merge multiple chat turns into structured draft order with override & line-item tracking")
    public ResponseEntity<BaseResponse<MultiTurnExtractResponse>> extractTurns(
            @Valid @RequestBody ExtractTurnsRequest request) {
        return ResponseEntity.ok(BaseResponse.success(extractionService.extractTurns(request)));
    }

    @PostMapping("/compare")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Compare M1 Baseline Regex, M2 Perceptron BIO-NER, and M3 Hybrid NER side-by-side")
    public ResponseEntity<BaseResponse<CompareResponse>> compareModels(@Valid @RequestBody CompareRequest request) {
        return ResponseEntity.ok(BaseResponse.success(extractionService.compareModels(request)));
    }
}
