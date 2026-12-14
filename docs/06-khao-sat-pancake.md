# BẢNG KHẢO SÁT PANCAKE & KIẾN TRÚC VOIE – PANCAKE AI

## 1. Mục tiêu khảo sát & Gộp module trung tâm
Phân tích thói quen thao tác trên **Pancake (Pancake POS / Chat)** và khắc phục nhược điểm phân mảnh giữa nhiều màn hình bằng cách **gộp Trợ lý LLM & CSKH + Hộp thư hội thoại + AI trích xuất M3 + Phiếu đơn nháp** thành một trung tâm thao tác duy nhất: **VOIE – Pancake AI (`/workbench`)**.

## 2. Kiến trúc 4 khu vực trên màn hình VOIE – Pancake AI

| Khu vực | Chức năng chính | Đầu vào / Đầu ra |
|---|---|---|
| **1. Khách hàng (Hộp thư Pancake)** | Danh sách phiên chat lưu DB thật (`OPEN`, `IN_PROGRESS`, `CONVERTED_TO_ORDER`, `CLOSED`), lọc/tìm kiếm, badge `unread_count` và nút **`+ Tạo hội thoại`**. | Chọn phiên → `GET /api/v1/conversations-inbox/{id}` & reset `unread_count`. |
| **2. Hội thoại** | Hiển thị lượt chat `CUSTOMER` / `STAFF`, checkbox chọn lượt cần bóc tách, thanh **AI gợi ý trả lời** chèn/gửi nhanh, ô chat kép (`STAFF` / `CUSTOMER`). | `POST /api/v1/conversations-inbox/{id}/messages` |
| **3. AI hỗ trợ (Phân tách LLM & M3)** | **Trợ lý LLM & CSKH**: hiểu ý định, tư vấn sản phẩm + tồn kho Catalog, tóm tắt hội thoại, gợi ý trả lời CSKH & công cụ chuẩn hóa M2 kèm Offset Map.<br>**AI trích xuất M3 (`M3_hybrid_ner_norm`)**: bóc 9 thực thể, phát hiện `MISSING`/`AMBIGUOUS`/`OUT_OF_CATALOG`, theo dõi `override_history` và cảnh báo `CANCEL_INTENT`. | `POST /api/v1/conversations-inbox/{id}/ai-assist` |
| **4. Đơn hàng nháp** | Nạp sẵn dòng sản phẩm + giá biến thể từ M3, tự tra cứu **Khách quen CRM** theo SĐT để điền tên/địa chỉ cũ, chỉnh sửa và bấm **Tạo đơn hàng nháp**. | `POST /api/v1/orders` (`source_conversation_id`) → chuyển hội thoại sang `CONVERTED_TO_ORDER`, quản lý tập trung tiếp ở `/orders`. |

## 3. Phân ranh nhiệm vụ AI & Kiểm soát an toàn
- **Trợ lý LLM** chỉ hỗ trợ giao tiếp (hiểu câu hỏi, tư vấn từ Catalog, tóm tắt, gợi ý phản hồi CSKH, chuẩn hóa slang M2 kèm Guard kiểm tra cụm SĐT chống bịa). **LLM tuyệt đối không tự tạo hay xác nhận đơn hàng (`can_auto_create_order = false`).**
- **AI M3 Hybrid NER** chịu trách nhiệm trích xuất dữ liệu có cấu trúc & gắn tọa độ bằng chứng `[start, end)` (`ORIGINAL` / `NORMALIZED`).
- **Quyết định cuối cùng** thuộc về nhân viên trực chat: kiểm tra phiếu nháp bên Zone 4 và duyệt chính thức tại màn **Đơn hàng nháp (`/orders`)** với Optimistic Locking (`@Version`).
