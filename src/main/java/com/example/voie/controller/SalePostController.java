package com.example.voie.controller;

import com.example.voie.entity.dto.request.ApproveCommentReplyRequest;
import com.example.voie.entity.dto.request.CreatePostCommentRequest;
import com.example.voie.entity.dto.request.CreateSalePostRequest;
import com.example.voie.entity.dto.request.OpenShopInboxRequest;
import com.example.voie.entity.dto.request.RegenerateCommentReplyRequest;
import com.example.voie.entity.dto.request.SendShopInboxMessageRequest;
import com.example.voie.entity.dto.request.UpdateSalePostRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.ChannelStatusSummaryResponse;
import com.example.voie.entity.dto.response.ChannelSyncResponse;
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
import com.example.voie.entity.enums.RateLimitType;
import com.example.voie.service.ChannelConfigService;
import com.example.voie.service.SalePostService;
import com.example.voie.utils.annotation.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
@Tag(name = "Sale Posts & AI Comments", description = "Shirt sale posts, customer comments & automatic AI replies")
public class SalePostController {

    private final SalePostService salePostService;
    private final ChannelConfigService channelConfigService;

    @GetMapping
    @Operation(summary = "List shirt sale posts with optional status, platform and queue filter")
    @RateLimit(key = "posts-read", limit = 100, duration = 60, type = RateLimitType.IP)
    public ResponseEntity<BaseResponse<PageResponse<SalePostResponse>>> getPosts(
            @RequestParam(required = false) PostStatus status,
            @RequestParam(required = false) PostPlatform platform,
            @RequestParam(required = false) String queue,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(BaseResponse.success(salePostService.getPosts(status, platform, queue, pageable)));
    }

