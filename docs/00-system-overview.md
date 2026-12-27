# VOIE Backend — System Overview

## 1) Purpose and Architecture Style
- Backend là một ứng dụng Spring Boot Layered Monolith (`com.example.voie.VoieApplication`), cấu trúc đồng bộ theo chuẩn **WareHouseSystem-BE (`WH-BE`)**:
  - **Controller** (`com.example.voie.controller`) — REST endpoints mỏng dưới `/api/v1/**`, chuẩn phản hồi `BaseResponse<T>` / `PageResponse<T>`
  - **Service / Service Impl** (`com.example.voie.service`, `com.example.voie.service.impl`) — phân tách ranh giới nghiệp vụ rõ ràng theo module
  - **NLP & Text Pipeline** (`com.example.voie.nlp`, `com.example.voie.utils`) — `VietnameseTextNormalizer`, `LlmOutputGuard`, `CatalogLexiconMatcher`, `HybridOrderExtractor`, `MultiTurnOrderMerger`
  - **Mapper** (`com.example.voie.mapper`) — chuyển đổi Entity / Request / Response DTO
  - **Repository** (`com.example.voie.repository`) — Spring Data JPA
  - **Entity & DTO** (`com.example.voie.entity`, `com.example.voie.entity.dto`) — `BaseEntity` UUID + audit fields, `@JsonNaming(SnakeCaseStrategy)`

- **Phân ranh AI & Trạng thái Module**:
  - **Hoạt động đầy đủ**:
    - Auth + RBAC + Rate Limiting (`AuthController`, `JwtAuthFilter` + Redis Blacklist + Bucket4j + Redisson)
    - Catalog & Biến thể giá/tồn kho (`CatalogController`, `CatalogVariantController`)
    - **Pancake AI Workspace (`/workbench`) — Trung tâm xử lý khách hàng 4 khu vực**:
      - Quản lý hội thoại Pancake/Chat mô phỏng lưu DB (`ConversationController` `/api/v1/conversations-inbox/**`)
      - Trợ lý LLM & CSKH (`LlmController` `/api/v1/llm/**`): hiểu ý định, chuẩn hóa teencode kèm Offset Alignment Map, tư vấn sản phẩm Catalog, tóm tắt hội thoại, gợi ý phản hồi CSKH (`Gemini` / `OpenAI` / `offline_fallback` an toàn với Guard chống bịa SĐT). **LLM tuyệt đối không tự xác nhận hay tạo đơn hàng (`can_auto_create_order = false`).**
      - AI trích xuất M3 duy nhất (`ExtractionController` `/api/v1/extract`, `/api/v1/extract-turns`, engine `M3_hybrid_ner_norm`): bóc tách thực thể có cấu trúc (`ITEM`, `ATTR_COLOR`, `ATTR_SIZE`, `QTY`, `NAME`, `PHONE`, `ADDR`, `TIME`, `PRICE_NOTE`), phát hiện thiếu/mơ hồ/ngoài catalog, tách đa biến thể, theo dõi đổi ý nhiều lượt và phát hiện ý định hủy đơn (`CANCEL_INTENT`).
    - Quản lý Đơn hàng nháp & HITL + Customers CRM (`DraftOrderController`, `CustomerController`): kiểm duyệt `@Version`, trừ tồn `Math.max(0, stock - qty)` & cảnh báo `[OUT_OF_STOCK_WARNING]` khi chốt, hoàn tồn khi hủy đơn đã chốt, tự động cập nhật hồ sơ khách quen CRM.
    - Bài đăng Bán áo & Bình luận AI (`SalePostController` `/api/v1/posts/**`): gắn SKU Catalog, phân loại ý định bình luận (`ORDER_INTENT`, `PRODUCT_INQUIRY`, `OUT_OF_CATALOG`, `GENERAL_CHAT`), kế thừa ngữ cảnh sản phẩm từ bài đăng, gộp bình luận nối tiếp vào đơn nháp còn thiếu thông tin, sinh & duyệt phản hồi AI (nội bộ / Facebook Graph API).
    - Kênh bán hàng & Webhook Facebook (`ChannelConfigController`, `FacebookWebhookController`): cấu hình Fanpage + che token bảo mật (`EAAG...****7890`), xác minh `hub.verify_token` (`403 FB_002`), xác thực HMAC-SHA256 `X-Hub-Signature-256` chống timing attack (`MessageDigest.isEqual`) và idempotency theo `external_comment_id`.
    - Báo cáo vận hành & Giám sát (`ReportController`, `AuditLogController`): thống kê doanh thu/tỷ lệ chốt/hạng khách hàng CRM/tỷ lệ lỗi trường AI và nhật ký thao tác hệ thống có JSON diff.
    - Quản trị người dùng, Hồ sơ cá nhân & RBAC (`UserController`, `RbacController`): tạo/cập nhật trạng thái tài khoản, xem & cập nhật hồ sơ `/users/me`, gán role, phân quyền ma trận permission và kiểm tra quyền thời gian thực.
    - Dữ liệu HITL AI (`HitlFeedbackController`): tự động thu thập phản hồi sửa sai từ đơn nháp (`hitl_feedbacks`), phân tích trường hay sai và xuất dataset định dạng `.jsonl` để tái huấn luyện.
    - Bảng điểm thực nghiệm NLP (`ReferenceDataController`): cung cấp bộ mẫu thử `/samples`, hội thoại tham chiếu `/conversations`, số liệu đối sánh `M1/M2/M3` trên `val`/`test_internal`/`test_independent` (`/benchmarks`), và endpoint đánh giá trực tiếp engine M3 (`/benchmarks/evaluate`).

## 2) Technology Stack (`pom.xml`)
- Java 21, Spring Boot 3.5.9
- Spring Web, WebFlux (`WebClient`), Validation, Data JPA, Security, Actuator + Micrometer Prometheus
- MySQL 8.0 (runtime), H2 `MODE=MySQL` (test), Flyway (`V20261207_01..03`, `V20261208_01`, `V20261209_01`, `V20261215_01..03`, `V20261217_01`)
- Redis 7 + Spring Session + Redisson `3.20.0` + Bucket4j `8.3.0`
- JWT (`jjwt 0.11.5`, thuật toán HS512)
- SpringDoc OpenAPI `2.8.0` (`/swagger-ui.html`, `/v3/api-docs`)

## 3) Runtime & Configuration (`src/main/resources/application*.yml`)
- Tự động nạp `.env` thông qua `spring.config.import: optional:file:.env[.properties]`.
- Profiles: `dev`, `prod`, `test`.
- JPA `ddl-auto: validate` + `open-in-view: false`, Flyway enabled (`classpath:db/migration`).
- Hỗ trợ cấu hình `GEMINI_API_KEY` (`app.gemini.model`, mặc định `gemini-3.5-flash-lite`) và `OPENAI_API_KEY` (`app.openai.model`); tự động fallback về `offline_fallback` khi thiếu key, timeout hoặc bị Guard từ chối.

## 4) Cross-cutting Components
- **Security**: `SecurityConfig`, `JwtAuthFilter`, `JwtProvider`, `CustomUserDetailsService`, `RateLimitFilter`, `SecurityUtils`, `JwtAuthenticationEntryPoint`, `JwtAccessDeniedHandler`
- **Error handling**: `GlobalExceptionHandle`, `PublicErrorMessageResolver`, `ErrorCode`
