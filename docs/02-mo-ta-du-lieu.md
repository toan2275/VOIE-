# BƯỚC 2.1 — MÔ TẢ DỮ LIỆU & BÁO CÁO LÀM SẠCH (VOIE)

## 1. Kiểm tra nguồn dữ liệu và điều kiện sử dụng
- **Nguồn gốc dữ liệu**: Toàn bộ dữ liệu được xây dựng dưới dạng **dữ liệu giả lập có kiểm soát (synthetic)** bằng pipeline tái lập (`scripts/prepare_data.mjs`, `random_seed = 20261128`) dựa trên danh mục sản phẩm chốt trước của cửa hàng áo **Voie** (`data/catalog/`).
- **Điều kiện sử dụng & Quyền riêng tư**:
  - Không thu thập hay lưu trữ tin nhắn thật, không chứa thông tin định danh cá nhân (PII) thật. Tên người nhận, số điện thoại (`09xx`, `03xx`, `07xx`, `08xx`) và địa chỉ giao hàng đều là dữ liệu mô phỏng phục vụ đồ án.
  - Chi tiết nguồn và điều kiện sử dụng được ghi tại [SOURCES.md](file:///c:/Users/Admin/Downloads/voie/data/raw/SOURCES.md).
  - Tập kiểm thử độc lập (`test_independent`) sử dụng bộ cấu trúc câu, tập tên người nhận, địa chỉ và đầu số điện thoại **tách biệt hoàn toàn** với tập nội bộ, không dùng để huấn luyện hay tinh chỉnh quy tắc/siêu tham số.

## 2. Danh mục chuẩn của cửa hàng Voie (`data/catalog/`)
Danh mục được chốt trước khi sinh và gán nhãn dữ liệu (khớp đặc tả Bước 1 mục 5.1):
- **20 mẫu áo thuộc 7 nhóm** ([products.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/products.json)):
  1. **Áo thun (`CAT-AT`)**: `AT-01` Áo thun cổ tròn basic, `AT-02` Áo thun form rộng unisex, `AT-03` Áo thun tay lỡ graphic, `AT-04` Áo thun cổ tim.
  2. **Áo sơ mi (`CAT-SM`)**: `SM-01` Áo sơ mi tay dài công sở, `SM-02` Áo sơ mi tay ngắn oxford, `SM-03` Áo sơ mi đũi cổ tàu.
  3. **Áo polo (`CAT-PL`)**: `PL-01` Áo polo cá sấu basic, `PL-02` Áo polo phối cổ dệt, `PL-03` Áo polo thể thao.
  4. **Áo hoodie (`CAT-HD`)**: `HD-01` Áo hoodie nỉ bông có mũ, `HD-02` Áo hoodie zip khóa kéo.
  5. **Áo khoác (`CAT-AK`)**: `AK-01` Áo khoác dù gió 2 lớp, `AK-02` Áo khoác bomber kaki, `AK-03` Áo khoác denim.
  6. **Áo len / Sweater (`CAT-SW`)**: `SW-01` Áo sweater nỉ chui đầu, `SW-02` Áo len cổ lọ, `SW-03` Áo cardigan len mỏng.
  7. **Áo ba lỗ (`CAT-BL`)**: `BL-01` Áo ba lỗ cotton thể thao, `BL-02` Áo ba lỗ gân ôm.
- **11 màu chuẩn + nhóm màu mơ hồ** ([colors.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/colors.json)): Đen, Trắng, Xám, Be / Kem, Xanh navy, Xanh dương, Xanh rêu, Đỏ đô, Nâu, Hồng, Vàng; các từ mơ hồ (`xanh`, `màu xanh`, `sáng màu`, `màu tối`) được gắn `AMBIGUOUS`.
- **6 kích cỡ chuẩn + nhóm size mơ hồ** ([sizes.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/sizes.json)): `S`, `M`, `L`, `XL`, `XXL`, `FREESIZE`; các từ mơ hồ (`size vừa`, `cỡ lớn`, ...) được gắn `AMBIGUOUS`.
- **Từ điển viết tắt & danh mục ngoài phạm vi**: [abbreviations.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/abbreviations.json) và [out_of_catalog.json](file:///c:/Users/Admin/Downloads/voie/data/catalog/out_of_catalog.json).

## 3. Thống kê quá trình làm sạch (`src/data/cleaner.mjs`)
Kết quả làm sạch được lưu tự động tại [cleaning_report.json](file:///c:/Users/Admin/Downloads/voie/data/processed/cleaning_report.json):

| Hạng mục | Tập nội bộ (`orders`) | Tập kiểm thử độc lập (`independent`) |
|---|---:|---:|
| Số mẫu thô ban đầu (`raw_total`) | 624 | 124 |
| Loại bỏ tin nhắn rỗng / nhiễu / không phải đơn | 8 | 2 |
| Loại bỏ bản ghi trùng lặp (`removed_duplicates`) | 16 | 2 |
| Loại bỏ rò rỉ chéo giữa 2 nguồn (`removed_cross_leakage`) | 0 | 0 |
| Chuẩn hóa Unicode NFC / xóa ký tự ẩn (`\u200B`) | 103 | 0 |
| Thu gọn khoảng trắng thừa (bảo toàn offset) | 116 | 1 |
| **Số mẫu sạch sau xử lý (`clean_total`)** | **600** | **120** |

> Lưu ý kỹ thuật: Mọi phép làm sạch văn bản đều đi qua `cleanTextWithMapping()` để ánh xạ chính xác vị trí ký tự `[start, end)` sang văn bản sạch, đảm bảo `text.slice(start, end) === span.text` cho 100% span.

## 4. Thống kê mô tả bộ dữ liệu sau chia tập (`data/splits/manifest.json`)

| Tập dữ liệu | Số mẫu | Số kịch bản | Độ dài TB (ký tự) | Số token TB | Tỷ lệ có dấu |
|---|---:|---:|---:|---:|---:|
| `train` | 380 | 38 | 89.73 | 23.58 | 51.84% |
| `val` | 110 | 11 | 93.31 | 25.11 | 54.55% |
| `test_internal` | 110 | 11 | 88.56 | 23.98 | 47.27% |
| `test_independent` | 120 | 30 | 90.67 | 25.15 | 70.00% |
| **Tổng cộng** | **720** | **90** | — | — | — |

### Phân bổ theo nhóm tình huống (`primary_phenomenon`)

| Nhóm tình huống | `train` | `val` | `test_internal` | `test_independent` | Tổng |
|---|---:|---:|---:|---:|---:|
| `accented` (Có dấu) | 80 | 20 | 20 | 24 | 144 |
| `unaccented` (Không dấu) | 70 | 20 | 20 | 20 | 130 |
| `abbreviation` (Viết tắt) | 60 | 20 | 20 | 20 | 120 |
| `missing_fields` (Thiếu trường) | 70 | 10 | 10 | 16 | 106 |
| `ambiguous` (Mơ hồ) | 40 | 10 | 10 | 12 | 72 |
| `out_of_catalog` (Ngoài danh mục) | 20 | 10 | 10 | 12 | 52 |
| `typo` (Lỗi gõ nhẹ) | 20 | 10 | 10 | 8 | 48 |
| `price_note` (Giá khách nhắc) | 20 | 10 | 10 | 8 | 48 |

### Phân bổ số span thực thể (`total_spans = 4,641`)

| Nhãn thực thể | `train` | `val` | `test_internal` | `test_independent` | Tổng |
|---|---:|---:|---:|---:|---:|
| `ITEM` | 380 | 110 | 110 | 120 | 720 |
| `ATTR_COLOR` | 360 | 110 | 110 | 116 | 696 |
| `ATTR_SIZE` | 350 | 100 | 100 | 96 | 646 |
| `QTY` | 350 | 100 | 100 | 108 | 658 |
| `NAME` | 297 | 74 | 73 | 56 | 500 |
| `PHONE` | 254 | 83 | 76 | 78 | 491 |
| `ADDR` | 310 | 110 | 100 | 112 | 632 |
| `TIME` | 111 | 35 | 28 | 30 | 204 |
| `PRICE_NOTE` | 38 | 19 | 19 | 18 | 94 |
