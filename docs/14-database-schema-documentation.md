# Database Schema Documentation — VOIE Backend

## 1. Tổng quan Database
- **Database Engine**: MySQL 8.0 (Test: H2 `MODE=MySQL`)
- **Charset / Collation**: `utf8mb4` / `utf8mb4_unicode_ci`
- **Migration Tool**: Flyway (`src/main/resources/db/migration`, `V20261207_01` → `V20261215_01`)
- **Số lượng bảng**: 22 bảng nghiệp vụ (chưa tính bảng metadata `flyway_schema_history` của Flyway)

## 2. Danh sách bảng theo phân hệ

### 2.1. Authentication & RBAC
| # | Tên bảng | Mô tả |
|---|---|---|
| 1 | `accounts` | Tài khoản đăng nhập (`username`, `password`, `status`) |
| 2 | `roles` | Vai trò (`ROLE_ADMIN`, `ROLE_USER`, `is_default`) |
| 3 | `account_roles` | Liên kết `accounts` - `roles` |
| 4 | `permissions` | Danh mục quyền hạn (`code`, `resource`, `action`; gồm `PERM_ORDER_EXTRACT` cho M3 + LLM + Pancake AI) |
| 5 | `role_permissions` | Liên kết `roles` - `permissions` |
| 6 | `user_profiles` | Hồ sơ người dùng (`account_id`, `first_name`, `last_name`, `email`, `phone_number`) |

### 2.2. Shirt Catalog & Variants (Module 1)
| # | Tên bảng | Mô tả |
|---|---|---|
| 7 | `categories` | 7 nhóm áo (`CAT-AT`..`CAT-BL`) + `aliases_json` |
| 8 | `products` | 20+ mã SKU áo (`AT-01`..`BL-02`) + `aliases_json`, `is_active` |
| 9 | `catalog_colors` | 11 màu chuẩn + 2 nhóm màu mơ hồ (`is_ambiguous`, `ambiguous_reason`) |
| 10 | `catalog_sizes` | 6 kích cỡ chuẩn (`S`..`FREESIZE`) + 1 nhóm size mơ hồ |
| 11 | `product_variants` | Biến thể `SKU × Màu chuẩn × Size chuẩn` (`variant_sku`, `price_vnd`, `stock_quantity`, `is_active`, ràng buộc unique `(product_id, color_code, size_code)`) |

### 2.3. Pancake AI — Hội thoại Đa kênh + Trợ lý LLM + Trích xuất M3 (Hợp nhất Module 2, 3, 5, 11)
| # | Tên bảng | Mô tả |
|---|---|---|
| 12 | `conversations` | Phiên chat khách hàng trên Pancake AI: `channel` (`PANCAKE`/`FACEBOOK`), `external_thread_id`, `customer_id`, `customer_name`, `status` (`OPEN`, `IN_PROGRESS`, `CONVERTED_TO_ORDER`, `CLOSED`), `assigned_to`, `linked_draft_order_id`, `last_message_at`, `unread_count`, `last_message_preview`, `ai_summary` (LLM tóm tắt), `ai_last_intent` (LLM phân loại câu hỏi/ý định), `ai_suggested_reply` (LLM gợi ý phản hồi CSKH), `last_extracted_json` (snapshot M3 gần nhất) |
| 13 | `conversation_messages` | Lịch sử từng lượt nhắn: `conversation_id`, `sender_type` (`CUSTOMER`/`STAFF`/`SYSTEM`), `sender_name`, `message_text`, `intent`, `external_message_id` (mở rộng Webhook/Pancake API), `is_ai_suggested` (nhân viên dùng gợi ý LLM), `sent_at` |

> **Phân tách trách nhiệm dữ liệu**: Trợ lý **LLM** đọc `conversations` + `conversation_messages` + `products` + `product_variants` để ghi/cập nhật thông tin giao tiếp (`ai_summary`, `ai_last_intent`, `ai_suggested_reply`) và **không tự tạo/xác nhận bản ghi trong `draft_orders`**. Chỉ engine **M3** kết hợp nhân viên xác nhận trên UI mới tạo `draft_orders` và gắn `linked_draft_order_id`.

### 2.4. Draft Orders & Evidence Spans & CRM (Module 6, 7, 8)
| # | Tên bảng | Mô tả |
|---|---|---|
| 14 | `draft_orders` | Đơn hàng nháp (`order_code`, `raw_message`, `customer_name`, `phone`, `shipping_address`, `delivery_time`, `price_note`, `order_note`, `status` [`PENDING_REVIEW`/`CONFIRMED`/`REJECTED`/`CANCELLED`], `extraction_engine`=`M3_hybrid_ner_norm`, `needs_manual_review`, `total_amount_vnd`, `cancel_reason`, `cancelled_by`, `cancelled_at`, `reviewed_by`, `reviewed_at`, `version`) |
| 15 | `draft_order_items` | Các dòng áo trong đơn (`sku`, `variant_id` FK → `product_variants`, `category_code`, `raw_product_text`, `quantity`, `quantity_status`, `color`, `size`, `unit_price_vnd`, `sku_status`) |
| 16 | `order_evidence_spans` | Tọa độ bằng chứng `[start_offset, end_offset)` và `span_text` |
| 17 | `customers` | Danh bạ CRM chuẩn hóa theo SĐT (`customer_code`, `full_name`, `phone`, `default_address`, `tier`, `total_orders`, `note`) |
| 18 | `hitl_feedbacks` | Mẫu sửa sai HITL phục vụ đánh giá và huấn luyện lại M3 (`draft_order_id`, `raw_text`, `engine_used`, `predicted_json`, `corrected_json`, `corrected_fields`, `exported_to_dataset`) |

### 2.5. Sale Posts, Channels & Audit Logs (Module 9, 10, 12)
| # | Tên bảng | Mô tả |
|---|---|---|
| 19 | `sale_posts` | Bài đăng bán áo (`post_code`, `external_post_id`, `platform`, `product_id`, `title`, `content`, `price_vnd`, `auto_reply_enabled`, `auto_create_order_enabled`, `status`) |
| 20 | `post_comments` | Bình luận khách hàng & câu trả lời tự động AI (`sale_post_id`, `parent_comment_id`, `draft_order_id`, `external_comment_id`, `intent`, `reply_status`, `ai_reply_text`, `ai_provider_used`, `fb_reply_comment_id`) |
| 21 | `channel_configs` | Cấu hình kết nối Facebook Fanpage / Pancake Webhook (`platform`, `page_id`, `page_name`, `access_token`, `verify_token`, `webhook_enabled`, `status`) |
| 22 | `audit_logs` | Nhật ký kiểm toán thao tác nhạy cảm (`actor_username`, `module_name`, `action_name`, `entity_type`, `entity_id`, `summary`, `before_json`, `after_json`) |
