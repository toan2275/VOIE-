package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class CreateSalePostRequest {

    @Size(max = 32)
    private String postCode;

    @Size(max = 100)
    private String externalPostId;

    private PostPlatform platform;

    @Size(max = 20)
    private String productSku;

    @NotBlank(message = "Tiêu đề bài đăng không được để trống")
    @Size(max = 200)
    private String title;

    @NotBlank(message = "Nội dung bài đăng không được để trống")
    @Size(max = 4000)
    private String content;

    @Min(value = 0, message = "Giá bán phải >= 0")
    private Integer priceVnd;

    @Builder.Default
    private Boolean autoReplyEnabled = true;

    @Builder.Default
    private Boolean autoCreateOrderEnabled = true;

    @Builder.Default
    private PostStatus status = PostStatus.PUBLISHED;

    @Builder.Default
    private Boolean publishToFacebook = false;
}
