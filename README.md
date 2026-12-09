# VOIE Backend (Spring Boot Modular Skeleton + Auth Starter)

## Mô tả
Backend Spring Boot cho **VOIE Portal**, tổ chức theo kiến trúc Layered Monolith chuẩn **WH-BE (WareHouseSystem-BE)** với phần **Authentication / RBAC / Health** hoạt động hoàn chỉnh và đầy đủ **14 nhóm module nghiệp vụ ở trạng thái khung (skeleton)** sẵn sàng phát triển tiếp:

- **Hoạt động thật**:
  - Xác thực JWT Stateless + RBAC Permissions (`@PreAuthorize` + Redis Permission Cache)
  - Đăng nhập (`/login`), Đăng xuất kèm thu hồi token Redis (`/logout` + `jwt:blacklist`), Làm mới token (`/refresh-token`), Đăng ký (`/register`), Đổi mật khẩu (`/change-password`), Kiểm tra quyền (`/my-permissions`, `/check-permission`)
  - Rate Limiting phân tán (`RateLimitFilter` + Bucket4j + Redisson)
  - Kiểm tra sức khỏe hệ thống (`/api/v1/health`)
- **Module Skeleton đã định hình đủ lớp (Migration + Entity + Repository + DTO + Service + Controller)**:
  - Extraction (`ExtractionController`), LLM Assistant (`LlmController`), Reference Data (`ReferenceDataController`)
  - Catalog (`CatalogController`), Catalog Variants (`CatalogVariantController`)
  - Draft Orders (`DraftOrderController`), Customers CRM (`CustomerController`)
  - Sale Posts (`SalePostController`), Facebook Webhook (`FacebookWebhookController`), Channels (`ChannelConfigController`), Conversations Inbox (`ConversationController`)
  - User Management (`UserController`), RBAC Matrix (`RbacController`)
  - Operational Reports (`ReportController`), Audit Logs (`AuditLogController`), HITL Feedback (`HitlFeedbackController`)

## Công nghệ sử dụng
- **Java 21** & **Spring Boot 3.5.9**
- **MySQL 8.0** + **Flyway** (`V20261207_01..03`, `V20261208_01`) + **Spring Data JPA** (test dùng **H2 `MODE=MySQL`**)
- **Redis 7** + **Spring Session** + **Redisson** + **Bucket4j 8.3.0**
- **Spring Security** + **JWT (`jjwt 0.11.5`, HS512)**
- **SpringDoc OpenAPI 2.8.0** (Swagger UI) & **Actuator / Prometheus**

## Cài đặt và chạy

### 1. Cấu hình môi trường
Copy file `.env.example` thành `.env` (chú ý chỉnh `MYSQL_PORT=3307` nếu máy đang có MySQL khác ở cổng `3306`):
```powershell
copy .env.example .env
```
`application.yml` đã cấu hình `spring.config.import: optional:file:.env[.properties]` nên Spring Boot tự đọc `.env` khi khởi chạy.

### 2. Khởi động MySQL & Redis bằng Docker Compose
```powershell
docker compose up -d
docker compose ps
```

### 3. Chạy kiểm thử (Auth, Security, RateLimit & Flyway Schema)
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
- Kiến trúc tổng quan: [docs/00-system-overview.md](docs/00-system-overview.md), [docs/01-module-map.md](docs/01-module-map.md), [docs/02-api-inventory.md](docs/02-api-inventory.md)
