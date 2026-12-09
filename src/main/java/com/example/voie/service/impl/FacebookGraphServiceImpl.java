package com.example.voie.service.impl;

import com.example.voie.service.FacebookGraphService;
import org.springframework.stereotype.Service;

@Service
public class FacebookGraphServiceImpl implements FacebookGraphService {

    @Override
    public String verifyWebhookChallenge(String mode, String verifyToken, String challenge) {
        // TODO: Triển khai xác minh challenge Facebook Graph API
        return challenge != null ? challenge : "";
    }

    @Override
    public void verifyWebhookSignature(String signatureHeader, String rawPayload) {
        // TODO: Triển khai kiểm tra chữ ký HMAC-SHA256
    }

    @Override
    public boolean isConfiguredForSending() {
        return false;
    }

    @Override
    public boolean isAutoCreateUnknownPost() {
        return false;
    }

    @Override
    public boolean isOwnPageAuthor(String authorExternalId) {
        return false;
    }

    @Override
    public String replyToComment(String externalCommentId, String message) {
        // TODO: Triển khai gửi phản hồi bình luận lên Facebook Graph API
        return null;
    }
}
