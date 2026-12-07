# VOIE Backend — System Overview

## 1) Purpose and Architecture Style
- Backend là một ứng dụng Spring Boot Layered Monolith (`com.example.voie.VoieApplication`), cấu trúc đồng bộ theo chuẩn **WareHouseSystem-BE (`WH-BE`)**:
  - **Controller** (`com.example.voie.controller`) — REST endpoints mỏng dưới `/api/v1/**`, chuẩn phản hồi `BaseResponse<T>` / `PageResponse<T>`
  - **Service / Service Impl** (`com.example.voie.service`, `com.example.voie.service.impl`) — phân ranh giới nghiệp vụ theo từng module
  - **Mapper** (`com.example.voie.mapper`) — chuyển đổi Entity / Request / Response DTO
  - **Repository** (`com.example.voie.repository`) — Spring Data JPA
  - **Entity & DTO** (`com.example.voie.entity`, `com.example.voie.entity.dto`) — `BaseEntity` UUID + audit fields, `@JsonNaming(SnakeCaseStrategy)`
- Trạng thái hiện tại:
  - **Hoạt động đầy đủ**: Authentication (Login, Logout kèm thu hồi JWT trên Redis, Refresh Token, Register, Change Password), RBAC (`@PreAuthorize` + Redis Permission Cache), Rate Limiting (`RateLimitFilter` + Bucket4j + Redisson), Health Check.
  - **Khung Module Skeleton**: toàn bộ các domain controller/service/entity đã dựng đủ khung kiến trúc, mapping endpoint Swagger và bảng Flyway tương ứng để triển khai logic chi tiết từng chặng.

## 2) Technology Stack (`pom.xml`)
- Java 21, Spring Boot 3.5.9
- Spring Web, WebFlux (`WebClient`), Validation, Data JPA, Security, Actuator + Micrometer Prometheus
- MySQL 8.0 (runtime), H2 `MODE=MySQL` (test), Flyway (`V20261207_01..03`, `V20261208_01`)
- Redis 7 + Spring Session + Redisson `3.20.0` + Bucket4j `8.3.0`
- JWT (`jjwt 0.11.5`, thuật toán HS512)
- SpringDoc OpenAPI `2.8.0` (`/swagger-ui.html`, `/v3/api-docs`)

## 3) Runtime & Configuration (`src/main/resources/application*.yml`)
- Tự động nạp `.env` thông qua `spring.config.import: optional:file:.env[.properties]`.
- Profiles: `dev`, `prod`, `test`.
- JPA `ddl-auto: validate` + `open-in-view: false`, Flyway enabled (`classpath:db/migration`).
- Redis + Spring Session (`store-type: redis`) + Spring Cache (`type: redis`).

## 4) Cross-cutting Components
- **Security**: `SecurityConfig`, `JwtAuthFilter` (kèm kiểm tra blacklist JWT trong Redis), `JwtProvider`, `CustomUserDetailsService`, `JwtAuthenticationEntryPoint`, `JwtAccessDeniedHandler`, `SecurityUtils`
- **Rate limiting**: `RateLimitFilter`, `RateLimitService`, `@RateLimit`
- **Error handling**: `GlobalExceptionHandle`, `PublicErrorMessageResolver`, `ErrorCode`
