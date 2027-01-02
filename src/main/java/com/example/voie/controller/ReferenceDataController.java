package com.example.voie.controller;

import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.service.ReferenceDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Reference Data", description = "Curated quick samples and multi-turn sample conversations")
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
}
