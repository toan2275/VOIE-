package com.example.voie.service.impl;

import com.example.voie.entity.ChannelConfig;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.ForbiddenException;
import com.example.voie.exception.UnauthorizedException;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.service.FacebookGraphService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookGraphServiceImpl implements FacebookGraphService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SHA256_PREFIX = "sha256=";

    private final ChannelConfigRepository channelConfigRepository;
    private final WebClient.Builder webClientBuilder;

    @Value("${app.facebook.verify-token:}")
    private String configuredVerifyToken;

    @Value("${app.facebook.app-secret:}")
    private String configuredAppSecret;

    @Value("${app.facebook.page-id:}")
    private String configuredPageId;

    @Value("${app.facebook.page-access-token:}")
    private String configuredPageAccessToken;

    @Value("${app.facebook.graph-api-url:https://graph.facebook.com/v21.0}")
    private String graphApiUrl;

    @Value("${app.facebook.timeout-ms:10000}")
    private int timeoutMs;

    @Value("${app.facebook.auto-create-unknown-post:false}")
    private boolean autoCreateUnknownPost;

    @Override
    public String verifyWebhookChallenge(String mode, String verifyToken, String challenge) {
        if (!"subscribe".equalsIgnoreCase(mode) || !isNonBlank(verifyToken)) {
            throw new ForbiddenException(ErrorCode.FB_002);
        }

        String candidateToken = verifyToken.trim();
        boolean matchedChannel = channelConfigRepository.findByWebhookEnabledTrue().stream()
                .map(ChannelConfig::getVerifyToken)
                .filter(FacebookGraphServiceImpl::isNonBlank)
                .anyMatch(savedToken -> constantTimeEquals(savedToken.trim(), candidateToken));

        boolean matchedEnv = isNonBlank(configuredVerifyToken)
                && constantTimeEquals(configuredVerifyToken.trim(), candidateToken);

        if (!matchedChannel && !matchedEnv) {
            throw new ForbiddenException(ErrorCode.FB_002);
        }

        return challenge != null ? challenge : "";
    }

    @Override
    public void verifyWebhookSignature(String signatureHeader, String rawPayload) {
        if (!isNonBlank(configuredAppSecret)) {
            return;
        }
        if (!isNonBlank(signatureHeader) || !signatureHeader.startsWith(SHA256_PREFIX)) {
            throw new UnauthorizedException(ErrorCode.FB_001);
        }

        String providedHex = signatureHeader.substring(SHA256_PREFIX.length()).trim().toLowerCase(Locale.ROOT);
        String payload = rawPayload != null ? rawPayload : "";

        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec secretKey = new SecretKeySpec(
                    configuredAppSecret.trim().getBytes(StandardCharsets.UTF_8),
                    HMAC_SHA256
            );
            mac.init(secretKey);
            byte[] hmacBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String expectedHex = toLowerHex(hmacBytes);

            if (!MessageDigest.isEqual(
                    expectedHex.getBytes(StandardCharsets.UTF_8),
                    providedHex.getBytes(StandardCharsets.UTF_8))) {
                throw new UnauthorizedException(ErrorCode.FB_001);
            }
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Failed computing webhook HMAC-SHA256: {}", ex.getMessage());
            throw new UnauthorizedException(ErrorCode.FB_001);
        }
    }

    @Override
    public boolean isConfiguredForSending() {
        return resolveActivePageAccessToken() != null;
    }

    @Override
    public boolean isAutoCreateUnknownPost() {
        return autoCreateUnknownPost;
    }

    @Override
    public boolean isOwnPageAuthor(String authorExternalId) {
        if (!isNonBlank(authorExternalId)) {
            return false;
        }
        String trimmedId = authorExternalId.trim();
        if (isNonBlank(configuredPageId) && configuredPageId.trim().equals(trimmedId)) {
            return true;
        }
        return channelConfigRepository.findByPageId(trimmedId).isPresent();
    }

    @Override
    public String replyToComment(String externalCommentId, String message) {
        if (!isNonBlank(externalCommentId)) {
            throw new IllegalStateException("Bình luận chưa có external_comment_id từ Facebook.");
        }
        String token = resolveActivePageAccessToken();
        if (token == null) {
            throw new IllegalStateException("Chưa cấu hình Facebook Page Access Token để gửi phản hồi.");
        }

        String endpoint = buildEndpoint(externalCommentId.trim() + "/comments");

        try {
            JsonNode response = webClientBuilder.build()
                    .post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("message", message))
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(timeoutMs, 1000)));

            String replyId = response != null ? response.path("id").asText(null) : null;
            if (!isNonBlank(replyId)) {
                throw new IllegalStateException("Facebook Graph API không trả về mã bình luận phản hồi.");
            }
            return replyId.trim();
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    @Override
    public String publishPagePost(String pageId, String accessToken, String message) {
        if (!isNonBlank(pageId) || !isNonBlank(accessToken)) {
            throw new IllegalStateException("Thiếu Page ID hoặc Page Access Token.");
        }
        if (!isNonBlank(message)) {
            throw new IllegalStateException("Nội dung bài viết đăng lên Facebook không được để trống.");
        }
        String endpoint = buildEndpoint(pageId.trim() + "/feed");

        try {
            JsonNode response = webClientBuilder.build()
                    .post()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken.trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Map.of("message", message.trim()))
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(timeoutMs, 1000)));

            String postId = response != null ? response.path("id").asText(null) : null;
            if (!isNonBlank(postId)) {
                throw new IllegalStateException("Facebook Graph API không trả về ID bài viết mới.");
            }
            return postId.trim();
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    @Override
    public String verifyPageAccessToken(String pageId, String accessToken) {
        if (!isNonBlank(pageId) || !isNonBlank(accessToken)) {
            throw new IllegalStateException("Thiếu Page ID hoặc Page Access Token.");
        }
        String endpoint = buildEndpoint(pageId.trim() + "?fields=id,name");

        try {
            JsonNode response = webClientBuilder.build()
                    .get()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken.trim())
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(timeoutMs, 1000)));

            String verifiedId = response != null ? response.path("id").asText(null) : null;
            if (!isNonBlank(verifiedId)) {
                throw new IllegalStateException("Facebook Graph API không xác nhận được Fanpage.");
            }
            String verifiedName = response.path("name").asText(null);
            return isNonBlank(verifiedName) ? verifiedName.trim() : verifiedId.trim();
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    @Override
    public List<GraphPagePost> fetchPagePosts(String pageId, String accessToken, int limit) {
        if (!isNonBlank(pageId) || !isNonBlank(accessToken)) {
            throw new IllegalStateException("Thiếu Page ID hoặc Page Access Token.");
        }
        String endpoint = buildEndpoint(pageId.trim() + "/posts?fields=id,message,story&limit="
                + Math.max(1, Math.min(limit, 50)));

        try {
            JsonNode response = webClientBuilder.build()
                    .get()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken.trim())
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(timeoutMs, 1000)));

            JsonNode data = response != null ? response.path("data") : null;
            if (data == null || !data.isArray()) {
                return Collections.emptyList();
            }

            List<GraphPagePost> posts = new ArrayList<>();
            for (JsonNode node : data) {
                String postId = node.path("id").asText(null);
                String body = node.path("message").asText(null);
                if (!isNonBlank(body)) {
                    body = node.path("story").asText(null);
                }
                if (!isNonBlank(postId) || !isNonBlank(body)) {
                    continue;
                }
                String firstLine = body.trim().split("\\R")[0].trim();
                String title = firstLine.length() > 140 ? firstLine.substring(0, 140) : firstLine;
                posts.add(new GraphPagePost(postId.trim(), title, body.trim()));
            }
            return posts;
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    @Override
    public List<GraphPostComment> fetchPostComments(String externalPostId, String accessToken, int limit) {
        if (!isNonBlank(externalPostId) || !isNonBlank(accessToken)) {
            throw new IllegalStateException("Thiếu Post ID hoặc Page Access Token.");
        }
        String endpoint = buildEndpoint(externalPostId.trim() + "/comments?fields=id,message,from,parent{id}&limit="
                + Math.max(1, Math.min(limit, 100)));

        try {
            JsonNode response = webClientBuilder.build()
                    .get()
                    .uri(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken.trim())
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(Duration.ofMillis(Math.max(timeoutMs, 1000)));

            JsonNode data = response != null ? response.path("data") : null;
            if (data == null || !data.isArray()) {
                return Collections.emptyList();
            }

            List<GraphPostComment> comments = new ArrayList<>();
            for (JsonNode node : data) {
                String cmtId = node.path("id").asText(null);
                String message = node.path("message").asText(null);
                if (!isNonBlank(cmtId) || !isNonBlank(message)) {
                    continue;
                }
                JsonNode fromNode = node.path("from");
                String authorId = fromNode.path("id").asText(null);
                String authorName = fromNode.path("name").asText(null);
                String parentId = node.path("parent").path("id").asText(null);
                comments.add(new GraphPostComment(
                        cmtId.trim(),
                        isNonBlank(parentId) ? parentId.trim() : null,
                        isNonBlank(authorId) ? authorId.trim() : null,
                        isNonBlank(authorName) ? authorName.trim() : "Khách Facebook",
                        message.trim()
                ));
            }
            return comments;
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    private String buildEndpoint(String path) {
        String baseUrl = graphApiUrl.endsWith("/")
                ? graphApiUrl.substring(0, graphApiUrl.length() - 1)
                : graphApiUrl;
        String cleanPath = path.startsWith("/") ? path.substring(1) : path;
        return baseUrl + "/" + cleanPath;
    }

    private static String formatGraphError(WebClientResponseException ex) {
        return "HTTP " + ex.getStatusCode().value() + " - " + ex.getResponseBodyAsString();
    }

    private String resolveActivePageAccessToken() {
        List<ChannelConfig> enabledChannels = channelConfigRepository.findByWebhookEnabledTrue();
        for (ChannelConfig channel : enabledChannels) {
            if ((channel.getPlatform() == PostPlatform.FACEBOOK || channel.getPlatform() == PostPlatform.MULTI_CHANNEL)
                    && isNonBlank(channel.getAccessToken())) {
                return channel.getAccessToken().trim();
            }
        }
        if (isNonBlank(configuredPageAccessToken)) {
            return configuredPageAccessToken.trim();
        }
        return null;
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String toLowerHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }
}
