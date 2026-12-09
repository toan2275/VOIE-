package com.example.voie.service.impl;

import com.example.voie.entity.dto.response.FacebookWebhookProcessResponse;
import com.example.voie.service.FacebookWebhookService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FacebookWebhookServiceImpl implements FacebookWebhookService {

    @Override
    public String verifyWebhook(String mode, String verifyToken, String challenge) {
        // TODO: Triển khai xác thực hub.verify_token từ Facebook Page Webhook
        return challenge != null ? challenge : "";
    }

    @Override
    public FacebookWebhookProcessResponse handleWebhookEvent(String signatureHeader, String rawPayload) {
        // TODO: Triển khai kiểm tra chữ ký X-Hub-Signature-256 và xử lý sự kiện comment
        return FacebookWebhookProcessResponse.builder()
                .receivedEvents(0)
                .processedComments(0)
                .skippedEvents(0)
                .comments(List.of())
                .build();
    }
}
