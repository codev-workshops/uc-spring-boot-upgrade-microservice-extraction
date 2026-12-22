# 0003. Netflix DGS Framework for GraphQL

## Status: Accepted

## Context and Problem Statement

To expose the GraphQL API described in [ADR-0002](0002-dual-rest-and-graphql-apis.md) on Spring Boot 3.2, we needed a GraphQL server framework that integrates cleanly with Spring MVC, supports schema-first development from `src/main/resources/schema/schema.graphqls`, and generates strongly typed Java DTOs, input types, and field constants.

## Decision Drivers

* Schema-first workflow where `schema.graphqls` is the single source of truth.
* Compile-time Java code generation for GraphQL types, inputs, and constants (`DgsConstants`) to prevent string-literal drift between schema and resolvers.
* Native integration with Spring Boot 3.2, Spring Security (`SecurityContextHolder`), and `@SpringBootTest` / `DgsQueryExecutor` testing.
* Deterministic dependency management across DGS modules and `graphql-java`.

## Considered Options

* **Option 1: Netflix DGS Framework (`graphql-dgs-spring-boot-starter`) + `com.netflix.dgs.codegen`** — Schema-first framework with built-in Gradle codegen plugin, `DgsConstants`, `DgsData`, and `DgsQueryExecutor`.
* **Option 2: Spring for GraphQL (`spring-boot-starter-graphql`)** — Official Spring GraphQL starter with `@QueryMapping`/`@SchemaMapping`, but no bundled Java type/constant code generator.
* **Option 3: `graphql-java-kickstart` / raw `graphql-java`** — Lower-level wiring with heavier manual boilerplate and weaker Spring Boot 3 ecosystem momentum.

## Decision Outcome

Chosen option: **Option 1 — Netflix DGS Framework**, configured in `build.gradle`:

* **Codegen plugin (`build.gradle`, line 9 & lines 224-229):** `id "com.netflix.dgs.codegen" version "6.3.0"` runs the `generateJava` task against `src/main/resources/schema` into package `io.spring.graphql`, generating `io.spring.graphql.types.*`, `io.spring.graphql.client.*`, and `io.spring.graphql.DgsConstants`. `PageInfo` is explicitly mapped to `graphql.relay.PageInfo` (`typeMapping = ["PageInfo": "graphql.relay.PageInfo"]`) because codegen 5.x+ no longer maps it implicitly.
* **Platform BOM pinning (`build.gradle`, lines 92-98):** `mavenBom 'com.netflix.graphql.dgs:graphql-dgs-platform-dependencies:8.7.1'` is imported in `dependencyManagement` so every DGS module and the `graphql-java` version it builds against stay aligned on the 8.7.1 line (preventing version skew from `graphql-dgs-codegen-shared-core`).
* **Coverage exclusion (`build.gradle`, lines 57-61 & 76-80):** Generated classes (`io/spring/graphql/types/**`, `io/spring/graphql/client/**`, `io/spring/graphql/DgsConstants*`) are excluded from JaCoCo reporting and the 80% coverage gate.
* **Spring Boot 3.2 compatibility:** DGS 8.x targets Spring Boot 3.2 and Jakarta EE; `GraphQLRequestCharsetFilter` ensures request encoding compatibility on `/graphql`.

## Consequences

### Positive

* Schema edits in `src/main/resources/schema/schema.graphqls` immediately produce compile-checked Java types and `DgsConstants` field references during `./gradlew build`.
* Datafetchers (`ArticleDatafetcher`, `CommentDatafetcher`, `MeDatafetcher`, `ProfileDatafetcher`, `TagDatafetcher`) and mutations (`ArticleMutation`, `CommentMutation`, `RelationMutation`, `UserMutation`) are concise and easily tested with `DgsQueryExecutor`.
* Built-in `/graphiql` endpoint works out of the box alongside the static GraphQL Voyager page at `/voyager`.

### Negative

* Adds a third-party platform BOM (`graphql-dgs-platform-dependencies:8.7.1`) that must be upgraded in lockstep with Spring Boot major/minor upgrades.
* Requires explicitly pinning the DGS BOM to prevent transitive version conflicts introduced by the `com.netflix.dgs.codegen` Gradle plugin.
* Generated code requires explicit JaCoCo exclusions and `PageInfo` type mapping maintenance across codegen upgrades.
