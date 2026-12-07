# VOIE Backend — System Overview

## 1) Purpose and Architecture Style
- Backend là một ứng dụng Spring Boot Layered Monolith (`com.example.voie.VoieApplication`), được cấu trúc đồng bộ theo chuẩn **WareHouseSystem-BE (`WH-BE`)**:
  - **Controller** (`com.example.voie.controller`) — REST endpoints mỏng dưới `/api/v1/**`, chuẩn phản hồi `BaseResponse<T>` / `PageResponse<T>`
  - **Service / Service Impl** (`com.example.voie.service`, `com.example.voie.service.impl`) — nghiệp vụ, kiểm soát transaction và bảo toàn bất biến dữ liệu VOIE
  - **NLP Engine** (`com.example.voie.service.nlp`) — `BaselineRegexExtractor` (`M1`), `PerceptronNerExtractor` (`M2`), `HybridNerExtractor` (`M3`), `VoieNormalizer`, `MultiTurnMerger`
  - **Mapper** (`com.example.voie.mapper`) — tách biệt chuyển đổi Entity / Request / Response DTO
  - **Repository** (`com.example.voie.repository`) — Spring Data JPA
  - **Entity & DTO** (`com.example.voie.entity`, `com.example.voie.entity.dto`) — `BaseEntity` UUID + audit fields, `@JsonNaming(SnakeCaseStrategy)`
- Các cơ chế runtime chính:
  - JWT Stateless Authentication + RBAC Permissions (`@PreAuthorize` + Redis Permission Cache)
  - Distributed Rate Limiting qua `RateLimitFilter` + Bucket4j + Redisson
  - Flyway migrations cho MySQL 8.0 (và H2 `MODE=MySQL` khi test)
  - Tích hợp Gemini / OpenAI qua Spring WebFlux `WebClient` kèm bộ `offline_fallback` và tự động trả lời bình luận khách hàng (hỗ trợ API nội bộ + Facebook Page Webhook)

## 2) Technology Stack (`pom.xml`)
- Java 21, Spring Boot 3.5.9
- Spring Web, WebFlux (`WebClient`), Validation, Data JPA, Security, Actuator + Micrometer Prometheus
- MySQL 8.0 (runtime), H2 `MODE=MySQL` (test), Flyway
- Redis 7 + Spring Session + Redisson `3.20.0` + Bucket4j `8.3.0`
- JWT (`jjwt 0.11.5`, thuật toán HS512)
- SpringDoc OpenAPI `2.8.0` (`/swagger-ui.html`, `/v3/api-docs`)

## 3) Runtime & Configuration (`src/main/resources/application*.yml`)
- Core config: `application.yml`, profile overrides: `application-dev.yml`, `application-prod.yml`, `application-test.yml`
- MySQL datasource + JPA `ddl-auto: validate` + `open-in-view: false`
- Flyway enabled (`classpath:db/migration`)
- Redis + Spring Session (`store-type: redis`) + Spring Cache (`type: redis`)
- Custom app blocks (đồng bộ `WH-BE`): `app.jwt`, `app.cors`, `app.rate-limit`, `app.gemini`, `app.openai`, `app.facebook`
- `VoieApplication` bật `@EnableCaching`.

## 4) Cross-cutting Backend Components
- **Security**: `SecurityConfig`, `JwtAuthFilter`, `JwtProvider`, `CustomUserDetailsService`, `JwtAuthenticationEntryPoint`, `JwtAccessDeniedHandler`, `SecurityUtils`
- **Rate limiting**: `RateLimitFilter` + `RateLimitService` + `@RateLimit` annotation (hỗ trợ `IP`, `USER`, `API`, `GLOBAL`, `failClosed`, trusted proxies, `CachedBodyHttpServletRequest` cho refresh-token)
- **Error handling**: `GlobalExceptionHandle` + `PublicErrorMessageResolver` + `ErrorCode`

## 5) Tài liệu liên quan từ VOIE
- [02-mo-ta-du-lieu.md](02-mo-ta-du-lieu.md)
- [03-huong-dan-gan-nhan.md](03-huong-dan-gan-nhan.md)
- [04-danh-sach-tap-du-lieu.md](04-danh-sach-tap-du-lieu.md)
- [05-bao-cao-thuc-nghiem.md](05-bao-cao-thuc-nghiem.md)
- [06-khao-sat-pancake.md](06-khao-sat-pancake.md)
