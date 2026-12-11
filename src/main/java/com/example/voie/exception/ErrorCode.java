package com.example.voie.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // Authentication errors
    AUTH_001("AUTH_001", "Tên đăng nhập hoặc mật khẩu không đúng"),
    AUTH_002("AUTH_002", "Tên đăng nhập đã tồn tại"),
    AUTH_003("AUTH_003", "Bạn không có quyền thực hiện thao tác này"),
    AUTH_004("AUTH_004", "Vui lòng kích hoạt tài khoản trước khi đăng nhập"),
    AUTH_005("AUTH_005", "Token không hợp lệ hoặc đã hết hạn"),
    AUTH_006("AUTH_006", "Refresh token không hợp lệ hoặc đã hết hạn"),
    AUTH_007("AUTH_007", "Tài khoản đã bị khóa do phát hiện hoạt động bất thường"),
    AUTH_008("AUTH_008", "Đăng nhập sai quá nhiều lần, vui lòng thử lại sau"),
    AUTH_009("AUTH_009", "Tài khoản chưa hoạt động"),
    AUTH_010("AUTH_010", "Email đã được sử dụng"),

    // Password management errors
    RESET_003("RESET_003", "Mật khẩu chưa đáp ứng yêu cầu bảo mật"),
    RESET_004("RESET_004", "Mật khẩu mới không được trùng mật khẩu cũ"),
    RESET_005("RESET_005", "Mật khẩu cũ không đúng"),

    // Role & Permission errors
    ROLE_001("ROLE_001", "Không tìm thấy vai trò"),
    PERM_009("PERM_009", "Tài nguyên không hợp lệ"),
    PERM_010("PERM_010", "Hành động không hợp lệ"),
    PERM_013("PERM_013", "Nguồn dữ liệu quyền hiện không khả dụng, vui lòng thử lại sau"),

    // Rate limiting errors
    RATE_LIMIT_EXCEEDED("RATE_001", "Bạn thao tác quá nhanh, vui lòng thử lại sau"),

    // Catalog errors (Categories, Products, Colors, Sizes, Variants)
    CAT_001("CAT_001", "Không tìm thấy danh mục sản phẩm"),
    CAT_002("CAT_002", "Mã danh mục sản phẩm đã tồn tại"),
    PROD_001("PROD_001", "Không tìm thấy sản phẩm trong danh mục Voie"),
    PROD_002("PROD_002", "Mã SKU sản phẩm đã tồn tại"),
    PROD_003("PROD_003", "Dữ liệu sản phẩm không hợp lệ"),
    COL_001("COL_001", "Dữ liệu màu sắc không hợp lệ"),
    COL_002("COL_002", "Không tìm thấy màu sắc trong danh mục"),
    SIZE_001("SIZE_001", "Không tìm thấy kích cỡ trong danh mục"),
    SIZE_002("SIZE_002", "Dữ liệu kích cỡ không hợp lệ"),
    VAR_001("VAR_001", "Không tìm thấy phân loại sản phẩm"),
    VAR_002("VAR_002", "Phân loại sản phẩm đã tồn tại"),
    VAR_003("VAR_003", "Dữ liệu phân loại sản phẩm không hợp lệ"),
    VAR_004("VAR_004", "Phân loại sản phẩm hiện đang tạm ngưng bán"),

    // Draft Order & Extraction errors
    ORD_001("ORD_001", "Không tìm thấy đơn hàng nháp"),
    ORD_002("ORD_002", "Trạng thái chuyển đổi đơn hàng không hợp lệ"),
    ORD_003("ORD_003", "Số lượng sản phẩm phải lớn hơn 0 khi được cung cấp"),
    ORD_004("ORD_004", "Khoảng offset bằng chứng (start_offset, end_offset) không hợp lệ"),
    EXT_001("EXT_001", "Vui lòng cung cấp nội dung tin nhắn khách hàng để trích xuất"),
    EXT_002("EXT_002", "Phương pháp trích xuất không được hỗ trợ"),
    LLM_001("LLM_001", "Thiếu thông tin trường (field) cần sinh câu hỏi CSKH"),

    // Sale Post, Comment Auto-Reply & Facebook Webhook errors
    POST_001("POST_001", "Không tìm thấy bài đăng bán áo"),
    POST_002("POST_002", "Mã bài đăng hoặc ID bài đăng nền tảng ngoài đã tồn tại"),
    CMT_001("CMT_001", "Không tìm thấy bình luận trên bài đăng"),
    CMT_002("CMT_002", "Bình luận cha không thuộc bài đăng này"),
    CMT_003("CMT_003", "Chưa có nội dung trả lời để duyệt hoặc gửi"),
    CMT_004("CMT_004", "Bài đăng hiện không ở trạng thái cho phép bình luận"),
    FB_001("FB_001", "Chữ ký Webhook Facebook không hợp lệ"),
    FB_002("FB_002", "Verify token Webhook Facebook không hợp lệ"),

    // Infrastructure / Storage errors
    STORAGE_001("STORAGE_001", "Không thể đọc dữ liệu cấu hình hệ thống"),

    // Common errors
    COM_001("COM_001", "Dữ liệu chưa hợp lệ, vui lòng kiểm tra lại"),
    COM_002("COM_002", "Hệ thống gặp sự cố, vui lòng thử lại sau"),
    COM_003("COM_003", "Dữ liệu gửi lên sai định dạng"),
    COM_004("COM_004", "Không tìm thấy dữ liệu yêu cầu"),
    COM_005("COM_005", "Dữ liệu đã tồn tại"),
    COM_009("COM_009", "Dữ liệu đang được tiến trình khác xử lý, vui lòng thử lại sau"),
    COM_011("COM_011", "Phương thức yêu cầu không được hỗ trợ"),
    COM_012("COM_012", "Định dạng nội dung yêu cầu không được hỗ trợ"),
    COM_013("COM_013", "Thiếu tham số bắt buộc trong yêu cầu");

    private final String code;
    private final String message;

    public static ErrorCode fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (ErrorCode errorCode : values()) {
            if (errorCode.code.equals(code)) {
                return errorCode;
            }
        }
        return null;
    }
}
