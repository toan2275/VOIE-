# BẢNG KHẢO SÁT ĐỐI THỦ PANCAKE & ĐỊNH HƯỚNG CHO VOIE

## 1. Mục tiêu khảo sát
Phân tích giao diện và luồng xử lý đơn hàng từ hội thoại trên **Pancake (Pancake POS / Chat)** — công cụ phổ biến tại các shop bán lẻ online Việt Nam — nhằm thiết kế khung giao diện cột trái (Clone Chat) và cột phải (Phiếu đơn nháp thông minh) của **VOIE** bám sát thói quen thao tác của nhân viên chốt đơn, đồng thời giải quyết các điểm nghẽn hiện tại.

## 2. Bảng đối chiếu tính năng: Pancake vs VOIE

| Tiêu chí | Pancake (Hiện trạng phổ biến) | Điểm bất tiện cho shop nhỏ / CSKH | Giải pháp thiết kế trong VOIE |
|---|---|---|---|
| **Bố cục màn hình chốt đơn** | 3 cột hoặc 2 cột: danh sách hội thoại khách hàng bên trái, khung chat ở giữa, panel tạo đơn bên phải. | Quen thuộc với nhân viên nhưng khi chat dài 4–5 tin rời rạc, nhân viên vẫn phải đọc lướt rồi gõ tay từng trường sang form bên phải. | Giữ bố cục trực quan kiểu Pancake (danh sách khách + bong bóng chat bên trái, phiếu đơn bên phải) và thêm **checkbox tích chọn từng tin nhắn** + nút **"Tạo đơn hàng tự động"**. |
| **Trích xuất thông tin từ tin nhắn** | Tự động bắt số điện thoại (`SĐT`), một số từ khóa địa chỉ đơn giản bằng rule/regex cơ bản. | Không tự bóc tách chính xác tên mẫu áo, màu sắc, size viết tắt (`sz L`, `2c`), không dấu hoặc lỗi gõ nhẹ; dễ bỏ sót hoặc không chuẩn hóa theo menu. | Kết hợp **AI NER + bộ chuẩn hóa danh mục 20 mẫu áo Voie**, bắt đủ 8 trường + `PRICE_NOTE`, đối chiếu song song Baseline vs AI NER. |
| **Gộp nhiều lượt & khách đổi ý** | Nhân viên tự đọc lại toàn bộ tin nhắn khi khách nói *"đổi màu"*, *"à thôi sửa địa chỉ"*. | Dễ nhìn nhầm tin cũ với tin mới, lên nhầm số lượng/địa chỉ cũ dẫn tới giao nhầm đơn. | Bộ **gộp nhiều lượt (`multi_turn_merger`)** nhận diện từ khóa đổi ý (*"đổi sang"*, *"à thôi"*, *"sửa địa chỉ"*), cập nhật trường mới và **hiển thị dấu vết giá trị cũ bị thay thế**. |
| **Minh bạch & bằng chứng dữ liệu** | Chỉ hiển thị giá trị trong form tạo đơn, không tô sáng từ gốc trên tin nhắn. | Khó kiểm tra nhanh xem hệ thống lấy số lượng/địa chỉ từ câu nào. | **Tô màu trực tiếp đoạn văn bản gốc** theo từng nhãn kèm tọa độ `[start, end)` để nhân viên đối chiếu tức thì. |
| **Kiểm soát trường thiếu / mơ hồ / ngoài menu** | Cho phép bỏ trống hoặc nhân viên tự chọn bừa mặc định `SL = 1`. | Rủi ro tự suy đoán địa chỉ hành chính, chọn nhầm màu/size khi khách nói chung chung (*"lấy cái áo màu xanh"*). | Áp dụng Hard Constraints: thiếu $\to$ `MISSING` (`null`), mơ hồ $\to$ `AMBIGUOUS`, ngoài danh mục $\to$ `OUT_OF_CATALOG`, **giữ nguyên địa chỉ gốc**. |
| **Xử lý câu tiếng bồi & hỏi lại khách** | Không hỗ trợ chuẩn hóa câu pha Anh–Việt (*"bro ship 2 tee black sz M"*); nhân viên tự nghĩ và gõ câu hỏi từng trường thiếu. | Tốn thời gian khi khách dùng slang/Anh–Việt hoặc quên SĐT/địa chỉ/size. | Tích hợp **Trợ lý LLM**: nút bật/tắt tiền chuẩn hóa câu lạ và **nút bấm trên nhãn Còn thiếu/Chưa rõ** để đổ câu hỏi lịch sự xuống ô chat. |

## 3. Kết luận áp dụng cho giao diện VOIE
1. **Cột trái (Clone Pancake)**: Danh sách khách hàng ở rìa trái + khung bong bóng chat ở giữa với checkbox chọn các tin nhắn đặt hàng/mua thêm + ô trả lời khách + nút **"Tạo đơn hàng tự động"** + tab **Quản lý Menu áo** (xem/thêm/sửa SKU, màu, size, từ đồng nghĩa).
2. **Cột phải (Phiếu nháp thông minh)**: Khung tô màu bằng chứng trên các tin nhắn đã chọn + dấu vết đổi ý + form phiếu nháp cho nhân viên sửa tay/xác nhận/xuất JSON-CSV + nút gợi ý câu hỏi LLM cho từng trường thiếu/mơ hồ.
3. **Tab Đối chiếu mô hình**: Hiển thị song song kết quả bóc tách của **Baseline Regex** và **AI NER** cùng bảng điểm thực nghiệm (`P / R / F1 / Norm EM / Record EM / False Fill Rate`).
