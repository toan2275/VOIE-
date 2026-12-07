package com.example.voie.controller;

import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.FacebookWebhookProcessResponse;
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.FacebookWebhookService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/webhooks/facebook")
@RequiredArgsConstructor
@Tag(name = "Facebook Page Webhook", description = "Facebook Graph API webhook verification and auto-reply receiver")
public class FacebookWebhookController {

    private final FacebookWebhookService facebookWebhookService;

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    @Operation(summary = "Verify Facebook Page webhook subscription challenge")
    public ResponseEntity<String> verifyWebhook(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        String verifiedChallenge = facebookWebhookService.verifyWebhook(mode, verifyToken, challenge);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .body(verifiedChallenge);
    }

    @PostMapping
    @RateLimit(key = "fb-webhook", limit = 120, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Receive Facebook Page feed comment webhook events and run AI auto-reply")
    public ResponseEntity<BaseResponse<FacebookWebhookProcessResponse>> handleWebhook(
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signatureHeader,
            @RequestBody String rawPayload) {
        FacebookWebhookProcessResponse result = facebookWebhookService.handleWebhookEvent(signatureHeader, rawPayload);
        return ResponseEntity.ok(BaseResponse.success(result, "EVENT_RECEIVED"));
    }
}
