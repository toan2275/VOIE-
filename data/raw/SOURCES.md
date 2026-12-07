# Nguồn dữ liệu và Điều kiện sử dụng (Data Sources & Usage Terms)

## 1. Nguồn dữ liệu
- **Tập nội bộ (`orders_raw.jsonl`)**: Dữ liệu giả lập (synthetic) được sinh có kiểm soát từ danh mục 20 mẫu áo / 7 nhóm sản phẩm của cửa hàng giả định **Voie** (`data/catalog/`), kết hợp 60 kịch bản đặt hàng tiếng Việt (có dấu, không dấu, viết tắt, thiếu trường, mơ hồ, ngoài danh mục, lỗi gõ nhẹ, ghi chú giá).
- **Tập kiểm thử độc lập (`independent_raw.jsonl`)**: Dữ liệu giả lập độc lập theo 30 kịch bản tách biệt hoàn toàn về cấu trúc câu, danh sách tên khách giả định, địa chỉ giả định và đầu số điện thoại mô phỏng; không dùng trong quá trình huấn luyện hay tinh chỉnh mô hình.

## 2. Điều kiện sử dụng & Quyền riêng tư
- **Không chứa PII thật**: Mọi tên người nhận, số điện thoại (`09xx`, `03xx`, `07xx`, `08xx`) và địa chỉ giao hàng đều là dữ liệu tổng hợp giả lập, không lấy từ tin nhắn khách hàng thật.
- **Giấy phép nội bộ dự án**: Phục vụ mục đích nghiên cứu, huấn luyện và đánh giá mô hình trích xuất thông tin đơn hàng trong phạm vi đồ án **VOIE (Nhóm 7)**.
- **Ràng buộc an toàn**: Không dùng dữ liệu thật chưa được ẩn danh; không tự điền thông tin thiếu hoặc suy diễn địa chỉ hành chính ngoài văn bản gốc.
