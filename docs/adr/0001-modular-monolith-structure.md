# 0001. Modular Monolith Package Structure

## Status: Accepted

## Context and Problem Statement

This repository implements the RealWorld (Conduit) blogging platform in Spring Boot 3.2 / Java 17 across four domain contexts: articles/tags, comments, favorites/bookmarks, and users/profiles. Despite the repository name (`uc-spring-boot-upgrade-microservice-extraction`), the core application is deployed and developed as a single Gradle/Spring Boot service rather than pre-split microservices. We need a package architecture that keeps local development and deployment simple while maintaining clean domain boundaries so any context can be extracted into an independent microservice when needed.

## Decision Drivers

* Keep build, test, transaction management, and local/CI execution simple in a single deployable artifact.
* Enforce Domain-Driven Design (DDD) and hexagonal/layered separation so business rules do not depend on transport or persistence details.
* Prepare explicit seams (repository interfaces, read/write DTOs, application services) that make future microservice extraction low-friction.
* Support both REST and GraphQL entry points over the same domain and application logic without duplicating rules.

## Considered Options

* **Option 1: Layered modular monolith (`io.spring` layered packages)** — Organize the single Spring Boot application into five top-level packages (`api`, `graphql`, `application`, `core`, `infrastructure`) with sub-packages per domain context (`article`, `comment`, `favorite`, `bookmark`, `user`).
* **Option 2: Immediate multi-service split** — Split articles, comments, favorites, and users into separate Gradle modules/services with HTTP clients and separate databases up front.
* **Option 3: Flat Spring MVC package-by-type** — Place controllers, services, entities, and repositories in flat folders without domain-boundary or CQRS separation.

## Decision Outcome

Chosen option: **Option 1 — Layered modular monolith**, structured under `src/main/java/io/spring/`:

* `io.spring.api` — REST controllers (`*Api`), `OpenApiConfig`, HTTP exception mapping (`api.exception`), and Spring Security / servlet filters (`api.security`).
* `io.spring.graphql` — Netflix DGS datafetchers, mutations, Relay connection helpers, and GraphQL exception handling (`graphql.exception`).
* `io.spring.application` — Query services (`*QueryService`), MyBatis read service interfaces (`application.readservice`), read DTOs (`application.data`), and command services/validation (`application.article`, `application.comment`, `application.favorite`, `application.user`).
* `io.spring.core` — Pure domain aggregates, value objects, domain services (`AuthorizationService`, `JwtService`), and repository interfaces (`core.article`, `core.bookmark`, `core.comment`, `core.favorite`, `core.user`).
* `io.spring.infrastructure` — MyBatis mappers (`infrastructure.mybatis.mapper`), repository implementations (`infrastructure.repository`), `DefaultJwtService`, `SqlMetricsInterceptor`, and `AppProperties`.

Keeping a modular monolith avoids premature distributed-systems overhead (network serialization, distributed transactions, multi-repo CI) while the `core` repository interfaces and `application` service layer establish clear extraction boundaries (as documented in `AGENTS.md` for future service extraction).

## Consequences

### Positive

* Single `./gradlew build` and single deployable JAR/container with fast unit, `@WebMvcTest`, and `@SpringBootTest` feedback loops.
* Transport layers (`api` and `graphql`) share the exact same `application` and `core` layers with zero duplicated business logic.
* Domain contexts (`article`, `comment`, `favorite`, `bookmark`, `user`) have isolated aggregates, repositories, and Flyway tables, making future extraction straightforward: replace a repository/query call with a REST client and move the slice's migrations.
* JaCoCo (80% coverage gate) and Pitest mutation testing run cleanly across the entire application.

### Negative

* Package boundaries are enforced by convention rather than compiler/module isolation; developers must take care not to leak `infrastructure` types into `core` or bypass `application` services (e.g., `ArticleBookmarkApi` currently calls `ArticleBookmarkRepository` directly).
* All domain contexts scale together and share a single PostgreSQL database (or SQLite in tests) until a specific context is extracted.
