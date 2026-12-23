package com.example.voie.service.impl;

import com.example.voie.entity.ChannelConfig;
import com.example.voie.entity.PostComment;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.request.UpsertChannelConfigRequest;
import com.example.voie.entity.dto.response.ChannelConfigResponse;
import com.example.voie.entity.dto.response.ChannelSyncResponse;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.exception.NotFoundException;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.ChannelConfigService;
import com.example.voie.service.FacebookGraphService;
import com.example.voie.service.SalePostService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ChannelConfigServiceImpl implements ChannelConfigService {

    private static final int DEFAULT_SYNC_POST_LIMIT = 10;
    private static final int DEFAULT_SYNC_COMMENT_LIMIT = 25;
    private static final int MAX_POST_CODE_LENGTH = 32;

    private final ChannelConfigRepository channelConfigRepository;
    private final FacebookGraphService facebookGraphService;
    private final SalePostRepository salePostRepository;
    private final PostCommentRepository postCommentRepository;
    private final SalePostService salePostService;

    @Override
    @Transactional(readOnly = true)
    public List<ChannelConfigResponse> getAllChannels() {
        return channelConfigRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ChannelConfigResponse upsertChannel(UpsertChannelConfigRequest request) {
        String cleanPageId = request.getPageId().trim();
        ChannelConfig entity = channelConfigRepository.findByPageId(cleanPageId)
                .orElseGet(ChannelConfig::new);

        entity.setPlatform(request.getPlatform());
        entity.setPageId(cleanPageId);
        entity.setPageName(request.getPageName().trim());

        String incomingToken = request.getAccessToken();
        if (incomingToken != null && !incomingToken.isBlank() && !isMaskedTokenPlaceholder(incomingToken)) {
            entity.setAccessToken(incomingToken.trim());
        }

        if (request.getVerifyToken() != null && !request.getVerifyToken().isBlank()) {
            entity.setVerifyToken(request.getVerifyToken().trim());
        }

        entity.setWebhookEnabled(Boolean.TRUE.equals(request.getWebhookEnabled()));
        entity.setStatus(resolveChannelStatus(entity));

        return toResponse(channelConfigRepository.save(entity));
    }

    @Override
    @Transactional
    public ChannelConfigResponse toggleWebhook(String id, boolean enabled) {
        ChannelConfig entity = findChannelOrThrow(id);
        entity.setWebhookEnabled(enabled);
        entity.setStatus(resolveChannelStatus(entity));
        return toResponse(channelConfigRepository.save(entity));
    }

    @Override
    @Transactional
    public ChannelConfigResponse verifyChannelConnection(String id) {
        ChannelConfig channel = requireFacebookChannelWithToken(id, "kiểm tra kết nối");

        try {
            String verifiedPageName = facebookGraphService.verifyPageAccessToken(
                    channel.getPageId(),
                    channel.getAccessToken()
            );
            channel.setPageName(verifiedPageName);
            channel.setLastSyncAt(LocalDateTime.now());
            channel.setStatus(resolveChannelStatus(channel));
            return toResponse(channelConfigRepository.save(channel));
        } catch (Exception ex) {
            throw new BadRequestException(ex.getMessage(), ErrorCode.COM_002);
        }
    }

    @Override
    @Transactional
    public ChannelSyncResponse syncConnectedFacebookChannels() {
        List<ChannelConfig> targets = channelConfigRepository.findAllByOrderByUpdatedAtDesc().stream()
                .filter(ch -> ch.getPlatform() != PostPlatform.INTERNAL
                        && ch.getAccessToken() != null
                        && !ch.getAccessToken().isBlank())
                .toList();

        if (targets.isEmpty()) {
            throw new BadRequestException(
                    "Chưa có Fanpage Facebook nào cấu hình Page Access Token. Vui lòng vào Kết nối Kênh để thêm Fanpage.",
                    ErrorCode.COM_001
            );
        }

        int totalPosts = 0;
        int totalComments = 0;
        int totalSkipped = 0;
        LocalDateTime latestSync = LocalDateTime.now();

        for (ChannelConfig ch : targets) {
            ChannelSyncResponse single = syncChannelFromFacebook(ch.getId());
            totalPosts += single.getSyncedPosts();
            totalComments += single.getSyncedComments();
            totalSkipped += single.getSkippedComments();
            if (single.getSyncedAt() != null) {
                latestSync = single.getSyncedAt();
            }
        }

        ChannelConfig primary = targets.get(0);
        return ChannelSyncResponse.builder()
                .channelId(primary.getId())
                .pageId(primary.getPageId())
                .pageName(targets.size() == 1 ? primary.getPageName() : targets.size() + " Fanpage")
                .syncedPosts(totalPosts)
                .syncedComments(totalComments)
                .skippedComments(totalSkipped)
                .syncedAt(latestSync)
                .message("Đã đồng bộ " + totalPosts + " bài viết mới và " + totalComments
                        + " bình luận từ " + targets.size() + " Fanpage Facebook.")
                .build();
    }

    @Override
    @Transactional
    public void deleteChannel(String id) {
        channelConfigRepository.delete(findChannelOrThrow(id));
    }

    @Override
    @Transactional
    public ChannelSyncResponse syncChannelFromFacebook(String id) {
        ChannelConfig channel = requireFacebookChannelWithToken(id, "đồng bộ Facebook");

        List<FacebookGraphService.GraphPagePost> fbPosts;
        try {
            fbPosts = facebookGraphService.fetchPagePosts(
                    channel.getPageId(),
                    channel.getAccessToken(),
                    DEFAULT_SYNC_POST_LIMIT
            );
        } catch (Exception ex) {
            throw new BadRequestException(ex.getMessage(), ErrorCode.COM_002);
        }

        int syncedPosts = 0;
        int syncedComments = 0;
        int skippedComments = 0;

        for (FacebookGraphService.GraphPagePost fbPost : fbPosts) {
            PostSyncResult postResult = findOrCreateSyncedPost(fbPost);
            if (postResult.created()) {
                syncedPosts++;
            }
            if (postResult.post().getStatus() != PostStatus.PUBLISHED) {
                continue;
            }

            CommentSyncCounts counts = syncCommentsForPost(channel, postResult.post(), fbPost.externalPostId());
            syncedComments += counts.synced();
            skippedComments += counts.skipped();
        }

        LocalDateTime now = LocalDateTime.now();
        channel.setLastSyncAt(now);
        channel.setStatus(resolveChannelStatus(channel));
        channelConfigRepository.save(channel);

        return ChannelSyncResponse.builder()
                .channelId(channel.getId())
                .pageId(channel.getPageId())
                .pageName(channel.getPageName())
                .syncedPosts(syncedPosts)
                .syncedComments(syncedComments)
                .skippedComments(skippedComments)
                .syncedAt(now)
                .message("Đã đồng bộ " + syncedPosts + " bài viết mới và " + syncedComments + " bình luận từ Facebook.")
                .build();
    }

    private ChannelConfig findChannelOrThrow(String id) {
        return channelConfigRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cấu hình kênh bán", ErrorCode.COM_004));
    }

    private ChannelConfig requireFacebookChannelWithToken(String id, String actionLabel) {
        ChannelConfig channel = findChannelOrThrow(id);
        if (channel.getPlatform() == PostPlatform.INTERNAL) {
            throw new BadRequestException("Kênh nội bộ không hỗ trợ " + actionLabel + " qua Facebook.", ErrorCode.COM_001);
        }
        if (channel.getAccessToken() == null || channel.getAccessToken().isBlank()) {
            throw new BadRequestException("Vui lòng nhập Page Access Token trước khi " + actionLabel + ".", ErrorCode.COM_001);
        }
        return channel;
    }

    private PostSyncResult findOrCreateSyncedPost(FacebookGraphService.GraphPagePost fbPost) {
        SalePost existing = salePostRepository.findByExternalPostIdWithProduct(fbPost.externalPostId())
                .orElse(null);
        if (existing != null) {
            return new PostSyncResult(existing, false);
        }
        SalePost created = salePostRepository.save(SalePost.builder()
                .postCode(generateFbPostCode(fbPost.externalPostId()))
                .externalPostId(fbPost.externalPostId())
                .platform(PostPlatform.FACEBOOK)
                .title(fbPost.title())
                .content(fbPost.content())
                .autoReplyEnabled(true)
                .autoCreateOrderEnabled(true)
                .status(PostStatus.PUBLISHED)
                .build());
        return new PostSyncResult(created, true);
    }

    private CommentSyncCounts syncCommentsForPost(ChannelConfig channel, SalePost post, String externalPostId) {
        List<FacebookGraphService.GraphPostComment> fbComments;
        try {
            fbComments = facebookGraphService.fetchPostComments(
                    externalPostId,
                    channel.getAccessToken(),
                    DEFAULT_SYNC_COMMENT_LIMIT
            );
        } catch (Exception ex) {
            throw new BadRequestException(ex.getMessage(), ErrorCode.COM_002);
        }

        int synced = 0;
        int skipped = 0;
        for (FacebookGraphService.GraphPostComment fbCmt : fbComments) {
            if (isSkippableComment(channel, fbCmt)) {
                skipped++;
                continue;
            }

            String internalParentId = resolveInternalParentCommentId(post, externalPostId, fbCmt.parentExternalId());
            salePostService.processIncomingComment(
                    post,
                    internalParentId,
                    fbCmt.externalCommentId(),
                    PostPlatform.FACEBOOK,
                    fbCmt.authorName(),
                    fbCmt.authorExternalId(),
                    fbCmt.message(),
                    true,
                    null
            );
            synced++;
        }
        return new CommentSyncCounts(synced, skipped);
    }

    private boolean isSkippableComment(ChannelConfig channel, FacebookGraphService.GraphPostComment fbCmt) {
        return facebookGraphService.isOwnPageAuthor(fbCmt.authorExternalId())
                || channel.getPageId().equals(fbCmt.authorExternalId())
                || postCommentRepository.existsByExternalCommentId(fbCmt.externalCommentId());
    }

    private String resolveInternalParentCommentId(SalePost post, String externalPostId, String parentExternalId) {
        if (parentExternalId == null || parentExternalId.equals(externalPostId)) {
            return null;
        }
        PostComment parent = postCommentRepository.findByExternalCommentId(parentExternalId).orElse(null);
        if (parent != null && parent.getSalePost() != null && parent.getSalePost().getId().equals(post.getId())) {
            return parent.getId();
        }
        return null;
    }

    private String generateFbPostCode(String externalPostId) {
        String clean = externalPostId.replaceAll("[^A-Za-z0-9]", "");
        String suffix = clean.length() > 8 ? clean.substring(clean.length() - 8) : clean;
        String candidate = ("FB-" + (suffix.isEmpty() ? Long.toHexString(System.nanoTime()) : suffix))
                .toUpperCase(Locale.ROOT);
        while (salePostRepository.existsByPostCode(candidate)) {
            candidate = ("FB-" + Long.toHexString(System.nanoTime())).toUpperCase(Locale.ROOT);
            if (candidate.length() > MAX_POST_CODE_LENGTH) {
                candidate = candidate.substring(0, MAX_POST_CODE_LENGTH);
            }
        }
        return candidate;
    }

    private ChannelConfigResponse toResponse(ChannelConfig entity) {
        String rawToken = entity.getAccessToken();
        return ChannelConfigResponse.builder()
                .id(entity.getId())
                .platform(entity.getPlatform())
                .pageId(entity.getPageId())
                .pageName(entity.getPageName())
                .accessToken(maskAccessToken(rawToken))
                .hasAccessToken(rawToken != null && !rawToken.isBlank())
                .verifyToken(entity.getVerifyToken())
                .webhookEnabled(Boolean.TRUE.equals(entity.getWebhookEnabled()))
                .status(entity.getStatus())
                .lastSyncAt(entity.getLastSyncAt())
                .build();
    }

    static String maskAccessToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }
        String trimmed = rawToken.trim();
        if (trimmed.length() <= 8) {
            return "****";
        }
        return trimmed.substring(0, 4) + "...****" + trimmed.substring(trimmed.length() - 4);
    }

    private boolean isMaskedTokenPlaceholder(String token) {
        return token.contains("****");
    }

    private String resolveChannelStatus(ChannelConfig entity) {
        boolean hasToken = entity.getAccessToken() != null && !entity.getAccessToken().isBlank();
        boolean webhookOn = Boolean.TRUE.equals(entity.getWebhookEnabled());
        if (webhookOn && hasToken) {
            return "CONNECTED";
        }
        if (webhookOn || hasToken) {
            return "CONFIGURED";
        }
        return "DISCONNECTED";
    }

    private record PostSyncResult(SalePost post, boolean created) {
    }

    private record CommentSyncCounts(int synced, int skipped) {
    }
}
