# VOIE Backend — Module Map

## 1) Package-level Map

| Package | Responsibility | Classes |
|---|---|---|
| `controller` | REST endpoints `/api/v1/*` | **Active**: `AuthController`, `HealthController`<br>**Skeleton**: `CatalogController`, `CatalogVariantController`, `DraftOrderController`, `CustomerController`, `ExtractionController`, `LlmController`, `ReferenceDataController`, `SalePostController`, `FacebookWebhookController`, `ChannelConfigController`, `ConversationController`, `UserController`, `RbacController`, `ReportController`, `AuditLogController`, `HitlFeedbackController` |
| `service` + `.impl` | Business logic & stubs | **Active**: `AuthServiceImpl`, `PermissionCacheServiceImpl`, `RedisServiceImpl`, `RateLimitService`<br>**Skeleton**: 14 domain service implementations tương ứng |
| `repository` | Spring Data JPA | `AccountRepository`, `RoleRepository`, `PermissionRepository`, `UserProfileRepository`, `CategoryRepository`, `ProductRepository`, `ProductVariantRepository`, `CatalogColorRepository`, `CatalogSizeRepository`, `DraftOrderRepository`, `CustomerRepository`, `SalePostRepository`, `PostCommentRepository`, `ChannelConfigRepository`, `ConversationSessionRepository`, `ConversationMessageRepository`, `AuditLogRepository`, `HitlFeedbackRepository` |
| `entity` | JPA models (`BaseEntity`) | Accounts/RBAC, Catalog/Variants, DraftOrders/Spans, Customers, SalePosts/Comments, Channels, Conversations, AuditLogs, HitlFeedback |
| `security` | JWT, Blacklist, RBAC & RateLimit | `JwtProvider`, `JwtAuthFilter`, `CustomUserDetailsService`, `RateLimitFilter`, `SecurityUtils`, `JwtAuthenticationEntryPoint`, `JwtAccessDeniedHandler` |
| `exception` | Chuẩn hóa lỗi | `ErrorCode`, `BaseException`, `GlobalExceptionHandle`, `PublicErrorMessageResolver` |
