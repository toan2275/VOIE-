package com.example.voie.controller;

import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.HealthResponse;
import com.example.voie.service.CatalogService;
import com.example.voie.service.LlmAssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/health")
@RequiredArgsConstructor
@Tag(name = "Health", description = "System health check & runtime capabilities")
public class HealthController {

    private final CatalogService catalogService;
    private final LlmAssistantService llmAssistantService;

    @Value("${spring.application.name:voie}")
    private String applicationName;

    @GetMapping
    @Operation(summary = "Check VOIE API health status")
    public ResponseEntity<BaseResponse<HealthResponse>> health() {
        HealthResponse response = HealthResponse.builder()
                .service(applicationName)
                .status("UP")
                .defaultMethod("M3_hybrid_ner_norm")
                .productsCount(catalogService.countActiveProducts())
                .categoriesCount(catalogService.countCategories())
                .llm(llmAssistantService.getStatus())
                .timestamp(Instant.now())
                .build();
        return ResponseEntity.ok(BaseResponse.success(response, "Hệ thống hoạt động bình thường"));
    }
}
