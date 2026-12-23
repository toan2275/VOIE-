package com.example.voie.service.impl;

import com.example.voie.entity.ChannelConfig;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.ForbiddenException;
import com.example.voie.exception.UnauthorizedException;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.service.FacebookGraphService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookGraphServiceImpl implements FacebookGraphService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SHA256_PREFIX = "sha256=";
    private static final int MIN_TIMEOUT_MS = 1000;
    private static final int MAX_ATTACHED_IMAGES = 6;
    private static final int MAX_PAGE_POSTS_LIMIT = 50;
    private static final int MAX_POST_COMMENTS_LIMIT = 100;
    private static final int MAX_POST_TITLE_LENGTH = 140;

    private static final int GRAPH_ERR_INVALID_TOKEN = 190;
    private static final int GRAPH_ERR_PERMISSION_DENIED = 200;
    private static final int GRAPH_ERR_APP_PERMISSION_DENIED = 10;
    private static final int GRAPH_ERR_INVALID_PARAM = 100;
    private static final int GRAPH_ERR_RATE_LIMIT_APP = 4;
    private static final int GRAPH_ERR_RATE_LIMIT_USER = 17;
    private static final int GRAPH_ERR_RATE_LIMIT_PAGE = 32;

    private final ChannelConfigRepository channelConfigRepository;
    private final ObjectMapper objectMapper;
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
            String expectedHex = toLowerHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));

            if (!constantTimeEquals(expectedHex, providedHex)) {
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

        JsonNode response = postGraph(externalCommentId.trim() + "/comments", token, Map.of("message", message));
        String replyId = textOrNull(response, "id");
        if (!isNonBlank(replyId)) {
            throw new IllegalStateException("Facebook Graph API không trả về mã bình luận phản hồi.");
        }
        return replyId.trim();
    }

    @Override
    public String publishPagePost(String pageId, String accessToken, String message) {
        return publishPagePost(pageId, accessToken, message, Collections.emptyList());
    }

    @Override
    public String publishPagePost(String pageId, String accessToken, String message, List<String> imageUrls) {
        requireCredentials(pageId, accessToken, "Thiếu Page ID hoặc Page Access Token.");
        if (!isNonBlank(message)) {
            throw new IllegalStateException("Nội dung bài viết đăng lên Facebook không được để trống.");
        }

        String cleanPageId = pageId.trim();
        String cleanToken = accessToken.trim();
        String cleanMessage = message.trim();
        List<String> validImages = filterPublicImageUrls(imageUrls);

        if (validImages.size() == 1) {
            String singlePhotoPostId = tryPublishSinglePhotoPost(cleanPageId, cleanToken, cleanMessage, validImages.get(0));
            if (isNonBlank(singlePhotoPostId)) {
                return singlePhotoPostId;
            }
        } else if (validImages.size() > 1) {
            List<String> mediaIds = uploadUnpublishedPhotos(cleanPageId, cleanToken, validImages);
            if (!mediaIds.isEmpty()) {
                return publishFeedWithAttachedMedia(cleanPageId, cleanToken, cleanMessage, mediaIds);
            }
        }

        return publishFeedWithAttachedMedia(cleanPageId, cleanToken, cleanMessage, Collections.emptyList());
    }

    @Override
    public String verifyPageAccessToken(String pageId, String accessToken) {
        requireCredentials(pageId, accessToken, "Thiếu Page ID hoặc Page Access Token.");
        JsonNode response = getGraph(pageId.trim() + "?fields=id,name", accessToken.trim());

        String verifiedId = textOrNull(response, "id");
        if (!isNonBlank(verifiedId)) {
            throw new IllegalStateException("Facebook Graph API không xác nhận được Fanpage.");
        }
        String verifiedName = textOrNull(response, "name");
        return isNonBlank(verifiedName) ? verifiedName.trim() : verifiedId.trim();
    }

    @Override
    public List<GraphPagePost> fetchPagePosts(String pageId, String accessToken, int limit) {
        requireCredentials(pageId, accessToken, "Thiếu Page ID hoặc Page Access Token.");
        int boundedLimit = Math.max(1, Math.min(limit, MAX_PAGE_POSTS_LIMIT));
        JsonNode response = getGraph(
                pageId.trim() + "/posts?fields=id,message,story&limit=" + boundedLimit,
                accessToken.trim()
        );

        JsonNode data = response != null ? response.path("data") : null;
        if (data == null || !data.isArray()) {
            return Collections.emptyList();
        }

        List<GraphPagePost> posts = new ArrayList<>();
        for (JsonNode node : data) {
            String postId = textOrNull(node, "id");
            String body = textOrNull(node, "message");
            if (!isNonBlank(body)) {
                body = textOrNull(node, "story");
            }
            if (!isNonBlank(postId) || !isNonBlank(body)) {
                continue;
            }
            posts.add(new GraphPagePost(postId.trim(), extractPostTitle(body), body.trim()));
        }
        return posts;
    }

    @Override
    public List<GraphPostComment> fetchPostComments(String externalPostId, String accessToken, int limit) {
        requireCredentials(externalPostId, accessToken, "Thiếu Post ID hoặc Page Access Token.");
        int boundedLimit = Math.max(1, Math.min(limit, MAX_POST_COMMENTS_LIMIT));
        JsonNode response = getGraph(
                externalPostId.trim() + "/comments?fields=id,message,from,parent%7Bid%7D&limit=" + boundedLimit,
                accessToken.trim()
        );

        JsonNode data = response != null ? response.path("data") : null;
        if (data == null || !data.isArray()) {
            return Collections.emptyList();
        }

        List<GraphPostComment> comments = new ArrayList<>();
        for (JsonNode node : data) {
            String cmtId = textOrNull(node, "id");
            String message = textOrNull(node, "message");
            if (!isNonBlank(cmtId) || !isNonBlank(message)) {
                continue;
            }
            JsonNode fromNode = node.path("from");
            String authorId = textOrNull(fromNode, "id");
            String authorName = textOrNull(fromNode, "name");
            String parentId = textOrNull(node.path("parent"), "id");
            comments.add(new GraphPostComment(
                    cmtId.trim(),
                    isNonBlank(parentId) ? parentId.trim() : null,
                    isNonBlank(authorId) ? authorId.trim() : null,
                    isNonBlank(authorName) ? authorName.trim() : "Khách Facebook",
                    message.trim()
            ));
        }
        return comments;
    }

    private List<String> filterPublicImageUrls(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> valid = new ArrayList<>();
        for (String raw : imageUrls) {
            if (!isNonBlank(raw)) {
                continue;
            }
            String trimmed = raw.trim();
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if ((lower.startsWith("https://") || lower.startsWith("http://"))
                    && !lower.contains("localhost")
                    && !lower.contains("127.0.0.1")) {
                valid.add(trimmed);
                if (valid.size() >= MAX_ATTACHED_IMAGES) {
                    break;
                }
            }
        }
        return valid;
    }

    private String tryPublishSinglePhotoPost(String pageId, String accessToken, String caption, String imageUrl) {
        try {
            JsonNode response = postGraph(
                    pageId + "/photos",
                    accessToken,
                    Map.of("url", imageUrl, "caption", caption)
            );
            String postId = textOrNull(response, "post_id");
            if (!isNonBlank(postId)) {
                postId = textOrNull(response, "id");
            }
            return isNonBlank(postId) ? postId.trim() : null;
        } catch (Exception ex) {
            log.warn("Không đính kèm được ảnh đơn lên Facebook ({}), chuyển sang đăng bài chữ: {}", imageUrl, ex.getMessage());
            return null;
        }
    }

    private List<String> uploadUnpublishedPhotos(String pageId, String accessToken, List<String> imageUrls) {
        List<String> mediaIds = new ArrayList<>();
        for (String imageUrl : imageUrls) {
            try {
                JsonNode response = postGraph(
                        pageId + "/photos",
                        accessToken,
                        Map.of("url", imageUrl, "published", false)
                );
                String mediaId = textOrNull(response, "id");
                if (isNonBlank(mediaId)) {
                    mediaIds.add(mediaId.trim());
                }
            } catch (Exception ex) {
                log.warn("Bỏ qua ảnh không tải lên Facebook được ({}): {}", imageUrl, ex.getMessage());
            }
        }
        return mediaIds;
    }

    private String publishFeedWithAttachedMedia(String pageId, String accessToken, String message, List<String> mediaIds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        if (mediaIds != null && !mediaIds.isEmpty()) {
            List<Map<String, String>> attached = mediaIds.stream()
                    .map(id -> Map.of("media_fbid", id))
                    .toList();
            body.put("attached_media", attached);
        }

        JsonNode response = postGraph(pageId + "/feed", accessToken, body);
        String postId = textOrNull(response, "id");
        if (!isNonBlank(postId)) {
            throw new IllegalStateException("Facebook Graph API không trả về ID bài viết mới.");
        }
        return postId.trim();
    }

    private JsonNode getGraph(String path, String accessToken) {
        try {
            return webClientBuilder.build()
                    .get()
                    .uri(URI.create(buildEndpoint(path)))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(requestTimeout());
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    private JsonNode postGraph(String path, String accessToken, Object body) {
        try {
            return webClientBuilder.build()
                    .post()
                    .uri(URI.create(buildEndpoint(path)))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(JsonNode.class)
                    .block(requestTimeout());
        } catch (WebClientResponseException ex) {
            throw new IllegalStateException(formatGraphError(ex), ex);
        } catch (Exception ex) {
            throw new IllegalStateException(ex.getMessage(), ex);
        }
    }

    private Duration requestTimeout() {
        return Duration.ofMillis(Math.max(timeoutMs, MIN_TIMEOUT_MS));
    }

    private String buildEndpoint(String path) {
        String baseUrl = graphApiUrl.endsWith("/")
                ? graphApiUrl.substring(0, graphApiUrl.length() - 1)
                : graphApiUrl;
        String cleanPath = path.startsWith("/") ? path.substring(1) : path;
        return baseUrl + "/" + cleanPath;
    }

    private String formatGraphError(WebClientResponseException ex) {
        try {
            JsonNode err = objectMapper.readTree(ex.getResponseBodyAsString()).path("error");
            int code = err.path("code").asInt(-1);
            String msg = err.path("message").asText("");
            String userMsg = err.path("error_user_msg").asText("");

            if (code == GRAPH_ERR_INVALID_TOKEN) {
                if (msg.toLowerCase(Locale.ROOT).contains("page access token")
                        || userMsg.toLowerCase(Locale.ROOT).contains("trang")) {
                    return "Token vừa nhập là Mã truy cập cá nhân (User Token). Vui lòng chọn đúng Fanpage trong Graph API Explorer để lấy Page Access Token.";
                }
                return "Page Access Token Facebook không hợp lệ hoặc đã hết hạn. Vui lòng cấp lại Token mới trong cấu hình kênh.";
            }
            if (code == GRAPH_ERR_PERMISSION_DENIED || code == GRAPH_ERR_APP_PERMISSION_DENIED) {
                return "Page Access Token chưa đủ quyền Facebook. Vui lòng cấp đủ quyền: pages_show_list, pages_read_engagement, pages_read_user_content, pages_manage_posts, pages_manage_engagement.";
            }
            if (code == GRAPH_ERR_INVALID_PARAM) {
                return "Mã Fanpage (Page ID) hoặc mã bài viết không hợp lệ trên Facebook. Vui lòng kiểm tra lại cấu hình kênh.";
            }
            if (code == GRAPH_ERR_RATE_LIMIT_APP || code == GRAPH_ERR_RATE_LIMIT_USER || code == GRAPH_ERR_RATE_LIMIT_PAGE) {
                return "Facebook đang tạm giới hạn tần suất đồng bộ. Vui lòng thử lại sau vài phút.";
            }
            if (isNonBlank(userMsg)) {
                return userMsg;
            }
            if (code > 0) {
                return "Không thể kết nối Facebook (mã lỗi " + code + "). Vui lòng kiểm tra lại Page ID và Page Access Token.";
            }
        } catch (Exception ignored) {
            // Fall back to generic friendly Vietnamese message
        }
        return "Không thể kết nối tới Facebook Graph API (HTTP " + ex.getStatusCode().value()
                + "). Vui lòng kiểm tra lại Page ID và Page Access Token.";
    }

    private String resolveActivePageAccessToken() {
        List<ChannelConfig> enabledChannels = channelConfigRepository.findByWebhookEnabledTrue();
        for (ChannelConfig channel : enabledChannels) {
            if ((channel.getPlatform() == PostPlatform.FACEBOOK || channel.getPlatform() == PostPlatform.MULTI_CHANNEL)
                    && isNonBlank(channel.getAccessToken())) {
                return channel.getAccessToken().trim();
            }
        }
        return isNonBlank(configuredPageAccessToken) ? configuredPageAccessToken.trim() : null;
    }

    private static void requireCredentials(String id, String accessToken, String errorMessage) {
        if (!isNonBlank(id) || !isNonBlank(accessToken)) {
            throw new IllegalStateException(errorMessage);
        }
    }

    private static String extractPostTitle(String body) {
        String firstLine = body.trim().split("\\R")[0].trim();
        return firstLine.length() > MAX_POST_TITLE_LENGTH
                ? firstLine.substring(0, MAX_POST_TITLE_LENGTH)
                : firstLine;
    }

    private static String textOrNull(JsonNode node, String field) {
        return node != null ? node.path(field).asText(null) : null;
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
