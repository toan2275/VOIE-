# VOIE Backend (Vietnamese Order Information Extraction)

## Mô tả
Hệ thống Backend Spring Boot cho **VOIE** — Trích xuất thông tin đơn hàng áo từ tin nhắn tiếng Việt đa lượt kiểu Pancake, cấu trúc chuẩn doanh nghiệp theo kiến trúc **WH-BE (WareHouseSystem-BE)**:
- Xác thực JWT Stateless + RBAC Permissions (`@PreAuthorize`) + Cache Redis
- Rate Limiting phân tán (`RateLimitFilter` + Bucket4j + Redisson)
- Trích xuất đơn hàng 3 phương pháp (`M1_baseline_regex`, `M2_ner_perceptron` BIO-Viterbi, `M3_hybrid_ner_norm` với Damerau-Levenshtein $\le 1$)
- Gộp hội thoại đa lượt (`MultiTurnMerger`: đổi ý với lịch sử ghi đè, mua thêm nhiều dòng áo, phát hiện xung đột)
- Trợ lý LLM (Gemini / OpenAI qua `WebClient` + `offline_fallback` chuẩn hóa tiếng bồi & gợi ý câu hỏi CSKH)
- Quản lý bài đăng bán áo & AI tự động trả lời bình luận khách hàng (API nội bộ + sẵn sàng Facebook Page Webhook, tự động tạo/cập nhật `DraftOrder` theo chuỗi bình luận)
- Quản lý Catalog (7 nhóm áo, 20 SKU chuẩn, màu sắc, kích cỡ) & Lưu/duyệt đơn hàng nháp (`PENDING_REVIEW` -> `CONFIRMED` / `REJECTED`)

## Công nghệ sử dụng
- **Java 21** & **Spring Boot 3.5.9**
- **MySQL 8.0** + **Flyway** + **Spring Data JPA** (test dùng **H2 `MODE=MySQL`**)
- **Redis 7** + **Spring Session** + **Redisson** + **Bucket4j 8.3.0**
- **Spring Security** + **JWT (`jjwt 0.11.5`, HS512)**
- **Spring WebFlux (`WebClient`)** cho tích hợp Gemini / OpenAI LLM
- **SpringDoc OpenAPI 2.8.0** (Swagger UI) & **Actuator / Prometheus**

## Yêu cầu hệ thống
- Java 21 trở lên
- Maven 3.9+ (hoặc dùng `mvnw.cmd` / `./mvnw`)
- Docker & Docker Compose (để chạy MySQL 8 và Redis 7)

## Cài đặt và chạy

### 1. Cấu hình môi trường
Copy file `.env.example` thành `.env` và cập nhật các biến nếu cần:
```powershell
copy .env.example .env
```

### 2. Khởi động MySQL & Redis bằng Docker Compose
```powershell
docker compose up -d
docker compose ps
```

### 3. Chạy kiểm thử (H2 + Flyway)
```powershell
.\mvnw.cmd test
```

### 4. Chạy ứng dụng Spring Boot
```powershell
.\mvnw.cmd spring-boot:run
```
Hoặc build JAR:
```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target/voie-0.0.1-SNAPSHOT.jar
```

## Truy cập các dịch vụ & tài liệu
- **API Base URL**: http://localhost:8080/api/v1
- **Swagger UI**: http://localhost:8080/swagger-ui.html
- **OpenAPI Spec**: http://localhost:8080/v3/api-docs
- **Actuator Health**: http://localhost:8080/actuator/health
- **Prometheus Metrics**: http://localhost:8080/actuator/prometheus

## Tài liệu dự án (`docs/`)
- [00-system-overview.md](docs/00-system-overview.md) — Tổng quan kiến trúc Backend VOIE
- [01-module-map.md](docs/01-module-map.md) — Bản đồ module & package
- [02-api-inventory.md](docs/02-api-inventory.md) — Danh mục REST API đầy đủ
- [03-security-audit.md](docs/03-security-audit.md) — Kiến trúc bảo mật JWT, RBAC & CORS
- [04-db-migrations-audit.md](docs/04-db-migrations-audit.md) — Tài liệu Flyway migrations
- [05-redis-ratelimit-audit.md](docs/05-redis-ratelimit-audit.md) — Redis cache, session & Bucket4j rate limit
- [14-database-schema-documentation.md](docs/14-database-schema-documentation.md) — Đặc tả cơ sở dữ liệu
- [RBAC_TEST_ACCOUNTS.md](docs/RBAC_TEST_ACCOUNTS.md) — Tài khoản mẫu & phân quyền kiểm thử
- Tài liệu dữ liệu & thực nghiệm từ VOIE:
  - [02-mo-ta-du-lieu.md](docs/02-mo-ta-du-lieu.md)
  - [03-huong-dan-gan-nhan.md](docs/03-huong-dan-gan-nhan.md)
  - [04-danh-sach-tap-du-lieu.md](docs/04-danh-sach-tap-du-lieu.md)
  - [05-bao-cao-thuc-nghiem.md](docs/05-bao-cao-thuc-nghiem.md)
  - [06-khao-sat-pancake.md](docs/06-khao-sat-pancake.md)
