# 0002. Dual REST and GraphQL APIs

## Status: Accepted

## Context and Problem Statement

The RealWorld specification defines a canonical JSON REST API (`{"article": ...}`, `{"user": ...}`, `{"profile": ...}` envelopes) consumed by existing Conduit frontends, load tests, and compatibility suites. At the same time, modern frontend clients benefit from GraphQL's typed schema, nested object resolution, and Relay cursor pagination. We needed to decide how to expose GraphQL alongside REST without duplicating business logic or breaking REST compatibility.

## Decision Drivers

* Maintain 100% compatibility with the RealWorld REST API contract (including root-wrapped request/response payloads and status codes).
* Provide a first-class GraphQL interface for clients that want nested queries and cursor-based pagination.
* Share all validation, authorization, and persistence logic through `io.spring.application` services.
* Avoid forcing every incremental REST feature to block on GraphQL schema changes when not needed by GraphQL clients.

## Considered Options

* **Option 1: REST as the complete primary API, GraphQL as a co-located alternative frontend interface** — Keep REST (`io.spring.api`) and GraphQL (`io.spring.graphql`) side by side in the same Spring Boot app, both delegating to `io.spring.application`.
* **Option 2: GraphQL-only API** — Replace REST controllers with `/graphql`.
* **Option 3: Separate GraphQL BFF service** — Run a standalone GraphQL gateway that calls the REST API over HTTP.

## Decision Outcome

Chosen option: **Option 1 — Dual REST and GraphQL APIs sharing the application layer.**

Both transports sit at the edge of the monolith and call the same query services (`ArticleQueryService`, `CommentQueryService`, `ProfileQueryService`, `TagsQueryService`, `UserQueryService`) and command services (`ArticleCommandService`, `CommentCommandService`, `FavoriteService`, `FollowService`, `UserService`, `AuthService`).

### Documented Asymmetry

REST is the complete API surface; GraphQL is an alternative interface with intentional differences:

| Capability | REST (`io.spring.api`) | GraphQL (`io.spring.graphql`) |
| --- | --- | --- |
| Bookmarks (`POST/DELETE /articles/{slug}/bookmark`, `GET /articles/bookmarked`) | Supported (`ArticleBookmarkApi`, `ArticlesApi`) | Not exposed |
| Article engagement stats (`GET /articles/{slug}/stats`) | Supported (`ArticleStatsApi`) | Not exposed |
| Trending articles (`GET /stats/trending`) | Supported (`StatsApi`) | Not exposed |
| Pagination | Offset/limit (`Page`: `offset`, `limit`) | Relay cursor pagination (`ArticlesConnection`, `CommentsConnection`, `PageInfo` via `first`/`after`/`last`/`before`) |
| Nested field resolution | Flat/embedded DTOs per endpoint | On-demand nested resolvers (`Profile.articles`, `Profile.favorites`, `Profile.feed`, `Article.comments`, `Comment.article`) |
| Validation error shape | HTTP 422 JSON (`{"errors": {"field": [...]}}` via `RestExceptionHandler`) | Typed `UserResult = UserPayload \| Error` union on `createUser` mutation, plus `GraphQLExceptionHandler` for other operations |
| Interactive docs | Swagger UI (`/swagger-ui.html`) & OpenAPI 3 (`/v3/api-docs`) | GraphiQL (`/graphiql`) & GraphQL Voyager (`/voyager`) |

## Consequences

### Positive

* Existing RealWorld REST clients, Gatling REST simulations, and `HttpCompatibilityTest` continue working unchanged.
* GraphQL clients can fetch deeply nested graphs (e.g., `profile -> articles -> comments -> author`) in a single round trip with Relay cursor pagination.
* Both APIs reuse the same domain rules, caching (`tags`, `articleCounts`), and MyBatis read/write paths without an extra network hop.

### Negative

* Two API surfaces must be documented, secured, and tested (`*ApiTest` + `*DatafetcherTest` / `*MutationTest`).
* API asymmetry must be tracked explicitly so clients know which features (bookmarks, article stats, trending) are REST-only and which (Relay cursors, `UserResult` union) are GraphQL-only.
* Input validation and error handling require two adapters (`RestExceptionHandler` for REST and `GraphQLExceptionHandler` + `UserResult` union for GraphQL).
