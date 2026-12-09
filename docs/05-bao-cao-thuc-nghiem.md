# BƯỚC 3 — XÂY DỰNG PHƯƠNG PHÁP & KẾT QUẢ THỰC NGHIỆM (VOIE)

## 1. Cấu hình môi trường và khả năng tái chạy
- **Runtime thực thi**: `Node.js v22.22.1` (ES Modules, **không phụ thuộc thư viện ngoài** — zero external dependencies, tái chạy trực tiếp offline).
- **Cấu hình thực nghiệm & dữ liệu**:
  - [package.json](file:///c:/Users/Admin/Downloads/voie/package.json) (`engines.node >= 22.0.0`, các script `data:prepare`, `experiments:run`, `test`, `all`)
  - [data_config.json](file:///c:/Users/Admin/Downloads/voie/configs/data_config.json) (`random_seed = 20261128`)
  - [experiments.json](file:///c:/Users/Admin/Downloads/voie/configs/experiments.json)
- **Tệp kết quả & trọng số đã lưu**:
  - Trọng số mô hình NER đã huấn luyện: [trained_ner_model.json](file:///c:/Users/Admin/Downloads/voie/experiments/results/trained_ner_model.json)
  - Tổng hợp chỉ số JSON: [metrics_summary.json](file:///c:/Users/Admin/Downloads/voie/experiments/results/metrics_summary.json)
  - Chi tiết theo từng nhãn: [metrics_per_label.csv](file:///c:/Users/Admin/Downloads/voie/experiments/results/metrics_per_label.csv)
  - Chi tiết theo từng nhóm tình huống: [metrics_by_slice.csv](file:///c:/Users/Admin/Downloads/voie/experiments/results/metrics_by_slice.csv)
  - Dự đoán trên tập kiểm thử độc lập: [predictions_test_independent.jsonl](file:///c:/Users/Admin/Downloads/voie/experiments/results/predictions_test_independent.jsonl)
  - Mẫu lỗi chi tiết: [error_samples.json](file:///c:/Users/Admin/Downloads/voie/experiments/results/error_samples.json)

### Lệnh tái chạy toàn bộ từ đầu
```powershell
npm run all
# Hoặc chạy từng bước:
node scripts/prepare_data.mjs
node scripts/run_experiments.mjs
node --test tests/run_tests.mjs
# Chạy thử trích xuất cho 1 tin nhắn bất kỳ:
node scripts/demo_infer.mjs "cho minh 2 ao thun den size L, giao 15 le loi q1"
```

---

## 2. Các phương pháp được triển khai

### 2.1. Baseline (`M1_baseline_regex` — [baseline_regex.mjs](file:///c:/Users/Admin/Downloads/voie/src/models/baseline_regex.mjs))
- Dùng tập biểu thức chính quy (Regex) cho `PHONE`, `PRICE_NOTE`, `QTY`, `ATTR_SIZE`, `TIME`, từ khóa dẫn cho `ADDR` và `NAME`, kết hợp tra khớp chính xác (có dấu và không dấu) theo danh mục cho `ITEM` và `ATTR_COLOR`.
- Chọn lọc tham lam không chồng lấn theo độ ưu tiên, sau đó chuẩn hóa với `fuzzy = false`.
- **Hạn chế dự kiến**: Không học ngữ cảnh chuỗi nên dễ bỏ sót `ADDR`/`NAME` khi đảo trật tự câu hoặc gặp từ dẫn mới; không xử lý lỗi gõ nhẹ; dễ nhầm ranh giới khi thiếu dấu.

### 2.2. Hướng cải tiến 1 (`M2_ner_perceptron` — [ner_perceptron.mjs](file:///c:/Users/Admin/Downloads/voie/src/models/ner_perceptron.mjs))
- Mô hình **Averaged Structured Perceptron gắn nhãn chuỗi BIO** (19 nhãn: `O`, `B-*`, `I-*` cho 9 thực thể) kết hợp **giải mã Viterbi** bảo đảm chuyển trạng thái BIO hợp lệ (`O` không chuyển trực tiếp sang `I-X`, `B-X` không chuyển sang `I-Y`).
- Huấn luyện hoàn toàn trên tập `train` (`380` mẫu, `12` epoch, `learning_rate = 1.0`, `shuffle_seed = 20261128`, thời gian huấn luyện `1448 ms`), áp dụng trung bình hóa tham số Polyak-Ruppert để tăng khả năng tổng quát hóa.
- Đặc trưng tại mỗi token `i`: dạng thường và dạng không dấu (`ascii`), prefix/suffix 2–3 ký tự, hình thái token (`shape`), trạng thái có dấu, cửa sổ ngữ cảnh `[-2, -1, +1, +2]`, bigram biên, cùng các chỉ báo từ vựng mềm (soft cue) từ danh mục.

### 2.3. Hướng cải tiến 2 (`M3_hybrid_ner_norm` — [hybrid_extractor.mjs](file:///c:/Users/Admin/Downloads/voie/src/models/hybrid_extractor.mjs) + [normalizer.mjs](file:///c:/Users/Admin/Downloads/voie/src/models/normalizer.mjs))
Là pipeline hoàn chỉnh kết hợp mô hình chuỗi **`M2_ner_perceptron`** với 3 lớp cải tiến chuyên biệt cho bài toán:
1. **Hậu xử lý giải nhập nhằng theo ngữ cảnh (Context Disambiguation)**:
   - Loại bỏ dấu câu thừa ở biên span (`ADDR`, `NAME`, `PHONE`).
   - Chống xung đột đồng âm không dấu: không nhận cụm `"ad len"` trước `"don"` (`lên đơn`) là `ITEM` (`áo len`).
   - Ràng buộc `PRICE_NOTE` phải có đơn vị tiền tệ (`k`, `nghìn`, `ngàn`, `đ`, `vnd`), `TIME` phải chứa dấu hiệu thời gian hợp lệ, `QTY` không đứng ngay trước đơn vị tiền hoặc `"lớp"`, size đơn ký tự (`m`, `c`) phải có ngữ cảnh size/dấu phẩy.
   - Khi một trường có nhiều span ứng viên, ưu tiên ứng viên `FOUND`/`OUT_OF_CATALOG` thay vì nhiễu `AMBIGUOUS`.
2. **Chuẩn hóa chịu lỗi gõ nhẹ (Fuzzy Catalog Normalizer)**:
   - Dùng khoảng cách **Damerau-Levenshtein $\le 1$** cho các từ từ 3 ký tự trở lên (xử lý được lỗi gõ lặp ký tự như `"ao thunn"`, `"hoddie"` và đảo vị trí ký tự như `"trnag"`, `"xma"`, `"sie"`). Chỉ ánh xạ khi duy nhất 1 giá trị chuẩn có khoảng cách nhỏ nhất; nếu nhập nhằng vẫn giữ `AMBIGUOUS`.
3. **Bổ sung hồi quy cấu trúc chính xác cao & Hard Constraints**:
   - Chỉ bổ sung từ regex cho `PHONE`, `PRICE_NOTE`, hoặc `ADDR` có từ dẫn rõ ràng khi mô hình chuỗi bỏ sót hoàn toàn `ADDR` và không chồng lấn span đã có.
   - Bảo đảm nguyên tắc: thiếu `QTY` $\to$ `null` (`MISSING`), `ADDR` giữ nguyên văn bản gốc, ngoài danh mục $\to$ `OUT_OF_CATALOG`.

---

## 3. Bảng kết quả thực nghiệm tổng thể

### 3.1. So sánh trên tập Kiểm thử độc lập (`test_independent` — 120 mẫu chưa từng thấy)

| Phương pháp | Span Precision | Span Recall | Span Micro-F1 | Span Macro-F1 | Norm EM | Status Acc | Record EM | Missing F1 | Ambig/OOC F1 | False Fill Rate |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `M1_baseline_regex` | 90.78% | 79.16% | 84.57% | 83.47% | 78.19% | 87.78% | 22.50% | 84.49% | 91.53% | 0.00% |
| `M2_ner_perceptron` | 87.08% | 91.83% | 89.39% | 91.15% | 91.36% | 96.76% | 66.67% | 97.86% | 69.23% | 0.87% |
| **`M3_hybrid_ner_norm`** | **92.67%** | **93.05%** | **92.86%** | **94.12%** | **94.62%** | **98.80%** | **77.50%** | **98.30%** | **96.43%** | **0.00%** |

### 3.2. So sánh trên `val` (110 mẫu) và `test_internal` (110 mẫu)

| Phương pháp | Tập dữ liệu | Span Micro-F1 | Span Macro-F1 | Norm EM | Record EM | False Fill Rate |
|---|---|---:|---:|---:|---:|---:|
| `M1_baseline_regex` | `val` | 86.69% | 86.66% | 80.17% | 21.82% | 0.80% |
| `M2_ner_perceptron` | `val` | 98.38% | 98.74% | 97.36% | 89.09% | 0.00% |
| `M3_hybrid_ner_norm` | `val` | **98.58%** | **98.90%** | **99.58%** | **97.27%** | **0.00%** |
| `M1_baseline_regex` | `test_internal` | 84.27% | 85.10% | 80.75% | 31.82% | 0.00% |
| `M2_ner_perceptron` | `test_internal` | 97.91% | 98.48% | 97.41% | 89.09% | 0.00% |
| `M3_hybrid_ner_norm` | `test_internal` | **97.91%** | **98.48%** | **99.71%** | **98.18%** | **0.00%** |

---

## 4. Kết quả chi tiết trên `test_independent`

### 4.1. Theo từng nhãn thực thể (Span F1)

| Nhãn | `M1_baseline_regex` | `M2_ner_perceptron` | `M3_hybrid_ner_norm` | Ghi chú |
|---|---:|---:|---:|---|
| `ITEM` | 88.62% | 83.40% | **91.21%** | `M3` sửa lỗi `"ad len don"` bị nhận nhầm thành `ITEM` |
| `ATTR_COLOR` | 85.95% | 89.08% | **90.83%** | Tăng Precision từ 90.27% lên 92.04% |
| `ATTR_SIZE` | **100.00%** | **100.00%** | **100.00%** | Cả 3 phương pháp đạt 100% span |
| `QTY` | 83.33% | 85.34% | **91.24%** | Giảm False Positive và tránh nhầm số nhà sau `"ship"` |
| `NAME` | 33.33% | **86.24%** | **86.24%** | Mô hình chuỗi vượt trội +52.91 điểm % so với Regex |
| `PHONE` | **100.00%** | 97.44% | **100.00%** | `M3` thu hồi 100% định dạng SĐT (dấu `.`, `-`, khoảng trắng) |
| `ADDR` | 60.00% | 84.12% | **87.55%** | `M3` khôi phục và nối trọn vẹn cụm địa chỉ dài ở cuối câu |
| `TIME` | **100.00%** | **100.00%** | **100.00%** | Chuẩn hóa chính xác `"ch mai"`, `"trc 5h ch"` |
| `PRICE_NOTE` | **100.00%** | 94.74% | **100.00%** | Phân biệt hoàn toàn với `QTY` và `PHONE` |

### 4.2. Theo từng nhóm tình huống (Slice trên `test_independent`)

| Nhóm tình huống | Số mẫu | `M1` Span F1 | `M2` Span F1 | `M3` Span F1 | `M1` Norm EM | `M2` Norm EM | `M3` Norm EM |
|---|---:|---:|---:|---:|---:|---:|---:|
| `accented` | 24 | 84.38% | 86.08% | **92.91%** | 80.32% | 88.30% | **92.02%** |
| `unaccented` | 20 | 88.80% | **93.58%** | **93.58%** | 79.85% | **91.79%** | **91.79%** |
| `abbreviation` | 20 | 91.25% | 93.33% | **100.00%** | 85.00% | **99.29%** | **99.29%** |
| `missing_fields` | 16 | 89.66% | 90.91% | **95.00%** | 86.67% | 95.00% | **100.00%** |
| `ambiguous` | 12 | **84.62%** | 69.23% | 69.23% | 94.44% | **100.00%** | **100.00%** |
| `out_of_catalog` | 12 | 72.53% | **88.42%** | **88.42%** | 58.33% | **88.89%** | **88.89%** |
| `typo` | 8 | 55.81% | 89.66% | **91.23%** | 44.64% | 64.29% | **87.50%** |
| `price_note` | 8 | 86.87% | **98.21%** | **98.21%** | 76.79% | **100.00%** | **100.00%** |

---

## 5. Phân tích lỗi & Kiểm định tự động
1. **Tác động rõ rệt của hướng cải tiến**:
   - Từ `M1` $\to$ `M2`: Span Micro-F1 trên tập độc lập tăng từ `84.57%` lên `89.39%`, Record EM tăng vọt từ `22.50%` lên `66.67%` nhờ mô hình BIO-NER học được ngữ cảnh câu tự do cho `ADDR` và `NAME`.
   - Từ `M2` $\to$ `M3`: Span Micro-F1 tăng tiếp lên `92.86%` (`+3.47` điểm %), `Norm EM` trên nhóm `typo` tăng từ `64.29%` lên `87.50%` (`+23.21` điểm %), `Ambig/OOC F1` tăng từ `69.23%` lên `96.43%`, Record EM đạt `77.50%`, và **False Fill Rate giảm về `0.00%`** trên cả 3 tập (`val`, `test_internal`, `test_independent`).
2. **Các lỗi còn tồn đọng trên `test_independent`** (xem thêm tại [error_samples.json](file:///c:/Users/Admin/Downloads/voie/experiments/results/error_samples.json)):
   - **Tách nhầm địa chỉ dài nhiều dấu phẩy thành `NAME`**: Ví dụ `"90 Lạch Tray, Ngô Quyền, Hải Phòng"` — cụm tỉnh/thành cuối (`"Hải Phòng"`) hoặc `"Nguyễn Thị Minh Khai"` ở một số mẫu địa chỉ đứng trước `"dùm <NAME>"` có thể bị mô hình nhầm một phần sang `NAME` vì hình thái viết hoa giống tên người.
   - **Từ ghép mơ hồ trên nhóm `ambiguous`**: Cụm `"cái áo"` đôi khi bị mô hình gán nhãn chỉ vào `"áo"` (lệch ranh giới span nên tính là 1 FP + 1 FN ở mức span dù `Norm EM` và `Record EM` vẫn đạt `100%`).
   - **Lỗi gõ nhiều hơn 1 ký tự hoặc biến thể kép trên tên dòng sản phẩm dài**: Có thể cải thiện ở bước sau bằng cách mở rộng dữ liệu huấn luyện có nhiễu gõ nhẹ hoặc kết hợp bộ phân tách cụm địa chỉ Việt Nam nhẹ (vẫn tuân thủ nguyên tắc không tự sửa/bổ sung cấp hành chính).
3. **Kiểm định tự động (`tests/run_tests.mjs`)**: Toàn bộ `5/5` kiểm thử đơn vị và tích hợp đều đạt (`stripAccents`, bảo toàn offset khi làm sạch, ranh giới token, kiểm tra QA không rò rỉ dữ liệu, và tuân thủ Hard Constraints trên `M3`).
