package com.example.voie.entity.dto.request;

import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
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
public class UpdateSalePostRequest {

    @Size(max = 100)
    private String externalPostId;

    private PostPlatform platform;

    @Size(max = 20)
    private String productSku;

    @Size(max = 200)
    private String title;

    @Size(max = 4000)
    private String content;

    @Min(value = 0, message = "Giá bán phải >= 0")
    private Integer priceVnd;

    private Boolean autoReplyEnabled;

    private Boolean autoCreateOrderEnabled;

    private PostStatus status;
}
