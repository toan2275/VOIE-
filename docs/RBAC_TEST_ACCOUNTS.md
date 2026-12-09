# RBAC Test Accounts & Permissions — VOIE Backend

Các tài khoản và quyền dưới đây được seed tự động bởi Flyway migration `V20261207_02__seed_rbac_and_catalog.sql` và `V20261207_03__add_sale_posts_and_comments.sql`.

## 1) Tài khoản mẫu (Môi trường Dev / Test)

| Username | Password | Role | Mô tả |
|---|---|---|---|
| `admin` | `Admin@123` | `ADMIN` | Toàn quyền hệ thống (quản trị + cập nhật catalog + trích xuất + duyệt đơn) |
| `staff` | `Staff@123` | `USER` | Nhân viên chốt đơn (trích xuất đơn, LLM, tạo & duyệt đơn nháp; không được sửa catalog) |

> **Lưu ý bảo mật**: Đổi mật khẩu hoặc vô hiệu hóa các tài khoản seed mẫu trước khi triển khai production thực tế.

## 2) Ma trận phân quyền (`PERM_<RESOURCE>_<ACTION>`)

| Permission Code | Resource | Action | `ADMIN` | `USER` |
|---|---|---|---|---|
| `PERM_CATALOG_READ` | `CATALOG` | `READ` | ✅ | ✅ |
| `PERM_CATALOG_UPDATE` | `CATALOG` | `UPDATE` | ✅ | ❌ |
| `PERM_ORDER_READ` | `ORDER` | `READ` | ✅ | ✅ |
| `PERM_ORDER_CREATE` | `ORDER` | `CREATE` | ✅ | ✅ |
| `PERM_ORDER_REVIEW` | `ORDER` | `UPDATE` | ✅ | ✅ |
| `PERM_ORDER_EXTRACT` | `ORDER` | `WRITE` | ✅ | ✅ |
| `PERM_USER_READ` | `USER` | `READ` | ✅ | ❌ |
| `PERM_ADMIN_MANAGE` | `ADMIN` | `UPDATE` | ✅ | ❌ |
| `PERM_POST_READ` | `POST` | `READ` | ✅ | ✅ |
| `PERM_POST_WRITE` | `POST` | `WRITE` | ✅ | ❌ |
| `PERM_COMMENT_WRITE` | `COMMENT` | `WRITE` | ✅ | ✅ |
