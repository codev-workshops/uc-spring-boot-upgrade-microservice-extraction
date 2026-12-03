# AGENTS.md — articles-service

Articles, tags, and favorites extracted from the RealWorld monolith. Spring Boot 2.6.3 / Java 11, own SQLite DB (`ARTICLES_DB_URL`, default `articles.db`), Flyway `V1__create_tables.sql` + `V2__seed_data.sql`, port 8081 (`PORT`).

## Build

- Standalone Gradle build: `cd articles-service && ./gradlew build`. It includes Spotless, contract tests in both directions, and the 80% JaCoCo gate (must stay green; do not lower it).
- `lombok.config` marks generated code `@Generated` so JaCoCo ignores it.

## Boundary

- Owns only `articles`, `tags`, `article_tags`, `article_favorites`. `user_id` columns are plain monolith user IDs: no foreign keys, always indexed.
- User/profile/follow data comes from the monolith via `infrastructure/client/UserServiceClient` only. Never join or copy user tables here.
- `ArticleQueryService` composes `ArticleData` from local rows plus one batch `GET /internal/v1/users?ids=` call per page (no N+1). Username filters (`author`, `favoritedBy`) resolve the username to an ID first.
- Serves `GET /internal/v1/articles/exists?slug=` for the monolith's comment validation, guarded by `X-Internal-Token` (`INTERNAL_TOKEN`).
- JWTs are issued by the monolith; `JWT_SECRET` must match. The principal is `CurrentUser(id, username)`; there is no `User` entity here.

## Client conventions

- `WebClient` + `@CircuitBreaker` + `@Retry` + `@TimeLimiter` (instance `userService`) on every remote method. Thresholds are env-configurable: `USER_SERVICE_CB_WINDOW`, `USER_SERVICE_CB_MIN_CALLS`, `USER_SERVICE_CB_FAILURE_RATE`, `USER_SERVICE_CB_OPEN_WAIT`, `USER_SERVICE_RETRY_ATTEMPTS`, `USER_SERVICE_TIMEOUT`. Base URL: `MONOLITH_BASE_URL`.
- 404 → empty; 5xx → `UserServiceException` (retried, counted); other 4xx → not retried or counted.
- Read fallbacks degrade: the author profile becomes `ProfileData.unavailable(id)` (username `unavailable`) and the follow list becomes empty. Requests still return 200.
- Forward the caller's `Authorization: Token <jwt>` header.
- Cross-service DTOs live here, not in a shared module.

## Contracts

- Producer: `src/test/resources/contracts/internalarticles/*.groovy`, verified by `contractTest` against `io.spring.contract.ContractVerifierBase`.
- Consumer: `UserServiceContractTest` runs `UserServiceClient` against the monolith's contracts in `../src/test/resources/contracts/`.

## Operations

- `/actuator/health` (includes the `userService` breaker), `/actuator/circuitbreakers`, `/actuator/prometheus` (Resilience4j metrics).
- Docker: `./gradlew bootJar && docker build -t articles-service .`; composed with the monolith via the root `docker-compose.yml`.
