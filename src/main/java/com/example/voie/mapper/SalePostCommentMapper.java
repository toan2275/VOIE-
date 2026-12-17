package com.example.voie.mapper;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.PostComment;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.SalePost;
import com.example.voie.entity.dto.response.PostCommentResponse;
import com.example.voie.entity.dto.response.PublicPostCommentResponse;
import com.example.voie.entity.dto.response.SalePostResponse;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.utils.TextUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class SalePostCommentMapper {

    private static final TypeReference<Map<String, Object>> MAP_TYPE_REF = new TypeReference<>() {
    };
    private static final Pattern PUBLIC_PHONE_PATTERN =
            Pattern.compile("(?<![\\p{Alnum}-])(?:\\+?84|0)[1-9](?:[\\d.\\-\\s]{6,10}\\d)(?!\\d)");

    private final ObjectMapper objectMapper;
    private final ProductVariantRepository productVariantRepository;

    public SalePostResponse toPostResponse(SalePost post, long commentCount) {
        return toPostResponse(post, commentCount, 0L, 0L);
    }

    public SalePostResponse toPostResponse(
            SalePost post,
            long commentCount,
            long pendingCommentCount,
            long orderCommentCount) {
        Product product = post.getProduct();
        List<String> imageUrls = resolveDistinctColorImageUrls(product);
        return SalePostResponse.builder()
                .id(post.getId())
                .postCode(post.getPostCode())
                .externalPostId(post.getExternalPostId())
                .platform(post.getPlatform())
                .productSku(product != null ? product.getSku() : null)
                .productName(product != null ? product.getName() : null)
                .categoryCode(product != null && product.getCategory() != null
                        ? product.getCategory().getCategoryCode()
                        : null)
                .imageUrl(imageUrls.isEmpty() ? null : imageUrls.get(0))
                .imageUrls(imageUrls)
                .title(post.getTitle())
                .content(post.getContent())
                .priceVnd(post.getPriceVnd())
                .autoReplyEnabled(post.getAutoReplyEnabled())
                .autoCreateOrderEnabled(post.getAutoCreateOrderEnabled())
                .status(post.getStatus())
                .commentCount(commentCount)
                .pendingCommentCount(pendingCommentCount)
                .orderCommentCount(orderCommentCount)
                .createdAt(post.getCreatedAt())
                .updatedAt(post.getUpdatedAt())
                .build();
    }

    private List<String> resolveDistinctColorImageUrls(Product product) {
        if (product == null || product.getId() == null) {
            return List.of();
        }
        List<ProductVariant> variants = productVariantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId());
        Map<String, String> activeByColor = new LinkedHashMap<>();
        Map<String, String> fallbackByColor = new LinkedHashMap<>();

        for (ProductVariant variant : variants) {
            String url = variant.getImageUrl();
            if (url == null || url.isBlank()) {
                continue;
            }
            String trimmedUrl = url.trim();
            String colorKey = variant.getColorCode() != null
                    ? variant.getColorCode().trim().toUpperCase(Locale.ROOT)
                    : trimmedUrl;
            if (Boolean.TRUE.equals(variant.getActive())) {
                activeByColor.putIfAbsent(colorKey, trimmedUrl);
            } else {
                fallbackByColor.putIfAbsent(colorKey, trimmedUrl);
            }
        }

        Set<String> deduplicated = new LinkedHashSet<>(activeByColor.values());
        for (Map.Entry<String, String> entry : fallbackByColor.entrySet()) {
            if (!activeByColor.containsKey(entry.getKey())) {
                deduplicated.add(entry.getValue());
            }
        }
        return new ArrayList<>(deduplicated);
    }

    public PostCommentResponse toCommentResponse(PostComment comment) {
        SalePost post = comment.getSalePost();
        DraftOrder draftOrder = comment.getDraftOrder();
        PostComment parent = comment.getParentComment();

        return PostCommentResponse.builder()
                .id(comment.getId())
                .salePostId(post != null ? post.getId() : null)
                .postCode(post != null ? post.getPostCode() : null)
                .parentCommentId(parent != null ? parent.getId() : null)
                .draftOrderId(draftOrder != null ? draftOrder.getId() : null)
                .draftOrderCode(draftOrder != null ? draftOrder.getOrderCode() : null)
                .draftOrderStatus(draftOrder != null ? draftOrder.getStatus() : null)
                .externalCommentId(comment.getExternalCommentId())
                .platform(comment.getPlatform())
                .authorName(comment.getAuthorName())
                .authorExternalId(comment.getAuthorExternalId())
                .commentText(comment.getCommentText())
                .intent(comment.getIntent())
                .replyStatus(comment.getReplyStatus())
                .aiReplyText(comment.getAiReplyText())
                .aiProviderUsed(comment.getAiProviderUsed())
                .aiConfidenceNote(comment.getAiConfidenceNote())
                .extractedFields(parseSummary(comment.getExtractedSummaryJson()))
                .fbReplyCommentId(comment.getFbReplyCommentId())
                .repliedAt(comment.getRepliedAt())
                .createdAt(comment.getCreatedAt())
                .build();
    }

    public PublicPostCommentResponse toPublicCommentResponse(PostComment comment) {
        SalePost post = comment.getSalePost();
        PostComment parent = comment.getParentComment();
        boolean isReplied = comment.getReplyStatus() == CommentReplyStatus.REPLIED;

        return PublicPostCommentResponse.builder()
                .id(comment.getId())
                .salePostId(post != null ? post.getId() : null)
                .parentCommentId(parent != null ? parent.getId() : null)
                .authorName(comment.getAuthorName())
                .commentText(maskPublicPhoneNumbers(comment.getCommentText()))
                .shopReplyText(isReplied ? maskPublicPhoneNumbers(comment.getAiReplyText()) : null)
                .repliedAt(isReplied ? comment.getRepliedAt() : null)
                .createdAt(comment.getCreatedAt())
                .build();
    }

    private String maskPublicPhoneNumbers(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return rawText;
        }
        Matcher matcher = PUBLIC_PHONE_PATTERN.matcher(rawText);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String candidate = matcher.group();
            if (TextUtils.isValidVnPhone(candidate)) {
                String normalized = TextUtils.normalizePhone(candidate);
                String masked = normalized.length() >= 7
                        ? normalized.substring(0, 4) + "***" + normalized.substring(normalized.length() - 3)
                        : "****";
                matcher.appendReplacement(sb, Matcher.quoteReplacement(masked));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(candidate));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private Map<String, Object> parseSummary(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, MAP_TYPE_REF);
        } catch (Exception ex) {
            log.warn("Could not parse extracted_summary_json: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }
}
