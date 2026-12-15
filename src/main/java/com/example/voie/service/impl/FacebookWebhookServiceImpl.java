package com.example.voie.service.impl;

import com.example.voie.entity.PostComment;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.response.FacebookWebhookProcessResponse;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.FacebookGraphService;
import com.example.voie.service.FacebookWebhookService;
import com.example.voie.service.SalePostService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookWebhookServiceImpl implements FacebookWebhookService {

    private final FacebookGraphService facebookGraphService;
    private final SalePostRepository salePostRepository;
    private final PostCommentRepository postCommentRepository;
    private final ChannelConfigRepository channelConfigRepository;
    private final SalePostService salePostService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public String verifyWebhook(String mode, String verifyToken, String challenge) {
        return facebookGraphService.verifyWebhookChallenge(mode, verifyToken, challenge);
    }

    @Override
    @Transactional
    public FacebookWebhookProcessResponse handleWebhookEvent(String signatureHeader, String rawPayload) {
        facebookGraphService.verifyWebhookSignature(signatureHeader, rawPayload);

        JsonNode root;
        try {
            root = objectMapper.readTree(rawPayload != null ? rawPayload : "");
        } catch (Exception ex) {
            throw new BadRequestException(ErrorCode.COM_003);
        }
        if (root == null || root.isNull() || root.isMissingNode()) {
            throw new BadRequestException(ErrorCode.COM_003);
        }

        int receivedEvents = 0;
        int processedComments = 0;
        int skippedEvents = 0;
        List<PostCommentResponse> processedResponses = new ArrayList<>();

        String objectType = textOrNull(root, "object");
        if (objectType != null && !"page".equalsIgnoreCase(objectType)) {
            return FacebookWebhookProcessResponse.builder()
                    .receivedEvents(0)
                    .processedComments(0)
                    .skippedEvents(0)
                    .comments(List.of())
                    .build();
        }

        JsonNode entries = root.path("entry");
        if (!entries.isArray()) {
            return FacebookWebhookProcessResponse.builder()
                    .receivedEvents(0)
                    .processedComments(0)
                    .skippedEvents(0)
                    .comments(List.of())
                    .build();
        }

        for (JsonNode entry : entries) {
            String entryPageId = textOrNull(entry, "id");
            JsonNode changes = entry.path("changes");
            if (!changes.isArray()) {
                continue;
            }

            int entryProcessed = 0;
            for (JsonNode change : changes) {
                receivedEvents++;
                String field = change.path("field").asText("");
                JsonNode value = change.path("value");
                String item = textOrNull(value, "item");
                String verb = textOrNull(value, "verb");

                if (!"feed".equalsIgnoreCase(field)
                        || !"comment".equalsIgnoreCase(item)
                        || (verb != null && !"add".equalsIgnoreCase(verb))) {
                    skippedEvents++;
                    continue;
                }

                String externalCommentId = textOrNull(value, "comment_id");
                String externalPostId = firstNonBlank(textOrNull(value, "post_id"), textOrNull(value, "parent_id"));
                String rawParentId = textOrNull(value, "parent_id");
                String commentText = textOrNull(value, "message");
                JsonNode fromNode = value.path("from");
                String authorExternalId = textOrNull(fromNode, "id");
                String authorName = firstNonBlank(textOrNull(fromNode, "name"), "Khách Facebook");

                if (externalCommentId == null || commentText == null || externalPostId == null) {
                    skippedEvents++;
                    continue;
                }
                if (facebookGraphService.isOwnPageAuthor(authorExternalId)) {
                    skippedEvents++;
                    continue;
                }
                // BR-10.3: Strict idempotency against duplicate webhook retries
                if (postCommentRepository.existsByExternalCommentId(externalCommentId)) {
                    skippedEvents++;
                    continue;
                }

                Optional<SalePost> postOpt = salePostRepository.findByExternalPostIdWithProduct(externalPostId);
                SalePost post = postOpt.orElseGet(() -> tryAutoCreatePost(externalPostId));
                if (post == null || post.getStatus() != PostStatus.PUBLISHED) {
                    skippedEvents++;
                    continue;
                }

                String internalParentId = resolveParentCommentId(post, externalPostId, rawParentId);

                PostCommentResponse response = salePostService.processIncomingComment(
                        post,
                        internalParentId,
                        externalCommentId,
                        PostPlatform.FACEBOOK,
                        authorName,
                        authorExternalId,
                        commentText,
                        true,
                        null
                );
                processedComments++;
                entryProcessed++;
                processedResponses.add(response);
            }

            if (entryProcessed > 0 && entryPageId != null) {
                channelConfigRepository.findByPageId(entryPageId).ifPresent(channel -> {
                    channel.setLastSyncAt(LocalDateTime.now());
                    channelConfigRepository.save(channel);
                });
            }
        }

        return FacebookWebhookProcessResponse.builder()
                .receivedEvents(receivedEvents)
                .processedComments(processedComments)
                .skippedEvents(skippedEvents)
                .comments(processedResponses)
                .build();
    }

    private SalePost tryAutoCreatePost(String externalPostId) {
        if (!facebookGraphService.isAutoCreateUnknownPost() || externalPostId == null) {
            return null;
        }
        String suffix = externalPostId.replaceAll("[^A-Za-z0-9]", "");
        if (suffix.length() > 10) {
            suffix = suffix.substring(suffix.length() - 10);
        }
        String postCode = ("FB-" + (suffix.isEmpty() ? Long.toHexString(System.nanoTime()) : suffix))
                .toUpperCase(Locale.ROOT);
        if (postCode.length() > 32) {
            postCode = postCode.substring(0, 32);
        }
        while (salePostRepository.existsByPostCode(postCode)) {
            postCode = "FB-" + Long.toHexString(System.nanoTime()).toUpperCase(Locale.ROOT);
            if (postCode.length() > 32) {
                postCode = postCode.substring(0, 32);
            }
        }
        SalePost created = SalePost.builder()
                .postCode(postCode)
                .externalPostId(externalPostId)
                .platform(PostPlatform.FACEBOOK)
                .title("Bài đăng Facebook " + externalPostId)
                .content("Đồng bộ tự động từ Facebook Webhook (" + externalPostId + ")")
                .autoReplyEnabled(true)
                .autoCreateOrderEnabled(true)
                .status(PostStatus.PUBLISHED)
                .build();
        return salePostRepository.save(created);
    }

    private String resolveParentCommentId(SalePost post, String externalPostId, String rawParentId) {
        if (rawParentId == null || rawParentId.equals(externalPostId)) {
            return null;
        }
        Optional<PostComment> parentOpt = postCommentRepository.findByExternalCommentId(rawParentId);
        if (parentOpt.isPresent() && parentOpt.get().getSalePost() != null
                && parentOpt.get().getSalePost().getId().equals(post.getId())) {
            return parentOpt.get().getId();
        }
        return null;
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode child = node.path(field);
        if (child.isMissingNode() || child.isNull()) {
            return null;
        }
        String val = child.asText();
        return val == null || val.isBlank() ? null : val.trim();
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a.trim() : (b != null && !b.isBlank() ? b.trim() : null);
    }
}
