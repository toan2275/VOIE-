package com.example.voie.entity.dto.request;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class UpsertVariantRequest {

    @NotBlank(message = "Mã SKU sản phẩm không được để trống")
    @Size(max = 20, message = "Mã SKU sản phẩm tối đa 20 ký tự")
    private String productSku;

    @Size(max = 50, message = "Mã phân loại tối đa 50 ký tự")
    private String variantSku;

    @NotBlank(message = "Mã màu sắc không được để trống")
    @Size(max = 30, message = "Mã màu sắc tối đa 30 ký tự")
    private String colorCode;

    @NotBlank(message = "Mã kích cỡ không được để trống")
    @Size(max = 20, message = "Mã kích cỡ tối đa 20 ký tự")
    private String sizeCode;

    @NotNull(message = "Giá bán (VNĐ) không được để trống")
    @Min(value = 0, message = "Giá bán (VNĐ) phải lớn hơn hoặc bằng 0")
    private Integer priceVnd = 0;

    @NotNull(message = "Số lượng tồn kho không được để trống")
    @Min(value = 0, message = "Số lượng tồn kho phải lớn hơn hoặc bằng 0")
    private Integer stockQuantity = 0;

    @Size(max = 500, message = "Đường dẫn ảnh tối đa 500 ký tự")
    private String imageUrl;

    private Boolean active = true;

    private Boolean createOnly = false;
}
