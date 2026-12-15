package com.example.voie.service;

import com.example.voie.entity.ChannelConfig;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.response.ChannelSyncResponse;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.impl.ChannelConfigServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChannelConfigSyncUnitTest {

    @Mock
    private ChannelConfigRepository channelConfigRepository;
    @Mock
    private FacebookGraphService facebookGraphService;
    @Mock
    private SalePostRepository salePostRepository;
    @Mock
    private PostCommentRepository postCommentRepository;
    @Mock
    private SalePostService salePostService;

    @InjectMocks
    private ChannelConfigServiceImpl channelConfigService;

    @Test
    void syncChannelFromFacebookImportsNewPostsAndDeduplicatesComments() {
        ChannelConfig channel = ChannelConfig.builder()
                .id("ch-01")
                .platform(PostPlatform.FACEBOOK)
                .pageId("page_123")
                .pageName("VOIE Official")
                .accessToken("EAAG_REAL_TOKEN_1234")
                .webhookEnabled(true)
                .status("CONNECTED")
                .build();

        when(channelConfigRepository.findById("ch-01")).thenReturn(Optional.of(channel));
        when(channelConfigRepository.save(any(ChannelConfig.class))).thenAnswer(inv -> inv.getArgument(0));
        when(facebookGraphService.fetchPagePosts("page_123", "EAAG_REAL_TOKEN_1234", 10)).thenReturn(List.of(
                new FacebookGraphService.GraphPagePost("page_123_post_1", "Áo thun cotton", "Áo thun cotton 159k")
        ));
        when(salePostRepository.findByExternalPostIdWithProduct("page_123_post_1")).thenReturn(Optional.empty());
        when(salePostRepository.existsByPostCode(any())).thenReturn(false);
        when(salePostRepository.save(any(SalePost.class))).thenAnswer(inv -> {
            SalePost sp = inv.getArgument(0);
            sp.setId("sp-01");
            return sp;
        });

        when(facebookGraphService.fetchPostComments("page_123_post_1", "EAAG_REAL_TOKEN_1234", 25)).thenReturn(List.of(
                new FacebookGraphService.GraphPostComment("cmt-new", "page_123_post_1", "cust-1", "Lan", "Lấy 1 áo đen L 0912345678"),
                new FacebookGraphService.GraphPostComment("cmt-own", "page_123_post_1", "page_123", "VOIE Official", "Shop cảm ơn"),
                new FacebookGraphService.GraphPostComment("cmt-dup", "page_123_post_1", "cust-2", "Minh", "Giá bn?")
        ));

        when(facebookGraphService.isOwnPageAuthor("cust-1")).thenReturn(false);
        when(facebookGraphService.isOwnPageAuthor("page_123")).thenReturn(true);
        when(facebookGraphService.isOwnPageAuthor("cust-2")).thenReturn(false);

        when(postCommentRepository.existsByExternalCommentId("cmt-new")).thenReturn(false);
        when(postCommentRepository.existsByExternalCommentId("cmt-dup")).thenReturn(true);
        when(salePostService.processIncomingComment(
                any(SalePost.class), isNull(), eq("cmt-new"), eq(PostPlatform.FACEBOOK),
                eq("Lan"), eq("cust-1"), eq("Lấy 1 áo đen L 0912345678"), eq(true), isNull()
        )).thenReturn(PostCommentResponse.builder().id("pc-1").build());

        ChannelSyncResponse result = channelConfigService.syncChannelFromFacebook("ch-01");

        assertEquals(1, result.getSyncedPosts());
        assertEquals(1, result.getSyncedComments());
        assertEquals(2, result.getSkippedComments());
        assertNotNull(result.getSyncedAt());
        verify(salePostService, times(1)).processIncomingComment(
                any(SalePost.class), isNull(), eq("cmt-new"), eq(PostPlatform.FACEBOOK),
                eq("Lan"), eq("cust-1"), eq("Lấy 1 áo đen L 0912345678"), anyBoolean(), isNull()
        );
    }
}
