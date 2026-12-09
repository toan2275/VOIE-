package com.example.voie.controller;

import com.example.voie.entity.dto.request.ApproveCommentReplyRequest;
import com.example.voie.entity.dto.request.CreatePostCommentRequest;
import com.example.voie.entity.dto.request.CreateSalePostRequest;
import com.example.voie.entity.dto.request.RegenerateCommentReplyRequest;
import com.example.voie.entity.dto.request.UpdateSalePostRequest;
import com.example.voie.entity.dto.response.BaseResponse;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.dto.response.SalePostResponse;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.entity.enums.RateLimitType;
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

    @GetMapping
    @Operation(summary = "List shirt sale posts with optional status and platform filter")
    @RateLimit(key = "posts-read", limit = 100, duration = 60, type = RateLimitType.IP)
    public ResponseEntity<BaseResponse<PageResponse<SalePostResponse>>> getPosts(
            @RequestParam(required = false) PostStatus status,
            @RequestParam(required = false) PostPlatform platform,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(BaseResponse.success(salePostService.getPosts(status, platform, pageable)));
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
}
