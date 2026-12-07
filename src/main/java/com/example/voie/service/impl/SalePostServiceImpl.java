package com.example.voie.service.impl;

import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.request.ApproveCommentReplyRequest;
import com.example.voie.entity.dto.request.CreatePostCommentRequest;
import com.example.voie.entity.dto.request.CreateSalePostRequest;
import com.example.voie.entity.dto.request.LlmOptionsRequest;
import com.example.voie.entity.dto.request.RegenerateCommentReplyRequest;
import com.example.voie.entity.dto.request.UpdateSalePostRequest;
import com.example.voie.entity.dto.response.PageResponse;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.dto.response.SalePostResponse;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.repository.PostCommentRepository;
import com.example.voie.repository.SalePostRepository;
import com.example.voie.service.SalePostService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SalePostServiceImpl implements SalePostService {

    private final SalePostRepository salePostRepository;
    private final PostCommentRepository postCommentRepository;

    @Override
    public SalePostResponse createPost(CreateSalePostRequest request) {
        // TODO: Triển khai tạo bài đăng bán áo trong DB
        return SalePostResponse.builder()
                .postCode(request.getPostCode())
                .title(request.getTitle())
                .content(request.getContent())
                .platform(request.getPlatform() != null ? request.getPlatform() : PostPlatform.INTERNAL)
                .status(request.getStatus() != null ? request.getStatus() : PostStatus.PUBLISHED)
                .build();
    }

    @Override
    public SalePostResponse updatePost(String id, UpdateSalePostRequest request) {
        // TODO: Triển khai cập nhật bài đăng bán áo
        return SalePostResponse.builder().id(id).title(request.getTitle()).build();
    }

    @Override
    public PageResponse<SalePostResponse> getPosts(PostStatus status, PostPlatform platform, Pageable pageable) {
        // TODO: Triển khai danh sách bài đăng phân trang
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public SalePostResponse getPostById(String id) {
        // TODO: Triển khai chi tiết bài đăng bán áo
        return SalePostResponse.builder().id(id).build();
    }

    @Override
    public PageResponse<PostCommentResponse> getCommentsByPostId(
            String postId,
            CommentReplyStatus replyStatus,
            CommentIntent intent,
            Pageable pageable) {
        // TODO: Triển khai lấy danh sách bình luận và phản hồi AI dưới bài đăng
        return PageResponse.of(pageable.getPageNumber(), pageable.getPageSize(), List.of());
    }

    @Override
    public PostCommentResponse createCustomerComment(String postId, CreatePostCommentRequest request) {
        // TODO: Triển khai xử lý bình luận khách hàng + sinh phản hồi AI + tạo đơn nháp
        return PostCommentResponse.builder()
                .salePostId(postId)
                .authorName(request.getAuthorName())
                .commentText(request.getCommentText())
                .replyStatus(CommentReplyStatus.PENDING)
                .build();
    }

    @Override
    public PostCommentResponse processIncomingComment(
            SalePost post,
            String parentCommentId,
            String externalCommentId,
            PostPlatform platform,
            String authorName,
            String authorExternalId,
            String commentText,
            boolean useLlm,
            LlmOptionsRequest llmOptions) {
        // TODO: Triển khai pipeline xử lý bình luận từ webhook
        return PostCommentResponse.builder()
                .authorName(authorName)
                .commentText(commentText)
                .replyStatus(CommentReplyStatus.PENDING)
                .build();
    }

    @Override
    public PostCommentResponse approveAndSendReply(String postId, String commentId, ApproveCommentReplyRequest request) {
        // TODO: Triển khai duyệt câu trả lời AI & gửi Graph API
        return PostCommentResponse.builder()
                .id(commentId)
                .salePostId(postId)
                .replyStatus(CommentReplyStatus.REPLIED)
                .build();
    }

    @Override
    public PostCommentResponse regenerateReply(String postId, String commentId, RegenerateCommentReplyRequest request) {
        // TODO: Triển khai tái tạo phản hồi AI cho bình luận
        return PostCommentResponse.builder()
                .id(commentId)
                .salePostId(postId)
                .replyStatus(CommentReplyStatus.PENDING)
                .build();
    }
}
