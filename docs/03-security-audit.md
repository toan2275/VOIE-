# VOIE Backend — Security Architecture & Audit

## 1) JWT Configuration & Token Separation
- Algorithm: **HS512** (`SignatureAlgorithm.HS512`) với key Base64 tối thiểu **512-bit (64 bytes)** được kiểm tra ngay khi khởi động trong `JwtProvider.init()`.
- Claim `type` phân tách rạch ròi:
  - `accessToken`: dùng trong `Authorization: Bearer <token>`, có `roles`, `userId`, `issuer` (`voie-api`).
  - `refreshToken`: chỉ dùng cho `POST /api/v1/auth/refresh-token`.
- `JwtAuthFilter` từ chối mọi non-access token (kể cả refresh token nếu gửi nhầm vào endpoint nghiệp vụ) và kiểm tra trạng thái tài khoản (`ACTIVE`, không bị `SUSPENDED` / `DELETED`).

## 2) Password Hashing & Validation Hygiene
- Sử dụng `BCryptPasswordEncoder(12)` trong `SecurityConfig`.
- `GlobalExceptionHandle` tự động ẩn `rejected_value` thành `null` đối với mọi field nhạy cảm (`password`, `confirmPassword`, `oldPassword`, `newPassword`, `token`, `secret`, `apiKey`).

## 3) RBAC Model (Role -> Permission)
- Quan hệ chuẩn theo `WH-BE`: `accounts` <-> `account_roles` <-> `roles` <-> `role_permissions` <-> `permissions`.
- Mã quyền theo quy ước `PERM_<RESOURCE>_<ACTION>` (`PermissionCodeUtils`):
  - `PERM_CATALOG_READ`, `PERM_CATALOG_UPDATE`
  - `PERM_ORDER_READ`, `PERM_ORDER_CREATE`, `PERM_ORDER_REVIEW`, `PERM_ORDER_EXTRACT`
  - `PERM_POST_READ`, `PERM_POST_WRITE`, `PERM_COMMENT_WRITE`
  - `PERM_USER_READ`, `PERM_ADMIN_MANAGE`
- Controller sử dụng `@PreAuthorize("hasAuthority('PERM_...')")` kết hợp `@EnableMethodSecurity(securedEnabled = true, prePostEnabled = true)`.

## 4) CORS & Filter Ordering
- `SecurityConfig.corsConfigurationSource()` cấu hình tập trung từ `app.cors.*` (`allowed-origins`, `allowed-methods`, `allowed-headers`, `max-age`), expose `Authorization`, `X-Total-Count`, `X-RateLimit-*`, `Retry-After`.
- `FilterRegistrationBean<RateLimitFilter>` tắt đăng ký servlet-level trùng lặp; thứ tự filter trong `SecurityFilterChain`:
  1. `JwtAuthFilter` (xác thực & nạp `SecurityContext`)
  2. `RateLimitFilter` (kiểm tra `@RateLimit` theo IP / USER / API / GLOBAL)

## 5) Facebook Webhook Verification & Loop Protection
- `GET /api/v1/webhooks/facebook` kiểm tra `hub.verify_token` theo hằng thời gian (`MessageDigest.isEqual`).
- `POST /api/v1/webhooks/facebook` kiểm tra chữ ký `X-Hub-Signature-256` (HMAC-SHA256 với `FACEBOOK_APP_SECRET`) khi cấu hình, bỏ qua comment do chính `FACEBOOK_PAGE_ID` gửi để tránh lặp vô hạn, và chống trùng lặp theo `external_comment_id`.