    @GetMapping("/channel-status")
    @PreAuthorize("hasAuthority('PERM_POST_READ')")
    @Operation(summary = "Check whether any social Fanpage channel is connected for sale posts header status")
    public ResponseEntity<BaseResponse<ChannelStatusSummaryResponse>> getChannelStatusSummary() {
        return ResponseEntity.ok(BaseResponse.success(salePostService.getChannelStatusSummary()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a shirt sale post by ID")
    @RateLimit(key = "posts-read", limit = 100, duration = 60, type = RateLimitType.IP)
    public ResponseEntity<BaseResponse<SalePostResponse>> getPostById(@PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.success(salePostService.getPostById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_POST_WRITE')")
    @RateLimit(key = "posts-write", limit = 30, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Create a new shirt sale post")
    public ResponseEntity<BaseResponse<SalePostResponse>> createPost(
            @Valid @RequestBody CreateSalePostRequest request) {
        SalePostResponse created = salePostService.createPost(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success(created, "Tạo bài đăng bán áo thành công"));
    }

    @PostMapping("/sync-facebook")
    @PreAuthorize("hasAuthority('PERM_POST_WRITE') or hasAuthority('PERM_ADMIN_MANAGE')")
    @RateLimit(key = "posts-write", limit = 15, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Sync recent posts and comments from all connected Facebook Pages")
    public ResponseEntity<BaseResponse<ChannelSyncResponse>> syncFromFacebook() {
        ChannelSyncResponse result = channelConfigService.syncConnectedFacebookChannels();
        return ResponseEntity.ok(BaseResponse.success(result, result.getMessage()));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_POST_WRITE')")
    @RateLimit(key = "posts-write", limit = 30, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Update a sale post or toggle auto-reply / auto-create-order settings")
    public ResponseEntity<BaseResponse<SalePostResponse>> updatePost(
            @PathVariable String id,
            @Valid @RequestBody UpdateSalePostRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.updatePost(id, request),
                "Cập nhật bài đăng thành công"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('PERM_POST_WRITE')")
    @RateLimit(key = "posts-write", limit = 30, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Delete a sale post and its comments")
    public ResponseEntity<BaseResponse<Void>> deletePost(@PathVariable String id) {
        salePostService.deletePost(id);
        return ResponseEntity.ok(BaseResponse.success(null, "Đã xóa bài đăng"));
    }

    @GetMapping("/{postId}/comments")
    @Operation(summary = "List comments and AI replies under a sale post")
    @RateLimit(key = "post-comments-read", limit = 100, duration = 60, type = RateLimitType.IP)
    public ResponseEntity<BaseResponse<PageResponse<PostCommentResponse>>> getComments(
            @PathVariable String postId,
            @RequestParam(name = "reply_status", required = false) CommentReplyStatus replyStatus,
            @RequestParam(required = false) CommentIntent intent,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.getCommentsByPostId(postId, replyStatus, intent, pageable)));
    }

    @GetMapping("/{postId}/public-comments")
    @Operation(summary = "List privacy-safe public comments and approved shop replies for the customer storefront")
    @RateLimit(key = "post-public-comments-read", limit = 120, duration = 60, type = RateLimitType.IP)
    public ResponseEntity<BaseResponse<PageResponse<PublicPostCommentResponse>>> getPublicComments(
            @PathVariable String postId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.getPublicCommentsByPostId(postId, pageable)));
    }

    @PostMapping("/{postId}/comments")
    @RateLimit(key = "post-comment-create", limit = 20, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Submit a customer comment under a shirt post and trigger AI auto-reply & optional draft order")
    public ResponseEntity<BaseResponse<PostCommentResponse>> createComment(
            @PathVariable String postId,
            @Valid @RequestBody CreatePostCommentRequest request) {
        PostCommentResponse created = salePostService.createCustomerComment(postId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success(created, "Đã tiếp nhận bình luận và xử lý phản hồi AI"));
    }

    @PostMapping("/{postId}/comments/{commentId}/approve-reply")
    @PreAuthorize("hasAuthority('PERM_COMMENT_WRITE')")
    @RateLimit(key = "post-comment-manage", limit = 60, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Approve or edit a generated AI comment reply and send to platform")
    public ResponseEntity<BaseResponse<PostCommentResponse>> approveReply(
            @PathVariable String postId,
            @PathVariable String commentId,
            @Valid @RequestBody(required = false) ApproveCommentReplyRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.approveAndSendReply(postId, commentId, request),
                "Đã duyệt và cập nhật phản hồi bình luận"));
    }

    @PostMapping("/{postId}/comments/{commentId}/regenerate-reply")
    @PreAuthorize("hasAuthority('PERM_COMMENT_WRITE')")
    @RateLimit(key = "post-comment-manage", limit = 30, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Re-run extraction and AI reply generation for an existing comment")
    public ResponseEntity<BaseResponse<PostCommentResponse>> regenerateReply(
            @PathVariable String postId,
            @PathVariable String commentId,
            @Valid @RequestBody(required = false) RegenerateCommentReplyRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.regenerateReply(postId, commentId, request),
                "Đã tái tạo phản hồi AI cho bình luận"));
    }

    @PostMapping("/{postId}/comments/{commentId}/draft-order")
    @PreAuthorize("hasAuthority('PERM_ORDER_CREATE')")
    @RateLimit(key = "post-comment-manage", limit = 30, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Create or link a DraftOrder from a sale post comment using M3 extraction and post product inheritance")
    public ResponseEntity<BaseResponse<PostCommentResponse>> createDraftOrderFromComment(
            @PathVariable String postId,
            @PathVariable String commentId) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.createDraftOrderFromComment(postId, commentId),
                "Đã tạo đơn hàng nháp từ bình luận"));
    }

    @PostMapping("/{postId}/comments/{commentId}/escalate-inbox")
    @PreAuthorize("hasAuthority('PERM_ORDER_EXTRACT') or hasAuthority('PERM_COMMENT_WRITE')")
    @RateLimit(key = "post-comment-manage", limit = 30, duration = 60, type = RateLimitType.USER)
    @Operation(summary = "Transfer a post comment into a Pancake AI Inbox conversation thread")
    public ResponseEntity<BaseResponse<ConversationSessionResponse>> escalateCommentToInbox(
            @PathVariable String postId,
            @PathVariable String commentId) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.escalateCommentToInbox(postId, commentId),
                "Đã chuyển bình luận sang hội thoại Pancake AI"));
    }

    @GetMapping("/{postId}/comments/{commentId}/shop-inbox")
    @RateLimit(key = "shop-inbox-read", limit = 120, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Customer /shop opens or reads the private Inbox thread linked to a post comment")
    public ResponseEntity<BaseResponse<ShopInboxSessionResponse>> getCommentShopInbox(
            @PathVariable String postId,
            @PathVariable String commentId) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.openOrGetCommentShopInbox(postId, commentId)));
    }

    @PostMapping("/{postId}/comments/{commentId}/shop-inbox")
    @RateLimit(key = "shop-inbox-write", limit = 30, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Customer /shop opens or creates the private Inbox thread linked to a post comment")
    public ResponseEntity<BaseResponse<ShopInboxSessionResponse>> openCommentShopInbox(
            @PathVariable String postId,
            @PathVariable String commentId) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.openOrGetCommentShopInbox(postId, commentId),
                "Đã kết nối hộp thư riêng với VOIE Shop"));
    }

    @PostMapping("/{postId}/comments/{commentId}/shop-inbox/messages")
    @RateLimit(key = "shop-inbox-write", limit = 30, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Customer sends a private Inbox message from /shop into the Pancake AI conversation thread")
    public ResponseEntity<BaseResponse<ShopInboxSessionResponse>> sendCommentShopInboxMessage(
            @PathVariable String postId,
            @PathVariable String commentId,
            @Valid @RequestBody SendShopInboxMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success(
                        salePostService.sendCommentShopInboxMessage(postId, commentId, request),
                        "Đã gửi tin nhắn qua Inbox cho VOIE Shop"));
    }

    @GetMapping("/{postId}/shop-inbox")
    @RateLimit(key = "shop-inbox-read", limit = 120, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Customer /shop reads an existing direct post Inbox thread by thread_token")
    public ResponseEntity<BaseResponse<ShopInboxSessionResponse>> getDirectShopInbox(
            @PathVariable String postId,
            @RequestParam(name = "thread_token") String threadToken) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.getDirectShopInbox(postId, threadToken)));
    }

    @PostMapping("/{postId}/shop-inbox")
    @RateLimit(key = "shop-inbox-write", limit = 30, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Customer /shop starts or reuses a direct Inbox thread for a published sale post")
    public ResponseEntity<BaseResponse<ShopInboxSessionResponse>> openDirectShopInbox(
            @PathVariable String postId,
            @Valid @RequestBody(required = false) OpenShopInboxRequest request) {
        return ResponseEntity.ok(BaseResponse.success(
                salePostService.openOrGetDirectShopInbox(postId, request),
                "Đã mở hội thoại Inbox với VOIE Shop"));
    }

    @PostMapping("/{postId}/shop-inbox/messages")
    @RateLimit(key = "shop-inbox-write", limit = 30, duration = 60, type = RateLimitType.IP)
    @Operation(summary = "Customer sends a message in a direct /shop Inbox thread into Pancake AI")
    public ResponseEntity<BaseResponse<ShopInboxSessionResponse>> sendDirectShopInboxMessage(
            @PathVariable String postId,
            @Valid @RequestBody SendShopInboxMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success(
                        salePostService.sendDirectShopInboxMessage(postId, request),
                        "Đã gửi tin nhắn qua Inbox cho VOIE Shop"));
    }
}
