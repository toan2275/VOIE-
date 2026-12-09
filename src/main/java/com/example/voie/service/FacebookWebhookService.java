package com.example.voie.service;

import com.example.voie.entity.dto.response.FacebookWebhookProcessResponse;

public interface FacebookWebhookService {

    String verifyWebhook(String mode, String verifyToken, String challenge);

    FacebookWebhookProcessResponse handleWebhookEvent(String signatureHeader, String rawPayload);
}
