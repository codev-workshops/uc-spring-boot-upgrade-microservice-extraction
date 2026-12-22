# Architecture & Decision Records

This directory contains the high-level architecture overview and Architecture Decision Records (ADRs) in [MADR](https://adr.github.io/madr/) format for the RealWorld (Conduit) Spring Boot 3.2 backend.

## Architecture Overview

The backend is a layered modular monolith written in Java 17 and Spring Boot 3.2.12. It exposes both a complete REST API (documented via OpenAPI 3 / Swagger UI at `/swagger-ui.html`) and a Netflix DGS GraphQL API (explorable via GraphiQL at `/graphiql` and GraphQL Voyager at `/voyager`) over a shared CQRS application layer and MyBatis persistence layer.

### Layer Diagram

```text
+-----------------------------------------------------------------------+
|                        API / Transport Layer                          |
|  REST Controllers (io.spring.api.*)    DGS GraphQL (io.spring.graphql)|
|  OpenAPI / Swagger UI (/swagger-ui)    GraphiQL (/graphiql)           |
|  RestExceptionHandler                  GraphQL Voyager (/voyager)     |
|                                        GraphQLExceptionHandler        |
+----------------------------------+------------------------------------+
                                   |
        +--------------------------+--------------------------+
        | Read Path (Queries)                                 | Write Path (Commands)
        v                                                     v
+--------------------------------------+  +---------------------------------------+
|  Application Query Services          |  |  Application Command Services         |
|  (io.spring.application.*QueryService|  |  (io.spring.application.article,      |
|   + Caffeine caches: tags,           |  |   comment, favorite, user)            |
|     articleCounts)                   |  +-------------------+-------------------+
+------------------+-------------------+                      |
                   |                                          v
                   |                      +---------------------------------------+
                   |                      |  Core Domain Layer (io.spring.core.*) |
                   |                      |  Aggregates: Article, Comment, User,  |
                   |                      |   Tag, ArticleFavorite,               |
                   |                      |   ArticleBookmark, FollowRelation     |
                   |                      |  Services: AuthorizationService,      |
                   |                      |   JwtService                          |
                   |                      |  Repository interfaces                |
                   |                      +-------------------+-------------------+
                   |                                          |
                   v                                          v
+-----------------------------------------------------------------------+
|                   Infrastructure Layer (io.spring.infrastructure)     |
|  MyBatis Read Services                MyBatis Repository Impls        |
|  (application.readservice.* +         (infrastructure.repository.* +  |
|   mapper/*ReadService.xml)             infrastructure.mybatis.mapper) |
|  SqlMetricsInterceptor, DateTimeHandler, DefaultJwtService            |
+----------------------------------+------------------------------------+
                                   |
                                   v
+-----------------------------------------------------------------------+
|                 Persistence & Schema Migrations                       |
|  Flyway (db/migration/common + {postgresql|sqlite})                   |
|  PostgreSQL (runtime / production)  |  In-memory SQLite (tests)       |
+-----------------------------------------------------------------------+
```

### Request Flows

#### Read Path (Query)

1. An HTTP request enters the servlet filter chain: `CorrelationIdFilter` attaches `X-Correlation-Id` (and SLF4J MDC `correlationId`), and `JwtTokenFilter` validates any `Authorization: Bearer|Token <jwt>` header into `SecurityContextHolder`.
2. `WebSecurityConfig` authorizes REST routes centrally (or permits `/graphql`, where resolvers call `SecurityUtil.getCurrentUser()` as needed).
3. The REST controller (e.g., `ArticlesApi`) or DGS datafetcher (e.g., `ArticleDatafetcher`) delegates to a `*QueryService` (e.g., `ArticleQueryService`).
4. The query service invokes MyBatis `*ReadService` interfaces (`src/main/resources/mapper/*ReadService.xml`), optionally serving from Caffeine caches (`tags`, `articleCounts`), and batch-enriches DTOs (`ArticleData`, `CommentData`, `ProfileData`) with favorite/follow state.
5. `SqlMetricsInterceptor` records Micrometer timing (`mybatis.statement`) and logs slow queries exceeding `sql.slow-query-threshold`.
6. The transport layer wraps the DTO in the RealWorld JSON envelope (REST) or Relay connection/GraphQL type (DGS).

#### Write Path (Command)

1. The request passes through `CorrelationIdFilter`, `JwtTokenFilter`, and `WebSecurityConfig` (requiring authentication on mutating REST routes, or `SecurityUtil.getCurrentUser()` in GraphQL mutations).
2. Request payloads are deserialized (`UNWRAP_ROOT_VALUE=true` for REST `@JsonRootName` params; generated DGS `*Input` types for GraphQL) and validated via Jakarta Bean Validation (`@Valid`, custom uniqueness validators such as `@DuplicatedArticleConstraint`, `@DuplicatedEmailConstraint`, `@DuplicatedUsernameConstraint`).
3. The command service (e.g., `ArticleCommandService`, `CommentCommandService`, `UserService`) enforces domain authorization via `AuthorizationService`, mutates or creates a domain aggregate in `io.spring.core`, and persists it through a `core` repository interface.
4. The `MyBatis*Repository` implementation in `io.spring.infrastructure.repository` executes the MyBatis mapper SQL and evicts affected Caffeine cache entries.
5. For REST responses that return the updated resource, the controller re-reads the projection via the corresponding `*QueryService` and returns the RealWorld response envelope.

### Cross-Cutting Concerns

* **Correlation IDs (`CorrelationIdFilter`):** Reads or generates a validated `X-Correlation-Id` header on every request, stores it in MDC (`correlationId`) for structured JSON logs (`logstash-logback-encoder`), and echoes it on the HTTP response.
* **Authentication & Authorization (`JwtTokenFilter`, `DefaultJwtService`, `WebSecurityConfig`, `SecurityUtil`):** Stateless HMAC-signed JWTs via `jjwt`, centralized REST URL rules with fail-closed `anyRequest().authenticated()`, and per-operation GraphQL checks.
* **Exception Handling (`RestExceptionHandler`, `GraphQLExceptionHandler`):** Maps validation failures (`InvalidRequestException`, `MethodArgumentNotValidException`, `ConstraintViolationException`) to RealWorld `422` `{"errors": {...}}` JSON for REST and structured GraphQL errors / `UserResult` union payloads for DGS.
* **Database Migrations (`Flyway`):** Versioned migrations split into `db/migration/common` and vendor-specific `db/migration/postgresql` and `db/migration/sqlite` (`spring.flyway.locations=classpath:db/migration/common,classpath:db/migration/{vendor},classpath:db/seed/{vendor}`).
* **Observability & Caching:** Spring Boot Actuator (`/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`), Micrometer HTTP/SQL percentiles, business counters (`articles.created`, etc.), and Caffeine caches (`CacheConfig`).

## ADR Index

| ADR | Title | Status |
| --- | --- | --- |
| [0001](0001-modular-monolith-structure.md) | Modular Monolith Package Structure | Accepted |
| [0002](0002-dual-rest-and-graphql-apis.md) | Dual REST and GraphQL APIs | Accepted |
| [0003](0003-netflix-dgs-framework.md) | Netflix DGS Framework for GraphQL | Accepted |
| [0004](0004-cqrs-data-access.md) | CQRS Data Access with MyBatis | Accepted |
| [0005](0005-security-model.md) | Stateless JWT Security Model | Accepted |
