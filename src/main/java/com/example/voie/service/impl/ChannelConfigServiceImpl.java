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

        ChannelConfig saved = channelConfigRepository.save(entity);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public ChannelConfigResponse toggleWebhook(String id, boolean enabled) {
        ChannelConfig entity = channelConfigRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cấu hình kênh bán", ErrorCode.COM_004));
        entity.setWebhookEnabled(enabled);
        entity.setStatus(resolveChannelStatus(entity));
        ChannelConfig saved = channelConfigRepository.save(entity);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public ChannelConfigResponse verifyChannelConnection(String id) {
        ChannelConfig channel = channelConfigRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cấu hình kênh bán", ErrorCode.COM_004));

        if (channel.getPlatform() == PostPlatform.INTERNAL) {
            throw new BadRequestException("Kênh nội bộ không kết nối qua Facebook Graph API.", ErrorCode.COM_001);
        }
        if (channel.getAccessToken() == null || channel.getAccessToken().isBlank()) {
            throw new BadRequestException("Vui lòng nhập Page Access Token trước khi kiểm tra kết nối.", ErrorCode.COM_001);
        }

        try {
            String verifiedPageName = facebookGraphService.verifyPageAccessToken(
                    channel.getPageId(),
                    channel.getAccessToken()
            );
            channel.setPageName(verifiedPageName);
            channel.setLastSyncAt(LocalDateTime.now());
            channel.setStatus(resolveChannelStatus(channel));
            ChannelConfig saved = channelConfigRepository.save(channel);
            return toResponse(saved);
        } catch (Exception ex) {
            throw new BadRequestException("Xác thực Fanpage Facebook thất bại: " + ex.getMessage(), ErrorCode.COM_002);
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
        ChannelConfig channel = channelConfigRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cấu hình kênh bán", ErrorCode.COM_004));
        channelConfigRepository.delete(channel);
    }

    @Override
    @Transactional
    public ChannelSyncResponse syncChannelFromFacebook(String id) {
        ChannelConfig channel = channelConfigRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cấu hình kênh bán", ErrorCode.COM_004));

        if (channel.getPlatform() == PostPlatform.INTERNAL) {
            throw new BadRequestException("Kênh nội bộ không đồng bộ với Facebook Graph API.", ErrorCode.COM_001);
        }
        if (channel.getAccessToken() == null || channel.getAccessToken().isBlank()) {
            throw new BadRequestException("Vui lòng nhập Page Access Token trước khi đồng bộ Facebook.", ErrorCode.COM_001);
        }

        List<FacebookGraphService.GraphPagePost> fbPosts;
        try {
            fbPosts = facebookGraphService.fetchPagePosts(channel.getPageId(), channel.getAccessToken(), 10);
        } catch (Exception ex) {
            throw new BadRequestException("Không kết nối được Facebook Graph API: " + ex.getMessage(), ErrorCode.COM_002);
        }

        int syncedPosts = 0;
        int syncedComments = 0;
        int skippedComments = 0;

        for (FacebookGraphService.GraphPagePost fbPost : fbPosts) {
            SalePost post = salePostRepository.findByExternalPostIdWithProduct(fbPost.externalPostId())
                    .orElse(null);
            if (post == null) {
                post = SalePost.builder()
                        .postCode(generateFbPostCode(fbPost.externalPostId()))
                        .externalPostId(fbPost.externalPostId())
                        .platform(PostPlatform.FACEBOOK)
                        .title(fbPost.title())
                        .content(fbPost.content())
                        .autoReplyEnabled(true)
                        .autoCreateOrderEnabled(true)
                        .status(PostStatus.PUBLISHED)
                        .build();
                post = salePostRepository.save(post);
                syncedPosts++;
            }

            if (post.getStatus() != PostStatus.PUBLISHED) {
                continue;
            }

            List<FacebookGraphService.GraphPostComment> fbComments =
                    facebookGraphService.fetchPostComments(fbPost.externalPostId(), channel.getAccessToken(), 25);

            for (FacebookGraphService.GraphPostComment fbCmt : fbComments) {
                if (facebookGraphService.isOwnPageAuthor(fbCmt.authorExternalId())
                        || channel.getPageId().equals(fbCmt.authorExternalId())
                        || postCommentRepository.existsByExternalCommentId(fbCmt.externalCommentId())) {
                    skippedComments++;
                    continue;
                }

                String internalParentId = null;
                if (fbCmt.parentExternalId() != null && !fbCmt.parentExternalId().equals(fbPost.externalPostId())) {
                    PostComment parent = postCommentRepository.findByExternalCommentId(fbCmt.parentExternalId())
                            .orElse(null);
                    if (parent != null && parent.getSalePost() != null
                            && parent.getSalePost().getId().equals(post.getId())) {
                        internalParentId = parent.getId();
                    }
                }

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
                syncedComments++;
            }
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

    private String generateFbPostCode(String externalPostId) {
        String clean = externalPostId.replaceAll("[^A-Za-z0-9]", "");
        String suffix = clean.length() > 8 ? clean.substring(clean.length() - 8) : clean;
        String candidate = ("FB-" + (suffix.isEmpty() ? Long.toHexString(System.nanoTime()) : suffix))
                .toUpperCase(Locale.ROOT);
        while (salePostRepository.existsByPostCode(candidate)) {
            candidate = ("FB-" + Long.toHexString(System.nanoTime())).toUpperCase(Locale.ROOT);
            if (candidate.length() > 32) {
                candidate = candidate.substring(0, 32);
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
}
