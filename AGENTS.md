# AGENTS.md

This file defines strict operational rules for AI coding agents working on the VOIE Backend repository (`VOIE-`), aligned with `WareHouseSystem-BE` (`WH-BE`) enterprise conventions.

---

# 1. Project Overview

- Domain: **VOIE — Vietnamese Order Information Extraction** (Pancake-style multi-turn chat order extraction, Bio-NER + hybrid normalization, LLM slang/question assistant, shirt catalog & HITL draft orders)
- Architecture: Layered Monolith
- Stack: Java 21, Spring Boot 3.5.9, Spring Data JPA
- Migration: Flyway | Cache / Session / Rate Limit: Redis + Redisson + Bucket4j
- Runtime database: MySQL 8.0
- Test database: H2 with MySQL compatibility mode (`MODE=MySQL`)
- Build tool: Maven
- Common audit fields include `created_at`, `updated_at`, `created_by`, and `updated_by`

---

# 2. Build, Test & Run Commands

```bash
# Start MySQL & Redis
docker compose up -d

# Build
mvn clean install
mvn clean package -DskipTests
mvn -q -DskipTests compile

# Run
mvn spring-boot:run
java -jar target/voie-0.0.1-SNAPSHOT.jar

# Test
mvn test
mvn test -Dtest=ClassName
mvn test -Dtest=ClassName#testMethod
mvn test -Dspring.profiles.active=test
```

---

# 3. Package Structure

Base package: `com.example.voie`

- `controller` -> REST endpoints under `/api/v1/**`, no business logic
- `service` -> business logic contracts and transaction boundaries
- `service.impl` -> service implementations
- `service.nlp` -> VOIE extraction models (`M1_baseline_regex`, `M2_ner_perceptron`, `M3_hybrid_ner_norm`, `MultiTurnMerger`, `VoieNormalizer`)
- `repository` -> Spring Data JPA repositories
- `entity` -> JPA entities extending `BaseEntity`
- `entity.dto.request` -> validated request DTOs (`SnakeCaseStrategy`)
- `entity.dto.response` -> response DTOs (`BaseResponse<T>`, `PageResponse<T>`, domain responses)
- `entity.enums` -> domain & infrastructure enums
- `mapper` -> dedicated entity/domain-to-DTO conversion classes
- `configuration` -> security, Redis/Redisson, CORS, WebClient, OpenAPI configs
- `exception` -> `ErrorCode`, `BaseException` hierarchy, `GlobalExceptionHandle`, `PublicErrorMessageResolver`
- `security` -> JWT provider, filters, `CustomUserDetails`, `SecurityUtils`, `RateLimitFilter`
- `utils` -> custom annotations (`@RateLimit`), permission helpers, text/NLP utilities

---

# 4. Code Style Guidelines

## Import Order
1. Jakarta EE (`jakarta.*`)
2. Spring Framework (`org.springframework.*`)
3. External libraries (`org.*`, `com.*`) alphabetically
4. Internal project (`com.example.voie.*`)
5. Static imports last

## Naming Conventions
- Classes: PascalCase (`DraftOrderController`, `ExtractionServiceImpl`)
- Methods and variables: camelCase
- Constants: UPPER_SNAKE_CASE
- DTOs: `{Entity}{Request|Response}` with `@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)`
- Tests: `should_DoSomething_When_Condition`

## Formatting
- Use Lombok (`@Getter`, `@Setter`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`) consistently
- Max line length: 120 characters
- Indentation: 4 spaces

## Entity & DTO
- Preserve `BaseEntity` audit strategy with `@PrePersist` and `@PreUpdate` (`CHAR(36)` UUID IDs)
- Request DTOs must use Bean Validation (`@NotNull`, `@NotBlank`, `@Size`, `@Valid`)
- Keep DTO mapping inside `mapper/` classes instead of bloating services or controllers

## Controller & Service
- Use `@RestController`, `@RequestMapping`, `@RequiredArgsConstructor`
- Keep controllers thin, returning `ResponseEntity<BaseResponse<T>>`
- Use `PageResponse<T>` for paginated endpoints
- Use `@Transactional(readOnly = true)` for pure query methods
- Throw custom exceptions extending `BaseException`, never raw `RuntimeException` in business flows

---

# 5. Security & Error Handling Rules

- NEVER disable authentication or authorization on protected endpoints
- NEVER log passwords, tokens, API keys, or secrets
- Enforce `@PreAuthorize` with canonical `PERM_<RESOURCE>_<ACTION>` permissions
- Map all errors through `GlobalExceptionHandle` and `PublicErrorMessageResolver` returning `BaseResponse<T>`
- `RateLimitFilter` runs before authentication with trusted-proxy IP handling and per-endpoint `failClosed` support

---

# 6. VOIE Domain Hard Constraints

1. **No Quantity Inference**: Missing item quantity MUST remain `null` with `status = "MISSING"` (never default to `1`).
2. **Verbatim Address Extraction**: Keep `ADDR` verbatim from the customer message without guessing or adding missing wards/districts/provinces or accents.
3. **Strict Catalog Grounding & Ambiguity**:
   - Generic shirt phrases (`"áo"`, `"cái áo"`), general colors (`"xanh"`, `"màu tối"`), or relative sizes (`"size vừa"`, `"cỡ lớn"`) MUST remain `AMBIGUOUS` with `normalized_value = null`.
   - Non-shirt items (`"quần jean"`, `"đầm"`, `"giày sneaker"`, ...) MUST remain `OUT_OF_CATALOG` with `normalized_value = null`.
4. **Price Isolation**: Customer-mentioned prices (`"199k"`, `"320 nghìn"`, `"185.000đ"`) map strictly to `PRICE_NOTE`, never `QTY`.
5. **Offset Integrity**: Every evidence span MUST satisfy `text.substring(start, end).equals(spanText)` on NFC-normalized text.
6. **Human-in-the-Loop Verification**: Persisted draft orders default to `PENDING_REVIEW` (`CONFIRMED` / `REJECTED` only via explicit staff review).
