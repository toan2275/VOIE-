package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpsertColorRequest {

    @NotBlank(message = "Mã màu sắc không được để trống")
    @Size(max = 30, message = "Mã màu sắc tối đa 30 ký tự")
    private String code;

    @NotBlank(message = "Tên màu sắc không được để trống")
    @Size(max = 100, message = "Tên màu sắc tối đa 100 ký tự")
    private String name;

    private List<String> aliases;

    @JsonAlias({"is_ambiguous"})
    private Boolean ambiguous;

    @JsonAlias({"ambiguous_reason"})
    @Size(max = 255, message = "Lý do mơ hồ tối đa 255 ký tự")
    private String reason;
}
