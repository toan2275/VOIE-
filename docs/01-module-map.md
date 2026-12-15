# VOIE Backend — Module Map

## 1) Package-level Map

| Package | Responsibility | Classes |
|---|---|---|
| `controller` | REST endpoints `/api/v1/*` | **Active**: `AuthController`, `HealthController`, `CatalogController`, `CatalogVariantController`, `ConversationController`, `LlmController`, `ExtractionController`, `DraftOrderController`, `CustomerController`, `SalePostController`, `FacebookWebhookController`, `ChannelConfigController`<br>**Reference/Admin/Skeleton**: `ReferenceDataController`, `UserController`, `RbacController`, `ReportController`, `AuditLogController`, `HitlFeedbackController` |
| `service` + `.impl` | Business logic | **Active**: `AuthServiceImpl`, `PermissionCacheServiceImpl`, `RedisServiceImpl`, `RateLimitService`, `CatalogServiceImpl`, `CatalogVariantServiceImpl`, `ConversationServiceImpl`, `LlmAssistantServiceImpl`, `HttpLlmProviderClient`, `ExtractionServiceImpl`, `DraftOrderServiceImpl`, `CustomerServiceImpl`, `SalePostServiceImpl`, `ChannelConfigServiceImpl`, `FacebookGraphServiceImpl`, `FacebookWebhookServiceImpl`<br>**Skeleton**: `UserManagementServiceImpl`, `RbacServiceImpl`, `ReportServiceImpl`, `AuditLogServiceImpl`, `HitlFeedbackServiceImpl` |
| `nlp` | Engine trích xuất M3 duy nhất | `CatalogLexiconMatcher`, `HybridOrderExtractor`, `MultiTurnOrderMerger` |
| `utils` | Chuẩn hóa tiếng Việt & Guard LLM | `TextUtils`, `VietnameseTextNormalizer`, `LlmOutputGuard`, `CatalogMapper` |
| `repository` | Spring Data JPA | `AccountRepository`, `RoleRepository`, `PermissionRepository`, `UserProfileRepository`, `CategoryRepository`, `ProductRepository`, `ProductVariantRepository`, `CatalogColorRepository`, `CatalogSizeRepository`, `DraftOrderRepository`, `CustomerRepository`, `SalePostRepository`, `PostCommentRepository`, `ChannelConfigRepository`, `ConversationSessionRepository`, `ConversationMessageRepository`, `AuditLogRepository`, `HitlFeedbackRepository` |
| `entity` | JPA models (`BaseEntity`) | Accounts/RBAC, Catalog/Variants, DraftOrders/Spans, Customers, SalePosts/Comments, Channels, Conversations, AuditLogs, HitlFeedback |
| `security` | JWT, Blacklist, RBAC & RateLimit | `JwtProvider`, `JwtAuthFilter`, `CustomUserDetailsService`, `RateLimitFilter`, `SecurityUtils`, `JwtAuthenticationEntryPoint`, `JwtAccessDeniedHandler` |
| `exception` | Chuẩn hóa lỗi | `ErrorCode`, `BaseException`, `GlobalExceptionHandle`, `PublicErrorMessageResolver` |

## 2) Phân công AI trong Module trung tâm Pancake AI (`/workbench`)

| Vai trò | Phụ trách | Phạm vi xử lý |
|---|---|---|
| **Hộp thư hội thoại** (`ConversationService`) | Lưu phiên chat & lịch sử lượt nhắn (`CUSTOMER` / `STAFF` / `SYSTEM`) | Kết nối hoàn toàn DB thật (`conversations`, `conversation_messages`), bộ đếm `unread_count`, gắn CRM `customer_id` & `linked_draft_order_id`. |
| **Trợ lý LLM & CSKH** (`LlmAssistantService`) | Hiểu ý định khách, tóm tắt hội thoại, tư vấn sản phẩm + tồn kho Catalog, gợi ý trả lời CSKH, chuẩn hóa slang M2 | Chạy qua `Gemini` / `OpenAI` với `LlmOutputGuard` & `offline_fallback`. **Không tự tạo hoặc chốt đơn.** |
| **AI trích xuất M3** (`ExtractionService` / `nlp.*`) | Trích xuất thực thể đơn hàng có cấu trúc (`M3_hybrid_ner_norm`) | Bắt 9 trường + bằng chứng `[start, end)`, gộp đa lượt, theo dõi `override_history`, phát hiện `CANCEL_INTENT`. |
| **Đơn hàng nháp & HITL** (`DraftOrderService`) | Lưu đơn nháp liên kết hội thoại & duyệt chốt/hủy đơn | Chuyển trạng thái hội thoại sang `CONVERTED_TO_ORDER`, kiểm soát `@Version` & tồn kho biến thể. |
