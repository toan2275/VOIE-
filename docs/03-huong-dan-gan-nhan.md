# BƯỚC 2.2 — HƯỚNG DẪN GÁN NHÃN DỮ LIỆU (ANNOTATION GUIDELINE)

## 1. Nguyên tắc chung & Ràng buộc bắt buộc (Hard Constraints)
1. **Gán nhãn span trực tiếp trên văn bản gốc đã làm sạch NFC**: Mỗi span gồm `[start, end)` (tính theo chỉ số ký tự JS/UTF-16), `label`, `text = raw_text.slice(start, end)`, `normalized_value` và `status`.
2. **Không tự điền thông tin thiếu**: Trường nào khách không cung cấp phải gắn `status = "MISSING"` và `value = null`, `normalized_value = null`. **Tuyệt đối không tự gán `QTY = 1`**.
3. **Giữ nguyên địa chỉ giao hàng**: `ADDR` giữ nguyên nội dung khách nhập (có dấu hoặc không dấu, viết tắt `Q1`, `HN`...), không tự suy luận hoặc bổ sung phường/quận/tỉnh/thành.
4. **Xử lý mơ hồ & ngoài danh mục**:
   - Chỉ ghi `"áo"`, `"cái áo"` mà không rõ dòng áo -> `ITEM` có `status = "AMBIGUOUS"`, `normalized_value = null`.
   - Mặt hàng ngoài danh mục áo (`quần jean`, `váy`, `giày sneaker`, `túi tote`, `mũ`...) -> `ITEM` có `status = "OUT_OF_CATALOG"`, `normalized_value = null`.
   - Màu chung (`xanh`, `màu tối`) hoặc size chung (`size vừa`, `cỡ lớn`) -> `status = "AMBIGUOUS"`, `normalized_value = null`.
5. **Giá tiền khách nhắc**: Mọi cụm giá (`199k`, `320 nghìn`, `185.000đ`) chỉ được gán nhãn `PRICE_NOTE`, tuyệt đối không gộp vào `QTY` và không coi là giá bán đã chốt.

## 2. Định nghĩa 9 nhãn thực thể và ranh giới span

| Nhãn | Phạm vi ranh giới span | Ví dụ hợp lệ | Giá trị chuẩn hóa (`normalized_value`) |
|---|---|---|---|
| `ITEM` | Bao gồm cụm tên/dòng áo, không bao gồm màu/size/số lượng đứng cạnh | `"áo thun cổ tròn"`, `"somi"`, `"quần jean"` | `"AT-01 \| Áo thun cổ tròn basic"` hoặc `"CAT-SM \| Áo sơ mi"` (hoặc `null` nếu `AMBIGUOUS`/`OUT_OF_CATALOG`) |
| `ATTR_COLOR` | Cụm chỉ màu sắc (không lấy từ `"màu "` đứng trước nếu câu viết `"màu đen"`, lấy `"đen"`; nếu `"màu kem"` là cụm cố định trong alias thì nhất quán theo span) | `"đen"`, `"màu kem"`, `"xanh navy"`, `"do do"` | Tên màu chuẩn (`"Đen"`, `"Be / Kem"`, `"Xanh navy"`, `"Đỏ đô"`) |
| `ATTR_SIZE` | Bao gồm từ khóa `"size"` / `"sz"` / `"cỡ"` đi kèm mã size, hoặc từ độc lập `"freesize"`, `"fs"` | `"size L"`, `"sz xl"`, `"cỡ s"`, `"fs"` | `"S"`, `"M"`, `"L"`, `"XL"`, `"XXL"`, `"FREESIZE"` |
| `QTY` | Số lượng + đơn vị đếm ngay sau (`cái`, `chiếc`, `c`) nếu có; nếu không có đơn vị thì chỉ lấy số | `"2"`, `"2c"`, `"3 chiếc"`, `"hai cái"` | Số nguyên dương (`2`, `3`, ...) |
| `NAME` | Tên người nhận kèm xưng hô liền kề nếu xuất hiện cùng nhau | `"chị Lan"`, `"Bùi Minh Quân"`, `"em Phúc"` | Giữ nguyên cụm tên đã trim |
| `PHONE` | Toàn bộ chuỗi số điện thoại kể cả dấu `.`, `-`, khoảng trắng ngăn cách bên trong | `"0909.123.456"`, `"0918 222 333"` | Chuỗi 10–11 chữ số liền (`"0909123456"`) |
| `ADDR` | Toàn bộ cụm số nhà, đường, phường/xã, quận/huyện, tỉnh/thành khách cung cấp; **không** lấy từ dẫn `"giao"`, `"địa chỉ"`, `"đ/c"`, `"ship"` | `"15 le loi q1"`, `"248 Nguyễn Trãi, Thanh Xuân, HN"` | Giữ nguyên tuyệt đối (`raw_text`) |
| `TIME` | Cụm thời gian giao hàng khách yêu cầu | `"chiều mai"`, `"ch mai"`, `"trc 5h ch"`, `"sau 17h"` | Cụm chuẩn hóa tương ứng (`"chiều mai"`, `"trước 5h chiều"`, ...) |
| `PRICE_NOTE` | Cụm giá tham khảo khách nhắc kèm đơn vị tiền (`k`, `nghìn`, `đ`) | `"199k"`, `"320 nghìn"`, `"185.000đ"` | Chuỗi tham khảo (`"199000 VND"`) |

## 3. Quy trình kiểm tra chéo & Kiểm định QA (`src/data/qa_validator.mjs`)
Mọi tập dữ liệu sau gán nhãn đều phải vượt qua kiểm định tự động (`error_count = 0`) và kiểm tra mẫu đại diện ([inspection_samples.md](file:///c:/Users/Admin/Downloads/voie/data/samples/inspection_samples.md)):
1. **Kiểm tra offset**: `record.text.slice(span.start, span.end) === span.text` và mọi span khớp ranh giới token (`tokenizeWithOffsets`).
2. **Kiểm tra không chồng lấn**: Không có hai span giao nhau trong cùng một tin nhắn.
3. **Kiểm tra Hard Constraints**:
   - Không có span `QTY` -> `fields.QTY.status === "MISSING"` và `normalized_value === null`.
   - `ADDR` giữ nguyên văn bản gốc.
   - `AMBIGUOUS` / `OUT_OF_CATALOG` luôn có `normalized_value === null`.
4. **Kiểm tra chống rò rỉ dữ liệu**: Không có `scenario_id` hoặc văn bản chuẩn hóa nào xuất hiện ở hơn 1 tập trong `{train, val, test_internal, test_independent}`.
