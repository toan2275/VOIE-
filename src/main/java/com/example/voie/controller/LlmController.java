package com.example.voie.controller;

import com.example.voie.entity.dto.request.LlmNormalizeRequest;
import com.example.voie.entity.dto.request.SuggestQuestionRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.LlmPreprocessResponse;
import com.example.voie.entity.dto.response.LlmStatusResponse;
import com.example.voie.entity.dto.response.SuggestQuestionResponse;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.LlmAssistantService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/llm")
@RequiredArgsConstructor
@Tag(name = "LLM Assistant", description = "Viet-Eng slang normalization & follow-up question generation")
@RateLimit(key = "llm", limit = 30, duration = 60, type = RateLimitType.USER)
public class LlmController {

    private final LlmAssistantService llmAssistantService;

    @GetMapping("/status")
    @Operation(summary = "Check configured LLM providers and offline fallback readiness")
    public ResponseEntity<BaseResponse<LlmStatusResponse>> status() {
        return ResponseEntity.ok(BaseResponse.success(llmAssistantService.getStatus()));
    }

    @PostMapping("/normalize")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Pre-normalize mixed Vietnamese-English slang text before extraction")
    public ResponseEntity<BaseResponse<LlmPreprocessResponse>> normalize(
            @Valid @RequestBody LlmNormalizeRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                llmAssistantService.normalizeMixedSlang(request.getText(), request.getLlm())));
    }

    @PostMapping("/suggest-question")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT')")
    @Operation(summary = "Suggest polite Vietnamese customer follow-up question for missing/ambiguous fields")
    public ResponseEntity<BaseResponse<SuggestQuestionResponse>> suggestQuestion(
            @Valid @RequestBody SuggestQuestionRequest request) {
        return ResponseEntity.ok(BaseResponse.success(llmAssistantService.suggestCustomerQuestion(request)));
    }
}
