# VOIE Backend — Module Map

## 1) Package-level Map

| Package | Responsibility | Key Classes |
|---|---|---|
| `com.example.voie.controller` | REST endpoints dưới `/api/v1/*` | `AuthController`, `CatalogController`, `ExtractionController`, `LlmController`, `DraftOrderController`, `SalePostController`, `FacebookWebhookController`, `ReferenceDataController`, `HealthController` |
| `com.example.voie.service` + `.impl` | Business logic & transaction boundaries | `AuthServiceImpl`, `CatalogServiceImpl`, `ExtractionServiceImpl`, `LlmAssistantServiceImpl`, `DraftOrderServiceImpl`, `SalePostServiceImpl`, `FacebookWebhookServiceImpl`, `FacebookGraphServiceImpl`, `ReferenceDataServiceImpl`, `PermissionCacheServiceImpl`, `RedisServiceImpl`, `RateLimitService` |
| `com.example.voie.service.nlp` | Bộ máy trích xuất & chuẩn hóa NLP | `VoieCatalogProvider`, `VoieNormalizer`, `BaselineRegexExtractor`, `PerceptronNerExtractor`, `HybridNerExtractor`, `MultiTurnMerger` |
| `com.example.voie.repository` | Spring Data JPA repositories | `AccountRepository`, `RoleRepository`, `PermissionRepository`, `UserProfileRepository`, `CategoryRepository`, `ProductRepository`, `CatalogColorRepository`, `CatalogSizeRepository`, `DraftOrderRepository`, `SalePostRepository`, `PostCommentRepository` |
| `com.example.voie.entity` | Persistence models kế thừa `BaseEntity` | `Account`, `Role`, `Permission`, `UserProfile`, `Category`, `Product`, `CatalogColor`, `CatalogSize`, `DraftOrder`, `DraftOrderItem`, `OrderEvidenceSpan`, `SalePost`, `PostComment` |
| `com.example.voie.entity.dto` | Request / Response contracts (`SnakeCase`) | `BaseResponse<T>`, `PageResponse<T>`, `FieldError`, `RateLimitErrorResponse`, domain DTOs |
| `com.example.voie.mapper` | Entity/DTO mappers | `AuthMapper`, `AccountHasRoleMapper`, `UserProfileMapper`, `CatalogMapper`, `DraftOrderMapper`, `SalePostCommentMapper` |
| `com.example.voie.security` | JWT, RBAC & RateLimit filter | `JwtProvider`, `JwtAuthFilter`, `CustomUserDetails`, `CustomUserDetailsService`, `RateLimitFilter`, `CachedBodyHttpServletRequest`, `SecurityUtils` |
| `com.example.voie.configuration` | Infra wiring | `SecurityConfig`, `RedisConfig`, `WebMvcConfig`, `OpenApiConfig`, `WebClientConfig` |
| `com.example.voie.exception` | Chuẩn hóa lỗi & thông báo tiếng Việt | `ErrorCode`, `BaseException` hierarchy, `GlobalExceptionHandle`, `PublicErrorMessageResolver` |
| `com.example.voie.utils` | Utilities & annotations | `@RateLimit`, `PermissionCodeUtils`, `TextUtils` |

## 2) Domain Modules

### A. Authentication & RBAC
- Đăng nhập (`/login`), đăng ký (`/register`), cấp lại access token (`/refresh-token`), đổi mật khẩu (`/change-password`), tra cứu quyền (`/my-permissions`, `/check-permission`).
- Permission cache qua Redis (`user:permissions:{accountId}`, TTL 15 phút).

### B. Shirt Catalog Management
- 7 nhóm áo chuẩn (`CAT-AT`..`CAT-BL`), 20 SKU (`AT-01`..`BL-02`), 11 màu chuẩn + 2 nhóm màu mơ hồ, 6 kích cỡ chuẩn + 1 nhóm size mơ hồ.
- API thêm/cập nhật sản phẩm và màu sắc (`POST/PUT /api/v1/catalog/products`, `POST /api/v1/catalog/colors`) tự động vô hiệu hóa snapshot (`VoieCatalogProvider.invalidate()`) để mô hình trích xuất cập nhật ngay.

### C. Order Extraction & Multi-Turn Merging
- `M1_baseline_regex`: Khớp từ điển có dấu/không dấu + regex theo độ ưu tiên.
- `M2_ner_perceptron`: Averaged Structured Perceptron BIO-NER (`trained_ner_model.json`) + Viterbi decoding.
- `M3_hybrid_ner_norm`: BIO-NER + Context Disambiguation + Damerau-Levenshtein $\le 1$ + Hard Constraints.
- `MultiTurnMerger`: Gộp nhiều lượt chat kiểu Pancake, nhận diện `CHANGE_MIND` (lưu `override_history`), `ADD_ITEM` (tạo `line_items`), và phát hiện xung đột chưa rõ (`AMBIGUOUS`).

### D. LLM Assistant
- Chuẩn hóa câu tiếng bồi Anh–Việt (`/llm/normalize`) và gợi ý câu hỏi CSKH (`/llm/suggest-question`) qua Gemini hoặc OpenAI, tự động fallback an toàn sang bộ quy tắc tiếng Việt nội bộ khi không cấu hình API key hoặc lỗi mạng.

### E. Draft Orders & Human-in-the-Loop (HITL)
- Lưu đơn hàng nháp (`PENDING_REVIEW`) kèm danh sách item, trạng thái `FOUND`/`MISSING`/`AMBIGUOUS`/`OUT_OF_CATALOG`, tọa độ `evidence_spans`, và lịch sử duyệt (`CONFIRMED` / `REJECTED`) có khóa lạc quan `@Version`.

### F. Sale Posts, AI Comment Auto-Reply & Facebook Webhook
- Quản lý bài đăng bán áo (`SalePost`) liên kết SKU catalog, bật/tắt `auto_reply_enabled` và `auto_create_order_enabled`.
- Khi khách bình luận (qua API nội bộ hoặc Facebook Page Webhook), hệ thống dùng Hybrid NER + MultiTurnMerger (nếu trả lời tiếp thread) phân loại ý định (`ORDER_INTENT`, `PRODUCT_INQUIRY`, `OUT_OF_CATALOG`, `GENERAL_CHAT`), tự động tạo/cập nhật `DraftOrder` nếu có ý định đặt mua và sinh câu trả lời tiếng Việt qua Gemini/OpenAI kèm `offline_fallback`.
