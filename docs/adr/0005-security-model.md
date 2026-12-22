# 0005. Stateless JWT Security Model

## Status: Accepted

## Context and Problem Statement

The application exposes both a REST API (with mixed public and authenticated endpoints) and a GraphQL endpoint (`/graphql`, where every operation shares a single HTTP path). Clients include browser SPAs, mobile/CLI clients, and automated test suites. We needed an authentication and authorization model that is stateless, conforms to the RealWorld JWT contract, enforces REST authorization centrally, and supports per-operation authorization for GraphQL.

## Decision Drivers

* Stateless authentication suitable for horizontal scaling and SPA frontends without server-side HTTP sessions.
* Compatibility with the RealWorld `Authorization: Token <jwt>` header while also supporting standard `Authorization: Bearer <jwt>` (used by Swagger UI and standard HTTP clients).
* Centralized, auditable URL-level authorization for REST endpoints with a deny-by-default fallback.
* Fine-grained per-operation authentication for `/graphql`, where public queries (e.g., `articles`, `tags`, `profile`) and authenticated operations (e.g., `feed`, `me`, `createArticle`) share one HTTP route.

## Considered Options

* **Option 1: Stateless HMAC-signed JWT filter + centralized `WebSecurityConfig` + GraphQL `SecurityUtil`** — Validate JWTs in `JwtTokenFilter`, enforce REST rules in `WebSecurityConfig.securityFilterChain`, and check `SecurityUtil.getCurrentUser()` inside GraphQL resolvers.
* **Option 2: Server-side session cookies (`JSESSIONID`)** — Stateful Spring Security sessions with CSRF tokens.
* **Option 3: OAuth2 / OIDC Resource Server with external IdP** — Delegate user registration, login, and token issuance to an external identity provider.

## Decision Outcome

Chosen option: **Option 1 — Stateless JWT authentication with centralized REST rules and per-operation GraphQL checks.**

* **Token issuance & validation (`DefaultJwtService`):** Uses `jjwt` (`0.12.6`) with an HMAC signing key loaded from `jwt.secret` (minimum 64 bytes for HS512, no hardcoded default) and configurable expiry `jwt.sessionTime` (default 86,400s). Tokens carry the user ID in `sub` and are issued by `POST /users`, `POST /users/login`, and GraphQL `createUser`/`login`. Passwords are hashed with BCrypt (`app.security.bcrypt-strength`, default 10).
* **Servlet filter chain (`JwtTokenFilter` & `CorrelationIdFilter`):** `WebSecurityConfig` configures `SessionCreationPolicy.STATELESS`, disables CSRF, returns `401 Unauthorized` via `HttpStatusEntryPoint`, and registers `CorrelationIdFilter` before `JwtTokenFilter` before `UsernamePasswordAuthenticationFilter`. `JwtTokenFilter` extracts the second whitespace-delimited token from the `Authorization` header (accepting both `Token <jwt>` and `Bearer <jwt>`), verifies the signature via `JwtService`, loads the `User` from `UserRepository`, and stores `UsernamePasswordAuthenticationToken(user, token, emptyList)` in `SecurityContextHolder`. Keeping the raw JWT in `credentials` lets `CurrentUserApi` and `MeDatafetcher` echo the active token without re-parsing headers.
* **Centralized REST rules (`WebSecurityConfig`):**
  * `permitAll`: `FORWARD`/`ERROR` dispatches, `OPTIONS` preflight, `/graphiql`, `/graphql`, `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**`, `/voyager`, `/voyager.html`, `POST /users`, `POST /users/login`, `GET /articles/**` (except `/articles/feed` and `/articles/bookmarked` which are matched earlier as `.authenticated()`), `GET /profiles/**`, `GET /tags`, `GET /stats/**`, and `/actuator/health/**`, `/actuator/info`.
  * `authenticated`: `GET /articles/feed`, `GET /articles/bookmarked`, `/actuator/**`, and `anyRequest().authenticated()` as the fallback.
* **Per-operation GraphQL auth (`SecurityUtil`):** Because `/graphql` must be `permitAll` at the HTTP layer, `JwtTokenFilter` still populates `SecurityContextHolder` whenever a valid token is present. GraphQL datafetchers and mutations call `SecurityUtil.getCurrentUser()` (which filters out `AnonymousAuthenticationToken`) and throw `AuthenticationException` (mapped by `GraphQLExceptionHandler`) when authentication is required. Domain ownership checks (e.g., author-only article/comment edits and deletes) are enforced in `AuthorizationService`.

## Consequences

### Positive

* Completely stateless backend with no session store; works seamlessly with REST, GraphQL, Swagger UI (`bearerAuth`), and RealWorld frontends (`Token <jwt>`).
* All REST access rules live in one place (`WebSecurityConfig`) with a fail-closed `anyRequest().authenticated()` default and matching `@SecurityRequirements({})` annotations in OpenAPI.
* Public endpoints that optionally personalize responses (`GET /articles`, `GET /articles/{slug}`, `GET /profiles/{username}`, `GET /stats/trending`) automatically receive the authenticated `User` when a valid token is sent and `null` otherwise.

### Negative

* `JwtTokenFilter` performs a `UserRepository.findById` lookup on every authenticated request; while simple and immediately aware of deleted users, it adds a DB read per request.
* Stateless JWTs cannot be revoked individually before `jwt.sessionTime` expires without introducing a token denylist or rotating `jwt.secret`.
* Because `/graphql` is `permitAll`, forgetting a `SecurityUtil.getCurrentUser()` check in a new GraphQL resolver would expose that operation publicly; GraphQL auth tests (such as `ArticleDatafetcherFeedAuthTest`) are therefore essential.
