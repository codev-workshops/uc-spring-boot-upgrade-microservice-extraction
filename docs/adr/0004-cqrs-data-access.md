# 0004. CQRS Data Access with MyBatis

## Status: Accepted

## Context and Problem Statement

The RealWorld API has distinct read and write workloads. Write operations enforce domain invariants (unique slugs, email/username uniqueness, author-only updates/deletes, bcrypt password hashing, follower/favorite/bookmark state transitions). Read operations assemble denormalized response DTOs (`ArticleData`, `ArticleDataList`, `ArticleStatsData`, `CommentData`, `ProfileData`) with joins across articles, tags, authors, favorites, views, and follow relationships, using both offset pagination (REST) and keyset/cursor pagination (GraphQL). We needed a persistence strategy that keeps domain models clean while giving full control over read-path SQL and performance.

## Decision Drivers

* Keep domain aggregates (`io.spring.core.*`) free of ORM annotations, lazy-loading proxies, and database-specific coupling.
* Allow explicit, hand-tuned SQL for complex read projections, cursor pagination, trending queries, and N+1 elimination.
* Support both PostgreSQL (production) and in-memory SQLite (fast unit/integration tests) with Flyway-managed schemas.
* Enable per-statement SQL metrics and slow-query logging (`SqlMetricsInterceptor`).

## Considered Options

* **Option 1: CQRS split with MyBatis** — Separate read services (`io.spring.application.readservice.*` + XML mappers returning flat `io.spring.application.data.*` DTOs) from write repositories (`io.spring.core.*Repository` implemented in `io.spring.infrastructure.repository.MyBatis*Repository`).
* **Option 2: Spring Data JPA / Hibernate** — Annotate domain entities with `@Entity`, use derived queries and JPQL/EntityGraphs for both reads and writes.
* **Option 3: Spring JDBC (`JdbcTemplate` / `JdbcClient`)** — Write inline SQL and manual `RowMapper` classes in Java.

## Decision Outcome

Chosen option: **Option 1 — CQRS data access backed by MyBatis (`mybatis-spring-boot-starter:3.0.3`).**

* **Read path (Queries):** REST controllers and GraphQL datafetchers call `*QueryService` classes (`ArticleQueryService`, `CommentQueryService`, `ProfileQueryService`, `TagsQueryService`, `UserQueryService`). These query MyBatis read-service mappers in `io.spring.application.readservice` (`ArticleReadService`, `ArticleFavoritesReadService`, `CommentReadService`, `TagReadService`, `UserReadService`, `UserRelationshipReadService`), whose SQL lives in `src/main/resources/mapper/*ReadService.xml`. They project directly into flat DTOs (`ArticleData`, `CommentData`, `ProfileData`, `UserData`, `ArticleStatsData`) and batch-enrich extra fields (favorite counts, user favorited flags, following flags) to avoid N+1 queries. High-read, low-churn lookups (`tags`, `articleCounts`) are cached via Caffeine (`CacheConfig`).
* **Write path (Commands):** Controllers and mutations call command services (`ArticleCommandService`, `CommentCommandService`, `FavoriteService`, `FollowService`, `UserService`, `AuthService`), which load/construct domain aggregates (`Article`, `Comment`, `User`, `ArticleFavorite`, `ArticleBookmark`, `FollowRelation`, `Tag`) and persist them through `core` repository interfaces (`ArticleRepository`, `CommentRepository`, `UserRepository`, `TagRepository`, `ArticleFavoriteRepository`, `ArticleBookmarkRepository`). Concrete `MyBatis*Repository` classes in `io.spring.infrastructure.repository` delegate to `io.spring.infrastructure.mybatis.mapper.*` interfaces and XML mappers, evicting Caffeine caches on mutations.
* **Observability & Types:** `MyBatisConfig` registers `SqlMetricsInterceptor` (timing every statement as `mybatis.statement` and logging queries slower than `sql.slow-query-threshold`) and `DateTimeHandler` maps Joda `DateTime` columns.

## Consequences

### Positive

* Zero JPA/Hibernate lazy-initialization exceptions, dirty-checking surprises, or accidental N+1 cascades.
* Read queries can be optimized independently (e.g., `V7__add_read_path_indexes.sql`, batched ID lookups, keyset cursor pagination) without altering domain aggregates.
* Domain classes in `io.spring.core` remain plain Java objects with no persistence framework annotations.
* Every SQL statement is explicit, reviewable in XML, and instrumented with Micrometer percentiles (`0.5, 0.95, 0.99`).

### Negative

* More boilerplate than Spring Data JPA: each new entity or query requires a Java mapper interface, XML `<select>`/`<insert>`/`<update>` mapping, and result map maintenance.
* SQL differences between PostgreSQL and SQLite must be accounted for in mappers and vendor-specific Flyway migrations (`db/migration/postgresql` vs `db/migration/sqlite`).
* Write-side mutations must manually coordinate `@CacheEvict` for cached read keys (`tags`, `articleCounts`).
