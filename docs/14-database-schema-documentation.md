# Database Schema Documentation — VOIE Backend

## 1. Tổng quan Database
- **Database Engine**: MySQL 8.0 (Test: H2 `MODE=MySQL`)
- **Charset / Collation**: `utf8mb4` / `utf8mb4_unicode_ci`
- **Migration Tool**: Flyway (`src/main/resources/db/migration`)
- **Số lượng bảng**: 15 bảng (chưa tính bảng metadata `flyway_schema_history` của Flyway)

## 2. Danh sách bảng

### 2.1. Module Authentication & RBAC
| # | Tên bảng | Mô tả |
|---|---|---|
| 1 | `accounts` | Tài khoản đăng nhập (`username`, `password`, `status`) |
| 2 | `roles` | Vai trò (`ADMIN`, `USER`, `is_default`) |
| 3 | `account_roles` | Liên kết `accounts` - `roles` |
| 4 | `permissions` | Danh mục quyền hạn (`code`, `resource`, `action`) |
| 5 | `role_permissions` | Liên kết `roles` - `permissions` |
| 6 | `user_profiles` | Hồ sơ người dùng (`account_id`, `first_name`, `last_name`, `email`, `phone_number`) |

### 2.2. Module Shirt Catalog
| # | Tên bảng | Mô tả |
|---|---|---|
| 7 | `categories` | 7 nhóm áo (`CAT-AT`..`CAT-BL`) + `aliases_json` |
| 8 | `products` | 20+ mã SKU áo (`AT-01`..`BL-02`) + `aliases_json`, `is_active` |
| 9 | `catalog_colors` | 11 màu chuẩn + nhóm màu mơ hồ (`is_ambiguous`, `ambiguous_reason`) |
| 10 | `catalog_sizes` | 6 kích cỡ (`S`..`FREESIZE`) + nhóm size mơ hồ |

### 2.3. Module Draft Orders & Evidence Spans
| # | Tên bảng | Mô tả |
|---|---|---|
| 11 | `draft_orders` | Đơn hàng nháp (`order_code`, `raw_message`, `customer_name`, `phone`, `shipping_address`, `delivery_time`, `price_note`, `status`, `version`) |
| 12 | `draft_order_items` | Các dòng áo trong đơn (`sku`, `category_code`, `raw_product_text`, `quantity`, `quantity_status`, `color`, `size`, `sku_status`) |
| 13 | `order_evidence_spans` | Tọa độ bằng chứng `[start_offset, end_offset)` và `span_text` trên tin nhắn gốc |

### 2.4. Module Sale Posts & AI Comment Auto-Reply
| # | Tên bảng | Mô tả |
|---|---|---|
| 14 | `sale_posts` | Bài đăng bán áo (`post_code`, `external_post_id`, `platform`, `product_id`, `title`, `content`, `price_vnd`, `auto_reply_enabled`, `auto_create_order_enabled`, `status`) |
| 15 | `post_comments` | Bình luận khách hàng & câu trả lời tự động AI (`sale_post_id`, `parent_comment_id`, `draft_order_id`, `external_comment_id`, `intent`, `reply_status`, `ai_reply_text`, `ai_provider_used`, `fb_reply_comment_id`) |
