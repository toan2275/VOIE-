package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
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
public class CreatePostCommentRequest {

    @NotBlank(message = "Tên khách hàng bình luận không được để trống")
    @Size(max = 100)
    private String authorName;

    @NotBlank(message = "Nội dung bình luận không được để trống")
    @Size(max = 4000)
    private String commentText;

    private String parentCommentId;

    @Builder.Default
    private boolean useLlm = true;
}
