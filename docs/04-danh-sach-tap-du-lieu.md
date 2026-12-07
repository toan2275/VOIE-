# BƯỚC 2.3 — DANH SÁCH TẬP DỮ LIỆU & MẪU KIỂM TRA

## 1. Danh sách các tệp dữ liệu trong dự án

| Nhóm tệp | Đường dẫn | Mô tả | Số lượng |
|---|---|---|---|
| Danh mục sản phẩm | [products.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/products.json) | 7 nhóm áo, 20 mã SKU và danh sách alias | 7 nhóm / 20 SKU |
| Danh mục màu sắc | [colors.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/colors.json) | 11 màu chuẩn và danh sách màu mơ hồ | 11 màu chuẩn |
| Danh mục kích cỡ | [sizes.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/sizes.json) | 6 size chuẩn (`S`..`XXL`, `FREESIZE`) và size mơ hồ | 6 size chuẩn |
| Viết tắt & mơ hồ | [abbreviations.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/abbreviations.json) | Bảng viết tắt chat, từ số lượng, cụm áo mơ hồ | — |
| Ngoài danh mục | [out_of_catalog.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/out_of_catalog.json) | Sản phẩm không thuộc danh mục áo của Voie | 30 cụm |
| Dữ liệu thô nội bộ | [orders_raw.jsonl](file:///c:/Users/Admin/Downloads/voie/data/raw/orders_raw.jsonl) | Dữ liệu thô trước làm sạch (có nhiễu & trùng lặp) | 624 dòng |
| Dữ liệu thô độc lập | [independent_raw.jsonl](file:///c:/Users/Admin/Downloads/voie/data/raw/independent_raw.jsonl) | Dữ liệu thô kiểm thử độc lập trước làm sạch | 124 dòng |
| Dữ liệu sạch nội bộ | [orders_clean.jsonl](file:///c:/Users/Admin/Downloads/voie/data/processed/orders_clean.jsonl) | Đã chuẩn hóa NFC, khử trùng lặp, bảo toàn offset | 600 mẫu |
| Dữ liệu sạch độc lập | [independent_clean.jsonl](file:///c:/Users/Admin/Downloads/voie/data/processed/independent_clean.jsonl) | Dữ liệu sạch kiểm thử độc lập | 120 mẫu |
| Báo cáo làm sạch | [cleaning_report.json](file:///c:/Users/Admin/Downloads/voie/data/processed/cleaning_report.json) | Thống kê số bản ghi loại bỏ & chuẩn hóa | — |
| **Tập Train** | [train.jsonl](file:///c:/Users/Admin/Downloads/voie/data/splits/train.jsonl) | Tập huấn luyện (38 kịch bản) | 380 mẫu |
| **Tập Validation** | [val.jsonl](file:///c:/Users/Admin/Downloads/voie/data/splits/val.jsonl) | Tập thẩm định & tinh chỉnh (11 kịch bản) | 110 mẫu |
| **Tập Test nội bộ** | [test_internal.jsonl](file:///c:/Users/Admin/Downloads/voie/data/splits/test_internal.jsonl) | Tập kiểm thử nội bộ tách kịch bản (11 kịch bản) | 110 mẫu |
| **Tập Test độc lập** | [test_independent.jsonl](file:///c:/Users/Admin/Downloads/voie/data/splits/test_independent.jsonl) | Tập kiểm thử độc lập hoàn toàn (30 kịch bản) | 120 mẫu |
| Manifest & QA | [manifest.json](file:///c:/Users/Admin/Downloads/voie/data/splits/manifest.json) | Metadata, thống kê các tập và kết quả kiểm tra QA | 720 mẫu (`0` lỗi) |
| Mẫu kiểm tra (JSON) | [inspection_samples.json](file:///c:/Users/Admin/Downloads/voie/data/samples/inspection_samples.json) | 32 mẫu kiểm tra đại diện đủ 8 nhóm tình huống | 32 mẫu |
| Mẫu kiểm tra (MD) | [inspection_samples.md](file:///c:/Users/Admin/Downloads/voie/data/samples/inspection_samples.md) | Bản trình bày đọc trực quan 32 mẫu kiểm tra | 32 mẫu |

## 2. Chiến lược chia tập chống rò rỉ dữ liệu (`src/data/splitter.mjs`)
- Thay vì chia ngẫu nhiên theo từng câu (dễ làm biến thể gần giống của cùng một mẫu lọt vào cả `train` và `test`), dữ liệu nội bộ gồm 600 mẫu thuộc 60 kịch bản (`SCN-001`..`SCN-060`) được **chia theo nhóm `scenario_id` và phân tầng theo `primary_phenomenon`**, bảo đảm mỗi nhóm tình huống đều có ít nhất 1 kịch bản ở `val` và `test_internal`.
- Tập `test_independent` (120 mẫu, 30 kịch bản `IND-001`..`IND-030`) được tạo tách biệt về khung câu (ví dụ đảo địa chỉ lên đầu, văn phong hỏi shop, đặt hộ bạn), tên khách và địa chỉ giao hàng hoàn toàn mới.
- Bộ kiểm định [qa_validator.mjs](file:///c:/Users/Admin/Downloads/voie/src/data/qa_validator.mjs) xác nhận **0 trùng lặp kịch bản** và **0 trùng lặp văn bản** giữa cả 4 tập.

## 3. Tóm tắt một số mẫu kiểm tra đại diện
Chi tiết đầy đủ 32 mẫu xem tại [inspection_samples.md](file:///c:/Users/Admin/Downloads/voie/data/samples/inspection_samples.md). Dưới đây là ví dụ kiểm tra cho từng nhóm trọng yếu:

| ID | Tập | Nhóm | Tin nhắn gốc | Kết quả nhãn chính & kiểm tra Hard Constraints |
|---|---|---|---|---|
| `VOIE-0051` | `train` | `accented` | `Shop gửi giúp chị Lan bốn cái áo polo cá sấu basic đỏ đô, cỡ xl tới 19/4 Hoàng Hoa Thám, Bình Thạnh - 0912345678` | `ITEM=PL-01`, `QTY=4`, `COLOR=Đỏ đô`, `SIZE=XL`, `TIME=MISSING`, `PRICE_NOTE=MISSING` |
| `VOIE-IND-0001` | `test_independent` | `accented` | `Em đặt hộ bạn Đặng Gia Bảo số 0703 998 877: áo ba lỗ cỡ s màu vàng, số lượng 4 cái nhận ở 21B Võ Văn Tần, Q3 (sáng mai), cái giá 185.000đ` | Đủ 9 trường; `PRICE_NOTE="185000 VND"`, `ADDR` giữ nguyên `"21B Võ Văn Tần, Q3"` |
| `VOIE-0201` | `train` | `unaccented` | `dat 5 so mi mau xam size 2xl ve 248 Nguyen Trai, Thanh Xuan, HN, Tran Thi Mai` | `ITEM=CAT-SM \| Áo sơ mi`, `SIZE=XXL`, `PHONE=MISSING` |
| `VOIE-0251` | `train` | `abbreviation` | `ship 3c áo khoác gió fs trắng cho bạn Nam sđt 0388123987 dc 76 Lý Thường Kiệt, Hoàn Kiếm` | `3c -> QTY=3`, `fs -> SIZE=FREESIZE`, `ADDR` không chứa `"dc"` |
| `missing` (nhóm thiếu) | `val`/`test` | `missing_fields` | Các mẫu cố ý khuyết `QTY`/`PHONE`/`ADDR`/`NAME` | `QTY` thiếu luôn là `null` (`MISSING`), không mặc định `1` |
| `ambiguous` (nhóm mơ hồ) | `val`/`test` | `ambiguous` | Các mẫu chỉ ghi `"cái áo"`, `"màu xanh"`, `"size vừa"` | Gắn `AMBIGUOUS`, `normalized_value=null` |
| `out_of_catalog` | `val`/`test` | `out_of_catalog` | Các mẫu hỏi `"quần jean"`, `"đầm"`, `"giày thể thao"` | Gắn `OUT_OF_CATALOG`, không ánh xạ nhầm sang áo |
