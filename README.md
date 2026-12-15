# VOIE Backend (Spring Boot + Pancake AI + M3 Hybrid Extraction)

## Mô tả
Backend Spring Boot cho **VOIE Portal**, tổ chức theo kiến trúc Layered Monolith chuẩn **WH-BE (WareHouseSystem-BE)**, với **VOIE – Pancake AI (`/workbench`)** là module trung tâm kết nối Hội thoại Pancake, Trợ lý LLM & CSKH, AI trích xuất M3 và Đơn hàng nháp HITL:

- **Các module hoạt động đầy đủ**:
  - **Auth + RBAC + Rate Limiting**: JWT Stateless (`/login`, `/logout` kèm blacklist Redis, `/refresh-token`, `/register`, `/change-password`, `/my-permissions`, `@PreAuthorize`, Bucket4j + Redisson).
  - **Catalog & Biến thể giá/tồn kho**: Quản lý danh mục áo (`CAT-AT`..`CAT-BL`), 20 SKU, màu sắc & size chuẩn/mơ hồ (`CatalogController`), phân loại biến thể, giá bán VNĐ & tồn kho (`CatalogVariantController`).
  - **Pancake AI Workspace (`ConversationController`, `LlmController`, `ExtractionController`)**:
    - Quản lý phiên hội thoại lưu DB (`/api/v1/conversations-inbox/**`) kèm tạo hội thoại demo, `unread_count`, và endpoint hợp nhất `POST /{id}/ai-assist`.
    - **Trợ lý LLM & CSKH (`/api/v1/llm/**`)**: hiểu ý định khách hàng, tư vấn sản phẩm từ Catalog, tóm tắt hội thoại, gợi ý trả lời CSKH và chuẩn hóa teencode kèm Offset Alignment Map (`Gemini` / `OpenAI` / `offline_fallback` kèm `LlmOutputGuard` chống bịa SĐT). LLM chỉ hỗ trợ giao tiếp, không tự chốt/tạo đơn.
    - **AI trích xuất M3 duy nhất (`M3_hybrid_ner_norm`)**: trích xuất 9 trường thực thể, tách đa biến thể, theo dõi đổi ý nhiều lượt (`override_history`), phát hiện hủy đơn (`CANCEL_INTENT`).
  - **Đơn hàng nháp & Khách hàng CRM (`DraftOrderController`, `CustomerController`)**: Tạo đơn nháp liên kết hội thoại nguồn (`source_conversation_id`), duyệt `CONFIRMED`/`REJECTED`/`CANCELLED` kèm `@Version`, trừ/hoàn tồn biến thể an toàn, tự động cập nhật hồ sơ khách quen CRM.
  - **Bài đăng Bán áo & Bình luận AI (`SalePostController`)**: Quản lý bài đăng gắn SKU Catalog, phân loại ý định bình luận (`ORDER_INTENT`, `PRODUCT_INQUIRY`, `OUT_OF_CATALOG`, `GENERAL_CHAT`), kế thừa sản phẩm từ bài đăng, gộp bình luận nối tiếp vào đơn nháp chưa chốt và duyệt/gửi phản hồi AI.
  - **Kênh bán & Webhook Facebook (`ChannelConfigController`, `FacebookWebhookController`)**: Lưu cấu hình Fanpage (mask `access_token`), kiểm tra `hub.verify_token`, xác thực HMAC-SHA256 `X-Hub-Signature-256` (`MessageDigest.isEqual`) và chống tạo đơn trùng theo `external_comment_id`.
- **Các module khung mở rộng**: `UserController`, `RbacController`, `ReportController`, `AuditLogController`, `HitlFeedbackController`.

## Công nghệ sử dụng
- **Java 21** & **Spring Boot 3.5.9**
- **MySQL 8.0** + **Flyway** (`V20261207_01..03`, `V20261208_01`, `V20261209_01`, `V20261215_01`) + **Spring Data JPA** (`ddl-auto: validate`, test dùng **H2 `MODE=MySQL`**)
- **Redis 7** + **Spring Session** + **Redisson** + **Bucket4j 8.3.0**
- **Spring Security** + **JWT (`jjwt 0.11.5`, HS512)**
- **SpringDoc OpenAPI 2.8.0** (Swagger UI) & **Actuator / Prometheus**

## Cài đặt và chạy

### 1. Cấu hình môi trường
Copy file `.env.example` thành `.env` (chú ý `MYSQL_PORT=3307` nếu máy đang có MySQL khác ở cổng `3306`; tùy chọn thêm `GEMINI_API_KEY` / `OPENAI_API_KEY` nếu muốn bật LLM ngoài — không có key hệ thống vẫn chạy 100% với `offline_fallback`):
```powershell
copy .env.example .env
```

### 2. Khởi động MySQL & Redis bằng Docker Compose
```powershell
docker compose up -d
docker compose ps
```

### 3. Chạy kiểm thử (H2 in-memory `test` profile)
```powershell
.\mvnw.cmd test
```

### 4. Chạy ứng dụng Spring Boot
```powershell
.\mvnw.cmd spring-boot:run
```

## Truy cập & Tài liệu
- **API Base URL**: `http://localhost:8080/api/v1`
- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **Health**: `http://localhost:8080/api/v1/health`
- **Tài khoản mẫu (`V20261207_02`)**: `admin / Admin@123` (`ADMIN`), `staff / Staff@123` (`USER`) — chi tiết tại [docs/RBAC_TEST_ACCOUNTS.md](docs/RBAC_TEST_ACCOUNTS.md)
- Kiến trúc & Database: [docs/00-system-overview.md](docs/00-system-overview.md), [docs/01-module-map.md](docs/01-module-map.md), [docs/02-api-inventory.md](docs/02-api-inventory.md), [docs/14-database-schema-documentation.md](docs/14-database-schema-documentation.md)
