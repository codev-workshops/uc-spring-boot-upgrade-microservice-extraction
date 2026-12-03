# AGENTS.md — uc-spring-boot-upgrade-microservice-extraction

## Repository Purpose

Spring Boot 2.6.3 / Java 11 monolith implementing the RealWorld blogging platform (Conduit). 4 domain contexts: articles/tags, comments, favorites, users/profiles. REST and GraphQL (DGS) APIs, MyBatis persistence with SQLite, Flyway migrations, 27 test files with an 80% JaCoCo coverage gate.

## Microservice Extraction Standards

### Build Configuration

- The extracted service must have its own independent `build.gradle` with all required dependencies
- Do not attempt to fix pre-existing CI thresholds (e.g., JaCoCo coverage gates) — use `-x jacocoTestCoverageVerification` to skip coverage verification when running `./gradlew build`
- Include Flyway migrations for the extracted service's schema in `src/main/resources/db/migration/`
- Both the original monolith and the extracted service must build independently: `./gradlew build` must pass for each

### Cross-Service Communication

- Replace direct domain object references with a REST client and DTOs
- Create a dedicated client class (e.g., `UserServiceClient`) in the extracted service for calling the monolith
- DTOs for cross-service communication belong in the extracted service, not in a shared module
- Handle REST client failures gracefully — catch exceptions and return sensible defaults or throw domain-specific exceptions with clear error messages

### Database

- The extracted service gets its own database file — no shared SQLite databases
- Flyway migration scripts use `V1__` naming convention
- Copy only the relevant entity tables and seed data to the extracted service

### Code Quality

- Follow existing code conventions: MyBatis XML mappers, Spring `@Service`/`@Repository` annotations, constructor injection
- Maintain the existing package structure pattern: `api/`, `core/`, `application/`, `infrastructure/`
- Use the same Spring Boot version (2.6.3) and dependency versions as the monolith
- All new REST endpoints must follow the existing URL patterns and response envelope format

## Service Boundary (articles-service extraction)

- **Monolith** (`/`, port 8080) owns `users`, `follows`, `comments`: user/profile REST + GraphQL, comments.
- **articles-service** (`articles-service/`, port 8081) owns `articles`, `tags`, `article_tags`, `article_favorites`. See `articles-service/AGENTS.md`.
- Cross-service IDs (`comments.article_id`, `articles.user_id`, `article_favorites.user_id`) are plain columns: no cross-service foreign keys, but always indexed.
- Internal APIs live under `/internal/v1/**`, are versioned in the path, and require the `X-Internal-Token` header (`INTERNAL_TOKEN`). A breaking change needs a new version (`/internal/v2`), not an in-place edit.
  - Monolith serves `GET /internal/v1/users?ids=&viewerId=`, `/internal/v1/users/{id}/followed-users`, `/internal/v1/users/by-username/{username}?viewerId=`.
  - Monolith calls `GET /internal/v1/articles/exists?slug=` through `infrastructure/client/ArticleServiceClient`.

### Client conventions

- One client class per remote service in `infrastructure/client/`, built on `WebClient`, with `@CircuitBreaker` + `@Retry` + `@TimeLimiter` on every remote method (instance `articleService`). Thresholds come from `application.properties` and env vars.
- 404 → empty `Mono`; 5xx → `ArticleServiceException` (retried, counted by the breaker); other 4xx → not retried and not counted.
- Comment writes fail closed: the fallback throws `ArticleServiceUnavailableException`, mapped to HTTP 503 (`errors.article`).
- Propagate the caller's `Authorization` header. Controllers go through `ArticleLookupService`, never the client directly.
- DTOs for remote data live in the consuming service (`ArticleSummary`), never in a shared module.

### Contracts and tests

- Producer contracts for `/internal/v1/users/**` are in `src/test/resources/contracts/`; `./gradlew contractTest` verifies them against `ContractVerifierBase`. articles-service's consumer tests run against these files.
- `ArticleServiceContractTest` runs the monolith client against articles-service's contracts (`articles-service/src/test/resources/contracts/`). Changing either side's contract breaks the other build.
- Cross-service E2E: `./gradlew bootJar && (cd articles-service && ./gradlew bootJar) && ./gradlew -p e2e test` (Docker required). `docker compose up --build` runs the composed stack behind the nginx gateway on 8080.
- The monolith's 80% JaCoCo gate was already failing on `main` (~33%); build with `-x jacocoTestCoverageVerification` and do not lower the threshold.

### Cutover

1. Deploy articles-service. 2. Deploy the monolith with `ArticleServiceClient` + internal endpoints. 3. Copy `articles`, `tags`, `article_tags`, `article_favorites` rows into the articles-service DB. 4. Start the monolith once with `SPRING_PROFILES_ACTIVE=cutover`, which applies `db/cutover/V3__drop_article_tables.sql`. Until step 4 the old tables stay for rollback.
