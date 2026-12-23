package com.example.voie.service;

import java.util.List;

public interface FacebookGraphService {

    record GraphPagePost(
            String externalPostId,
            String title,
            String content
    ) {
    }

    record GraphPostComment(
            String externalCommentId,
            String parentExternalId,
            String authorExternalId,
            String authorName,
            String message
    ) {
    }

    String verifyWebhookChallenge(String mode, String verifyToken, String challenge);

    void verifyWebhookSignature(String signatureHeader, String rawPayload);

    boolean isConfiguredForSending();

    boolean isAutoCreateUnknownPost();

    boolean isOwnPageAuthor(String authorExternalId);

    String replyToComment(String externalCommentId, String message);

    String publishPagePost(String pageId, String accessToken, String message);

    String publishPagePost(String pageId, String accessToken, String message, List<String> imageUrls);

    String verifyPageAccessToken(String pageId, String accessToken);

    List<GraphPagePost> fetchPagePosts(String pageId, String accessToken, int limit);

    List<GraphPostComment> fetchPostComments(String externalPostId, String accessToken, int limit);
}
