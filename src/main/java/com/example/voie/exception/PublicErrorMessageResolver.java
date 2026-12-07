package com.example.voie.exception;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Component
public class PublicErrorMessageResolver {

    private static final Map<String, String> EXACT_MESSAGES = Map.ofEntries(
            Map.entry("Unauthenticated request", "Bạn chưa đăng nhập hoặc phiên đăng nhập đã hết hạn"),
            Map.entry("Invalid pagination parameters", "Tham số phân trang không hợp lệ"),
            Map.entry("Quantity must be > 0", "Số lượng phải lớn hơn 0"),
            Map.entry("Quantity must be greater than 0", "Số lượng phải lớn hơn 0"),
            Map.entry("Category not found", "Không tìm thấy danh mục sản phẩm"),
            Map.entry("Product not found", "Không tìm thấy sản phẩm trong danh mục Voie"),
            Map.entry("Draft order not found", "Không tìm thấy đơn hàng nháp"),
            Map.entry("Invalid order status transition", "Trạng thái chuyển đổi đơn hàng không hợp lệ"),
            Map.entry("User account not found", "Không tìm thấy tài khoản người dùng"),
            Map.entry("User role not found", "Không tìm thấy vai trò của người dùng")
    );

    private static final Map<String, String> PHRASE_MESSAGES = createPhraseMessages();

    public String resolve(String errorCode, String message) {
        ErrorCode knownError = ErrorCode.fromCode(errorCode);
        if (message == null || message.isBlank()) {
            return knownError != null ? knownError.getMessage() : ErrorCode.COM_002.getMessage();
        }
        if (containsVietnameseCharacter(message)) {
            return message;
        }

        String exactMessage = EXACT_MESSAGES.get(message);
        if (exactMessage != null) {
            return exactMessage;
        }

        String normalized = message.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : PHRASE_MESSAGES.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return knownError != null ? knownError.getMessage() : ErrorCode.COM_002.getMessage();
    }

    private static Map<String, String> createPhraseMessages() {
        Map<String, String> messages = new LinkedHashMap<>();
        messages.put("category not found", "Không tìm thấy danh mục sản phẩm");
        messages.put("product not found", "Không tìm thấy sản phẩm");
        messages.put("order not found", "Không tìm thấy đơn hàng nháp");
        messages.put("already exists", "Dữ liệu đã tồn tại");
        messages.put("must be greater than 0", "Giá trị phải lớn hơn 0");
        messages.put("is required", "Thiếu thông tin bắt buộc");
        messages.put("invalid status transition", "Không thể chuyển sang trạng thái này");
        messages.put("permission", "Bạn không có quyền thực hiện thao tác này");
        messages.put("concurrent", "Dữ liệu vừa được tiến trình khác cập nhật, vui lòng tải lại");
        return messages;
    }

    private boolean containsVietnameseCharacter(String value) {
        return value.matches(".*[À-ỹ].*");
    }
}
