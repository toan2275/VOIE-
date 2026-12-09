# VOIE Backend — Redis & Rate Limiting Audit

## 1) Redis Architecture (`RedisConfig`)
- Áp dụng `@Profile("!test")` để môi trường unit/integration test chạy độc lập bằng `TestRedisConfig` / `TestRedissonConfig` / `TestRateLimitConfig` mà không cần Redis server thật.
- Các thành phần Redis trong runtime (`dev` / `prod`):
  - `LettuceConnectionFactory` kết nối Redis 7 (`spring.data.redis.*`)
  - `RedisTemplate<String, Object>` với `StringRedisSerializer` + `GenericJackson2JsonRedisSerializer` (hỗ trợ `JavaTimeModule`)
  - `RedisCacheManager` (TTL mặc định 1 giờ)
  - `Spring Session` (`store-type: redis`, `namespace: spring:session`)
  - `RedissonClient` + Bucket4j `RedissonBasedProxyManager` (TTL bucket sau khi refill đầy: 10 phút)

## 2) Permission Caching (`PermissionCacheServiceImpl`)
- Cache key: `user:permissions:{accountId}`, TTL: **15 phút**.
- Khi cache miss hoặc Redis tạm gián đoạn, hệ thống truy vấn fallback an toàn từ `PermissionRepository`.

## 3) Distributed Rate Limiting (`RateLimitFilter` + `RateLimitService`)
- Đọc annotation `@RateLimit(key, limit, duration, type, message, failClosed)` trên method hoặc class controller.
- Route key dùng `BEST_MATCHING_PATTERN_ATTRIBUTE` (`METHOD:pattern`) tránh bùng nổ cardinality.
- Trusted Proxy extraction cho `X-Forwarded-For` / `X-Real-IP` chỉ áp dụng khi `remoteAddr` nằm trong dải proxy tin cậy.
- `refresh-token` dùng `CachedBodyHttpServletRequest` tạo khóa ổn định `refresh-ip:{ip}:token:{sha256(refreshToken)}`.
- `failClosed = true` trên `/api/v1/auth/login` và `/api/v1/auth/refresh-token` để chặn brute-force ngay cả khi Redis mất kết nối; các endpoint còn lại dùng fail-open.
