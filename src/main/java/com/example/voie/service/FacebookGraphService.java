package com.example.voie.service;

public interface FacebookGraphService {

    String verifyWebhookChallenge(String mode, String verifyToken, String challenge);

    void verifyWebhookSignature(String signatureHeader, String rawPayload);

    boolean isConfiguredForSending();

    boolean isAutoCreateUnknownPost();

    boolean isOwnPageAuthor(String authorExternalId);

    String replyToComment(String externalCommentId, String message);
}
