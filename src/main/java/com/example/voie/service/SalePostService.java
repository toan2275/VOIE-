package com.example.voie.service;

import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.request.ApproveCommentReplyRequest;
import com.example.voie.entity.dto.request.CreatePostCommentRequest;
import com.example.voie.entity.dto.request.CreateSalePostRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.OpenShopInboxRequest;
import com.example.voie.entity.dto.request.RegenerateCommentReplyRequest;
import com.example.voie.entity.dto.request.SendShopInboxMessageRequest;
import com.example.voie.entity.dto.request.UpdateSalePostRequest;
import com.example.voie.entity.dto.response.ChannelStatusSummaryResponse;
import com.example.voie.entity.dto.response.ConversationSessionResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.dto.response.PublicPostCommentResponse;
import com.example.voie.entity.dto.response.SalePostResponse;
import com.example.voie.entity.dto.response.ShopInboxSessionResponse;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import org.springframework.data.domain.Pageable;

public interface SalePostService {

        SalePostResponse createPost(CreateSalePostRequest request);

        SalePostResponse updatePost(String id, UpdateSalePostRequest request);

        void deletePost(String id);

        PageResponse<SalePostResponse> getPosts(PostStatus status, PostPlatform platform, Pageable pageable);

        PageResponse<SalePostResponse> getPosts(
                        PostStatus status,
                        PostPlatform platform,
                        String queueFilter,
                        Pageable pageable);

        ChannelStatusSummaryResponse getChannelStatusSummary();

        SalePostResponse getPostById(String id);

        PageResponse<PostCommentResponse> getCommentsByPostId(
                        String postId,
                        CommentReplyStatus replyStatus,
                        CommentIntent intent,
                        Pageable pageable);

        PageResponse<PublicPostCommentResponse> getPublicCommentsByPostId(String postId, Pageable pageable);

        PostCommentResponse createCustomerComment(String postId, CreatePostCommentRequest request);

        PostCommentResponse processIncomingComment(
                        SalePost post,
                        String parentCommentId,
                        String externalCommentId,
                        PostPlatform platform,
                        String authorName,
                        String authorExternalId,
                        String commentText,
                        boolean useLlm,
                        LlmOptionsRequest llmOptions);

        PostCommentResponse approveAndSendReply(
                        String postId,
                        String commentId,
                        ApproveCommentReplyRequest request);

        PostCommentResponse regenerateReply(
                        String postId,
                        String commentId,
                        RegenerateCommentReplyRequest request);

        PostCommentResponse createDraftOrderFromComment(String postId, String commentId);

        ConversationSessionResponse escalateCommentToInbox(String postId, String commentId);

        ShopInboxSessionResponse openOrGetCommentShopInbox(String postId, String commentId);

        ShopInboxSessionResponse sendCommentShopInboxMessage(
                        String postId,
                        String commentId,
                        SendShopInboxMessageRequest request);

        ShopInboxSessionResponse openOrGetDirectShopInbox(String postId, OpenShopInboxRequest request);

        ShopInboxSessionResponse getDirectShopInbox(String postId, String threadToken);

        ShopInboxSessionResponse sendDirectShopInboxMessage(String postId, SendShopInboxMessageRequest request);
}
