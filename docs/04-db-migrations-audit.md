# VOIE Backend — Flyway Database Migrations Audit

## 1) Migration Strategy
- Công cụ: **Flyway** (`classpath:db/migration`), cấu hình `baseline-on-migrate: true`, `validate-on-migrate: true`.
- Tương thích chéo **MySQL 8.0** (runtime) và **H2 `MODE=MySQL`** (test) với `spring.jpa.hibernate.ddl-auto=validate`:
  - Sử dụng `CHAR(36)` cho khóa chính/khóa ngoại UUID.
  - Sử dụng `VARCHAR` cho các cột enum (`status`, `action`, `label`, `quantity_status`, `sku_status`) thay cho cú pháp MySQL-only `ENUM(...)` để kiểm thử tự động chạy trực tiếp Flyway + `ddl-auto: validate`.
  - Sử dụng `TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)` cho `created_at` / `updated_at`.

## 2) Inventory of Migrations

| Version | File | Description |
|---|---|---|
| `20261207_01` | `V20261207_01__init_voie_schema.sql` | Tạo 13 bảng: RBAC (`accounts`, `roles`, `account_roles`, `permissions`, `role_permissions`, `user_profiles`), Catalog (`categories`, `products`, `catalog_colors`, `catalog_sizes`), Draft Orders (`draft_orders`, `draft_order_items`, `order_evidence_spans`) + các index tối ưu truy vấn. |
| `20261207_02` | `V20261207_02__seed_rbac_and_catalog.sql` | Seed 2 roles (`ADMIN`, `USER`), 8 permissions, 2 tài khoản mẫu (`admin`, `staff`), 7 nhóm áo (`CAT-AT`..`CAT-BL`), 20 SKU áo (`AT-01`..`BL-02`), 11 màu chuẩn + 2 nhóm màu mơ hồ, 6 size chuẩn + 1 nhóm size mơ hồ. |
| `20261207_03` | `V20261207_03__add_sale_posts_and_comments.sql` | Tạo 2 bảng `sale_posts`, `post_comments`; seed thêm 3 permissions (`PERM_POST_READ`, `PERM_POST_WRITE`, `PERM_COMMENT_WRITE`) và 3 bài đăng bán áo mẫu (`POST-AT01`, `POST-HD01`, `POST-SM01`). |
