package com.example.voie.service.impl;

import com.example.voie.entity.ChannelConfig;
import com.example.voie.entity.Product;
import com.example.voie.entity.ProductVariant;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.example.voie.exception.BadRequestException;
import com.example.voie.exception.ErrorCode;
import com.example.voie.repository.ChannelConfigRepository;
import com.example.voie.repository.ProductVariantRepository;
import com.example.voie.service.FacebookGraphService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handles publishing newly created VOIE sale posts (with deduplicated product
 * color images) directly to a connected Facebook Fanpage.
 */
@Component
@RequiredArgsConstructor
class SalePostFacebookPublisher {

    private final ChannelConfigRepository channelConfigRepository;
    private final ProductVariantRepository productVariantRepository;
    private final FacebookGraphService facebookGraphService;

    String publishNewPost(
            PostPlatform platform,
            PostStatus status,
            String explicitExternalPostId,
            String title,
            String content,
            Integer priceVnd,
            Product product) {
        validatePublishPreconditions(platform, status, explicitExternalPostId);

        ChannelConfig fbChannel = findConnectedFacebookChannel();
        String message = formatFacebookPostMessage(title, content, priceVnd);
        List<String> imageUrls = collectDistinctProductColorImages(product);

        try {
            return facebookGraphService.publishPagePost(
                    fbChannel.getPageId().trim(),
                    fbChannel.getAccessToken().trim(),
                    message,
                    imageUrls
            );
        } catch (Exception ex) {
            throw new BadRequestException(ex.getMessage(), ErrorCode.COM_002);
        }
    }

    private void validatePublishPreconditions(
            PostPlatform platform,
            PostStatus status,
            String explicitExternalPostId) {
        if (platform == PostPlatform.INTERNAL) {
            throw new BadRequestException(
                    "Chỉ bài đăng Facebook hoặc Đa kênh mới hỗ trợ đăng trực tiếp lên Fanpage.",
                    ErrorCode.COM_001
            );
        }
        if (status != PostStatus.PUBLISHED) {
            throw new BadRequestException(
                    "Chỉ đăng trực tiếp lên Facebook khi trạng thái bài viết là Đang đăng (PUBLISHED).",
                    ErrorCode.COM_001
            );
        }
        if (explicitExternalPostId != null) {
            throw new BadRequestException(
                    "Vui lòng để trống Facebook External Post ID khi chọn tự động đăng bài mới lên Fanpage.",
                    ErrorCode.COM_001
            );
        }
    }

    private ChannelConfig findConnectedFacebookChannel() {
        return channelConfigRepository.findAllByOrderByUpdatedAtDesc().stream()
                .filter(ch -> ch.getPlatform() != PostPlatform.INTERNAL
                        && isNonBlank(ch.getPageId())
                        && isNonBlank(ch.getAccessToken()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "Chưa có Fanpage Facebook cấu hình Page Access Token. Vui lòng vào Kết nối Kênh để thiết lập.",
                        ErrorCode.COM_001
                ));
    }

    private String formatFacebookPostMessage(String title, String content, Integer priceVnd) {
        StringBuilder fbMessage = new StringBuilder();
        fbMessage.append(title.trim()).append("\n\n").append(content.trim());
        if (priceVnd != null && priceVnd > 0) {
            fbMessage.append("\n\nGiá bán: ")
                    .append(String.format("%,d", priceVnd).replace(',', '.'))
                    .append("đ");
        }
        return fbMessage.toString();
    }

    private List<String> collectDistinctProductColorImages(Product product) {
        if (product == null || product.getId() == null) {
            return Collections.emptyList();
        }
        List<ProductVariant> variants = productVariantRepository.findByProduct_IdOrderByVariantSkuAsc(product.getId());
        Map<String, String> activeByColor = new LinkedHashMap<>();
        Map<String, String> fallbackByColor = new LinkedHashMap<>();
        for (ProductVariant variant : variants) {
            String url = variant.getImageUrl();
            if (!isNonBlank(url)) {
                continue;
            }
            String colorKey = isNonBlank(variant.getColorCode())
                    ? variant.getColorCode().trim().toUpperCase(Locale.ROOT)
                    : variant.getId();
            if (Boolean.TRUE.equals(variant.getActive())) {
                activeByColor.putIfAbsent(colorKey, url.trim());
            } else {
                fallbackByColor.putIfAbsent(colorKey, url.trim());
            }
        }
        Map<String, String> merged = new LinkedHashMap<>(activeByColor);
        fallbackByColor.forEach(merged::putIfAbsent);
        return new ArrayList<>(new LinkedHashSet<>(merged.values()));
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }
}
