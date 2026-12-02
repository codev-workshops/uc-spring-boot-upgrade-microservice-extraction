# Migration notes: boot32-upgrade

Target: Java 17 + Spring Boot 3.2.12 + Gradle 8.x wrapper, with an intermediate stop on
Java 11 + Spring Boot 2.7.18 (phase1) before the `javax` -> `jakarta` migration (phase2).

Each phase owns only its own `## <phase>` section below.

## phase1

Gradle 8 + Spring Boot 2.7.18, still on Java 11 and `javax.*`.

### Versions (old -> new)

| Component | Old | New |
|---|---|---|
| Gradle wrapper | 7.4 | 8.14.3 |
| Spring Boot (plugin + BOM) | 2.6.3 | 2.7.18 |
| Spring Framework | 5.3.15 | 5.3.31 |
| Spring Security | 5.6.1 | 5.7.11 |
| io.spring.dependency-management | 1.0.11.RELEASE | 1.1.7 |
| DGS framework (starter + `graphql-dgs-platform-dependencies`) | 4.9.21 | 5.5.5 |
| DGS codegen Gradle plugin | 5.0.6 | 5.12.4 |
| graphql-java | 17.3 | 19.5 (`ext['graphql-java.version']`) |
| Kotlin stdlib (DGS runtime dep) | 1.6.10 | 1.7.20 (`ext['kotlin.version']`) |
| Spotless plugin | 6.2.1 | 6.25.0 |
| JaCoCo | 0.8.7 | 0.8.12 |
| mybatis-spring-boot-starter (+ `-test`) | 2.2.2 | 2.3.2 (MyBatis 3.5.14, mybatis-spring 2.1.2) |
| Flyway | 8.0.5 | 8.5.13 (Boot-managed) |
| Tomcat | 9.0.56 | 9.0.83 |
| Jackson | 2.13.1 | 2.13.5 |
| Hibernate Validator | 6.2.0.Final | 6.2.5.Final |
| Mockito (`mockito-inline` now Boot-managed) | 4.0.0 | 4.5.1 |
| PostgreSQL JDBC | 42.3.10 (pin) | 42.3.10 (pin kept; Boot 2.7.18 manages 42.3.8) |
| Selenium (effective, test only) | 3.141.59 (Boot 2.6 downgraded the declared 4.15.0) | 4.15.0 (`ext['selenium.version']`) |
| sqlite-jdbc (tests) | 3.36.0.3 | 3.36.0.3 |
| jjwt | 0.11.2 | 0.11.2 |

### What changed

- `WebSecurityConfig` no longer extends the deprecated `WebSecurityConfigurerAdapter`; it exposes a
  `SecurityFilterChain` `@Bean`. The access rules, filter order, CORS, CSRF and session policy are unchanged
  (`authorizeRequests()`/`antMatchers()` are kept: they are not deprecated on Security 5.7, and switching to
  `authorizeHttpRequests()` changes semantics; leave that to phase2 with `requestMatchers()`).
- `GraphQLCustomizeExceptionHandler` implements `handleException(...)` (returns `CompletableFuture`) instead
  of the `onException(...)` that graphql-java 19 deprecates; tests call `handleException(...).join()`.
- DGS moved to the Boot 2.7 line (5.5.x) and is aligned through the `graphql-dgs-platform-dependencies` BOM.
  Codegen 5.12.4 itself pulls `graphql-dgs-platform` 5.5.1, so keeping the starter at 4.9.21 would have mixed
  4.9 and 5.5 jars.
- Codegen >= 5.1 no longer maps the schema's `PageInfo` type to `graphql.relay.PageInfo` implicitly;
  `generateJava` now has `typeMapping = ["PageInfo": "graphql.relay.PageInfo"]`, so the generated
  connection types are the same as before.
- `build.gradle` Gradle 8/9 fixes: `java { sourceCompatibility/targetCompatibility }` instead of top-level
  properties; explicit `testRuntimeOnly 'org.junit.platform:junit-platform-launcher'`; the Spotless target
  excludes `build/**` and `.gradle/**`. Gradle 8 fails the build when `spotlessJava`'s tree overlaps other
  tasks' outputs. The only Java files under `build/` are generated ones, which were excluded before, so the
  set of checked files is unchanged.
- `src/test/java/io/spring/selenium/pages/BasePage.java` uses `WebDriverWait(driver, Duration)`: Selenium 4.15
  removed the `long` constructor. Only `seleniumTest` uses it, and that task is not part of the build.
- AGENTS.md and README version references are updated to 2.7.18.

- DGS 5.x `DgsRestController` reads the body as `byte[]` and decodes raw `application/graphql` bodies as
  UTF-8 regardless of the declared charset (4.9.21 took a `String` decoded with the request charset). The new
  `io.spring.graphql.GraphQLRequestCharsetFilter` re-encodes `application/graphql` bodies sent to the DGS
  endpoint (`dgs.graphql.path`, default `/graphql`, any method, resolved within the servlet mapping; other
  routes are never buffered) declared in a non-UTF-8
  charset (e.g. `charset=ISO-8859-1`) to UTF-8 before DGS reads them, so mutations keep storing the
  text the client sent. `GraphQLRequestCharsetFilterTest` covers this (the end-to-end test fails without the filter).

- The Gradle wrapper was regenerated with `./gradlew wrapper --gradle-version 8.14.3` (run twice), so
  `gradle-wrapper.jar` (sha256 `7d3a4ac4...6172`, matching services.gradle.org), `gradlew`, `gradlew.bat` and
  `gradle-wrapper.properties` (`networkTimeout`, `validateDistributionUrl`) are the 8.14.3 versions.
- `GraphQLRequestCharsetFilter` reads the endpoint path from DGS's `DgsWebMvcConfigurationProperties`
  (`dgs.graphql.path`) instead of duplicating the default.

### Forced GraphQL HTTP changes (DGS 4.9.21 -> 5.5.5)

DGS 5.x `DgsRestController` always runs its built-in `DefaultDgsGraphQLRequestHeaderValidator`
(strict GraphQL Content-Type predicate, a CSRF protection; it is not a replaceable bean in 5.5.5) and
rejects an empty `query` itself. Checked with MockMvc against `main` and this branch:

| `POST /graphql` request | DGS 4.9.21 (`main`) | DGS 5.5.5 (phase1) |
|---|---|---|
| JSON body, `Content-Type: text/plain` | 200 | 415 `Unsupported media type.` |
| JSON body, no `Content-Type` | 200 | 415 |
| `{"query":""}` as `application/json` | 200 with `errors[0].extensions.errorType = BAD_REQUEST` | 400 with the same `errorType` (`GraphQL operations must contain a non-empty query`) |
| `application/json` / `application/graphql` with a valid query | 200 | 200 (unchanged) |
| empty body | 400 | 400 (unchanged) |

The frontend and all tests send `application/json`, so they are unaffected. `GraphQLHttpContractTest`
pins this contract so phase2 sees any further change. No other REST or GraphQL API change (URLs,
payloads, status codes) is intended or observed: the 228 tests that `main` has (52 classes) pass unchanged
apart from the `handleException` call sites, plus 5 charset-filter tests and 3 HTTP-contract tests.

### Remaining deprecation warnings (cannot be fixed on this phase's versions)

- "Executing Gradle on JVM versions 16 and lower has been deprecated": the gate runs Gradle on JDK 11;
  goes away in phase2 (JDK 17).
- `org.gradle.api.plugins.Convention` type: emitted by `com.netflix.dgs.codegen` 5.x
  (`CodegenPlugin.apply`). Fixed by moving to codegen 6.x with DGS 8.x in phase2.
- `LenientConfiguration.getFiles()`: emitted by the Boot 2.7 Gradle plugin (`BootJar`/`ResolvedDependencies`).
  Fixed by Boot 3.x.
- `Task.project` at execution time: emitted by codegen 5.x `generateJava`.
- Groovy space-assignment warnings come from the VM's `~/.gradle/init.d/maven-mirror.gradle`
  (`url mirror`), not the repo.

### Gotchas / hand-offs to later phases

- `./gradlew bootBuildImage` still fails on Docker 29 with Boot 2.7.18 (`/v1.24/images/create` -> 400);
  use the bootJar + `eclipse-temurin` fallback in README.
- The `io.spring.dependency-management` plugin overrides the DGS platform's strict graphql-java constraint
  with Boot's managed version, so `ext['graphql-java.version']` is required; in phase2 set it to whatever the
  chosen DGS 8.x BOM requires (or drop it if Boot 3.2's managed version matches), and replace
  `ext['kotlin.version']` / `ext['selenium.version']` the same way.
- phase2 should: move the codegen plugin to the line matching DGS (codegen 6.x for DGS 8.x) and re-check the
  `PageInfo` typeMapping; migrate `antMatchers` -> `requestMatchers` and permit `DispatcherType.FORWARD`/`ERROR`
  (otherwise `/graphiql` returns 401); restore trailing-slash matching if needed; drop
  `junit-platform-launcher` only if Gradle stops warning.
- Postgres pin: Boot 3.2.12 is expected to manage a newer 42.x driver; phase2 can drop `ext['postgresql.version']`
  after confirming the resolved version.
- Keep `GraphQLRequestCharsetFilter` (move to `jakarta.servlet`) while DGS decodes `application/graphql` as
  UTF-8 only; `GraphQLRequestCharsetFilterTest` will show whether it is still needed. It injects
  `DgsWebMvcConfigurationProperties`; re-check that class name/package on DGS 8.x.
- `GraphQLHttpContractTest` pins the DGS 5 415/400 behaviour above; if DGS 8.x changes it, document the
  change rather than silently updating the test.

### Gates

| Gate | Command | Result |
|---|---|---|
| build_java11 | `export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64 PATH=/usr/lib/jvm/java-11-openjdk-amd64/bin:$PATH && ./gradlew clean build` | PASS: 236 tests, 0 failures/errors/skips; spotlessCheck passes; JaCoCo instruction coverage 81.74% (gate 80%) |

## phase2

Java 17 + Spring Boot 3.2.12, `javax.*` -> `jakarta.*`.

### Versions (old -> new)

| Component | Old (phase1) | New |
|---|---|---|
| Java (`sourceCompatibility`/`targetCompatibility`, `.java-version`) | 11 | 17 |
| Spring Boot (plugin + BOM) | 2.7.18 | 3.2.12 |
| Spring Framework | 5.3.31 | 6.1.15 |
| Spring Security | 5.7.11 | 6.2.8 |
| DGS framework (`graphql-dgs-platform-dependencies` BOM, imported via `dependencyManagement`) | 5.5.5 | 8.7.1 |
| DGS codegen Gradle plugin | 5.12.4 | 6.3.0 |
| graphql-java | 19.5 (`ext` pin) | 21.5 (DGS 8.7.1 BOM; `ext['graphql-java.version']` removed) |
| Kotlin stdlib (DGS runtime dep) | 1.7.20 (`ext` pin) | 1.9.25 (Boot-managed; `ext['kotlin.version']` removed) |
| mybatis-spring-boot-starter (+ `-test`) | 2.3.2 | 3.0.3 (MyBatis 3.5.14, mybatis-spring 3.0.3) |
| jjwt (api/impl/jackson) | 0.11.2 | 0.12.6 |
| Flyway | 8.5.13 | 9.22.3 (Boot-managed; PostgreSQL and SQLite still in `flyway-core`) |
| PostgreSQL JDBC | 42.3.10 (`ext` pin) | 42.6.2 (Boot-managed; pin removed) |
| Tomcat | 9.0.83 | 10.1.33 |
| Hibernate Validator | 6.2.5.Final | 8.0.1.Final |
| Micrometer | 1.9.x | 1.12.13 |
| logstash-logback-encoder | 7.2 | 7.4 (Logback 1.4.14) |
| REST Assured (tests) | 4.5.1 | 5.3.2 (Boot-managed; 4.x `spring-mock-mvc` is `javax.servlet`) |
| Mockito | 4.5.1 + `mockito-inline` | 5.7.0 (inline mock maker is the default; `mockito-inline` dropped) |
| Selenium (test only) | 4.15.0 (`ext` pin) | 4.15.0 (pin kept; Boot 3.2 manages 4.14.x) |
| Lombok | 1.18.30 | 1.18.36 (Boot-managed) |
| sqlite-jdbc (tests) | 3.36.0.3 | 3.36.0.3 |
| Gradle wrapper | 8.14.3 | 8.14.3 |

### What changed

- Every `javax.servlet`, `javax.validation` and `javax.annotation` import is now `jakarta.*`; only JDK
  packages (`javax.crypto`) remain.
- `WebSecurityConfig` uses the Security 6 lambda DSL and `authorizeHttpRequests`. The access rules are the
  same list in the same order, written as explicit `AntPathRequestMatcher.antMatcher(...)` matchers so the
  path semantics stay those of Security 5's `antMatchers` (e.g. anonymous `GET /tags/` is still 401,
  `GET /articles/` still 200). `DispatcherType.FORWARD` and `ERROR` are permitted: Security 6 authorizes every
  dispatch, which otherwise made `/graphiql` (forwards to its static page) and Boot's `/error` page 401.
- Trailing-slash matching: Spring 6 no longer maps `/articles/` to `/articles`. `io.spring.WebMvcConfig` turns
  `PathMatchConfigurer.setUseTrailingSlashMatch(true)` back on (deprecated in Spring 6.0 but still supported
  in 6.1; `UrlHandlerFilter` only exists from Spring 6.2 / Boot 3.4).
- `CustomizeExceptionHandler`: `handleMethodArgumentNotValid` takes `HttpStatusCode`. Spring 6's
  `ResponseEntityExceptionHandler` fills the body of the framework exceptions it handles (malformed JSON,
  415, 405, type mismatch, ...) with an RFC 7807 `ProblemDetail`; `createResponseEntity` drops it so those
  responses keep Spring 5's empty body. Spring 6.1 also raises `NoResourceFoundException` for unmapped paths;
  `handleNoResourceFoundException` hands it back to the container (`sendError(404)`) so Boot's error JSON
  (`timestamp/status/error/path`) is rendered as before.
- `DefaultJwtService` uses the jjwt 0.12 API (`Keys.hmacShaKeyFor`, `subject`/`expiration`,
  `Jwts.parser().verifyWith(...).parseSignedClaims(...)`, `getPayload()`). As with 0.11's `signWith(key)`, the
  HMAC algorithm follows the key length (the default 86-byte secret -> HS512). `DefaultJwtServiceTest` checks
  that tokens signed by the jjwt 0.11.2 service (default secret and a 60-byte secret) are still accepted.
- `build.gradle`: Java 17; the DGS BOM is imported through `dependencyManagement { imports { mavenBom ... } }`
  because codegen 6.3.0's `graphql-dgs-codegen-shared-core` requests the DGS 5.5.1 platform; the
  graphql-java, Kotlin and PostgreSQL `ext` pins are gone (the resolved versions above are newer).
- `GraphQLRequestCharsetFilter` (now `jakarta.servlet`) is still needed: DGS 8.7.1 still decodes
  `application/graphql` bodies as UTF-8 only (`GraphQLRequestCharsetFilterTest.storesLatin1GraphQLMutationTextUnchanged`
  fails without the filter). `com.netflix.graphql.dgs.webmvc.autoconfigure.DgsWebMvcConfigurationProperties`
  has the same name/package in DGS 8.7.1.
- New `HttpCompatibilityTest` (real server, random port) pins the behaviour above: trailing slash, exact-path
  access rules, empty framework error bodies, Boot 404 error JSON, `/graphiql` 200, actuator security, and
  signup/login with a 100-byte password. It passes unchanged on `main` (Boot 2.7.18 / JDK 11) and here.
- New `lombok.config` sets `lombok.addLombokGeneratedAnnotation = false`. Lombok 1.18.36 (managed by Boot 3.2)
  marks the code it generates with `@lombok.Generated`, which JaCoCo silently drops from the 80% gate
  (coverage would read 97.6% because Lombok getters/equals/hashCode stop being counted). The config keeps the
  gate measuring the same classes as on `main`.
- README (Java 17, `bootBuildImage` note, `eclipse-temurin:17-jre` fallback), AGENTS.md (3.2.12 / Java 17)
  and `.java-version` (17) are updated. The Helm chart references no Java image (the backend image is built
  by the user), so it is unchanged.

### Boot 3 regressions checked

Compared with a real-server probe of ~50 requests on `main` and on this branch:

| Area | Result |
|---|---|
| `/graphiql` (FORWARD) and `/error` (ERROR dispatch) | 200 / unchanged (dispatcher types permitted) |
| Trailing slash (`/articles/`, `/user/`, `/tags/` authenticated) | 200, unchanged (`WebMvcConfig`) |
| Framework 400/405/415 bodies | empty, unchanged (`createResponseEntity`) |
| Unknown path (authenticated) | 404 with Boot error JSON, unchanged |
| BCrypt > 72 bytes | unchanged: Security 6.2.8 does not reject long passwords (the check came in 6.3); signup/login with 100 bytes still work |
| Actuator `health`/`info` anonymous, `metrics`/`prometheus` authenticated | unchanged; `/actuator/prometheus` serves metrics on PostgreSQL |
| JSON logging + `correlationId` MDC (`CorrelationIdFilter`, LogstashEncoder) | unchanged; correlation IDs logged and `X-Correlation-Id` returned |
| PostgreSQL 15 runtime (Flyway 9.22.3, seeds, REST + GraphQL mutation) | works (manual run of the boot jar) |

### Forced changes (documented, not restorable without patching DGS / graphql-java)

| Request | phase1 (DGS 5.5.5) | phase2 (DGS 8.7.1) |
|---|---|---|
| `POST /graphql` with `text/plain` or no Content-Type (and `GET /graphql` without a query) | 415, body `Unsupported media type.` (`application/json`) | 415, empty body (DGS 8 throws `HttpMediaTypeNotSupportedException`, rendered by `CustomizeExceptionHandler`) |
| GraphQL errors without a source location (e.g. empty query) | `"locations":[]` | `locations` omitted (graphql-java 21) |
| GraphQL field errors | `"locations":[]` | `"locations":[{"line":1,"column":3}]` (graphql-java 21 fills them) |
| `operationName` that is a number, boolean or object | 400, `Invalid GraphQL request - operationName must be a String` | 400 either way: numbers/booleans are coerced to text and fail as `Unknown operation named '123'` (GraphQL `ValidationError` JSON); an object fails as `Invalid query - No content to map to input.` |
| Invalid JSON body to `/graphql` | 400, Jackson message mentions `(byte[])` | 400, message mentions `(org.apache.catalina.connector.CoyoteInputStream)` |

Status codes, URLs and success payloads are unchanged; `GraphQLHttpContractTest` passes unmodified.

### Remaining deprecation warnings

- `org.gradle.api.plugins.Convention`: still emitted by DGS codegen 6.3.0 (the last 6.x); fixed by codegen
  7+/8.x, which pairs with DGS 9+/Boot 3.3+.
- `setUseTrailingSlashMatch` is deprecated (suppressed in `WebMvcConfig`); on Boot 3.4+/Spring 6.2 replace it
  with a `UrlHandlerFilter` registered before Spring Security.
- Groovy space-assignment warnings come from the VM's `~/.gradle/init.d/maven-mirror.gradle`, not the repo.

### Gotchas / hand-offs to later phases

- The repo blueprint still installs/defaults to JDK 11 (`JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64` in its
  `java` knowledge). From this phase on the build needs JDK 17: export
  `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 PATH=$JAVA_HOME/bin:$PATH` before every Gradle run, and the
  blueprint should make JDK 17 the default.
- `./gradlew bootBuildImage` still fails on Docker 29 with Boot 3.2.12 (`/v1.24/images/create` -> 400); use the
  bootJar + `eclipse-temurin:17-jre` fallback in README.
- Spring Boot 3.2 is out of OSS support; Security 6.2.8 and other 3.2.12-managed versions carry known CVEs
  (e.g. CVE-2025-22228 is fixed only in 6.3.8+/6.4.4+). Any CVE phase should plan Boot 3.4+.
- Before adopting Security 6.3+: BCrypt then rejects passwords > 72 bytes, so signup needs a length
  validation (or the `HttpCompatibilityTest` 100-byte password case must be revisited as a documented change).
- Keep the explicit `antMatcher(...)` security matchers unless the trailing-slash/`MvcRequestMatcher` semantics
  are re-verified with `HttpCompatibilityTest`.

### Gates

| Gate | Command | Result |
|---|---|---|
| build_java17 | `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 PATH=/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH && ./gradlew clean build` | PASS: BUILD SUCCESSFUL; 244 tests, 0 failures/errors/skipped (236 existing + 6 in `HttpCompatibilityTest` + 2 in `DefaultJwtServiceTest`); spotlessCheck passed; JaCoCo instruction coverage 81.87% (6588/8047; gate and exclusions unchanged) |
| versions | `... && ./gradlew -q dependencyInsight --dependency spring-boot --configuration runtimeClasspath && ./gradlew --version` | PASS: every `org.springframework.boot` artifact resolves to 3.2.12; Gradle 8.14.3 |
| no_javax_ee | `grep -rnE 'import (static )?javax\.' src build.gradle \| grep -vE 'javax\.(crypto\|net\|security\|sql\|naming\|xml\|management\|imageio)\.' \|\| true` | PASS: empty output |

## phase3

Deprecation cleanup and final verification. No dependency versions change in this phase.

### What changed

- `build.gradle` enables `-Xlint:deprecation,removal` for every `JavaCompile` task
  (`tasks.withType(JavaCompile).configureEach { options.compilerArgs += [...] }`), so `compileJava`
  (including the DGS codegen sources) and `compileTestJava` report deprecated/for-removal API use, except
  the one documented `@SuppressWarnings("deprecation")` in `WebMvcConfig` (see "Remaining warnings").
- With the flag on, javac reports **zero** deprecation/removal warnings in main, test and generated sources.
  Phase1 and phase2 had already moved off every deprecated API (Security 6 lambda DSL and
  `authorizeHttpRequests`, jjwt 0.12 builder/parser API, graphql-java `handleException`, Selenium
  `WebDriverWait(Duration)`, Mockito 5 without `mockito-inline`, `HttpStatusCode` in
  `ResponseEntityExceptionHandler`), so no source change was needed. Removing the one remaining suppression
  (below) makes javac print `warning: [deprecation] setUseTrailingSlashMatch(Boolean) in PathMatchConfigurer
  has been deprecated`, which confirms the flag is active.
- No runtime deprecation warnings: the test logs (`build/test-results`) contain no `deprecat` messages, and
  no property in `application*.properties` is deprecated on Boot 3.2.
- Gradle prints no deprecation warning that comes from `build.gradle` or `settings.gradle`
  (`--warning-mode all --stacktrace`).
- No REST or GraphQL behaviour change in this phase.

### Remaining warnings (with reasons)

| Warning | Source | Why it stays |
|---|---|---|
| `@SuppressWarnings("deprecation")` on `WebMvcConfig.configurePathMatch` (`PathMatchConfigurer.setUseTrailingSlashMatch(true)`) | repo source | No non-deprecated replacement on Spring 6.1.15: the only other switch, `PathPatternParser.setMatchOptionalTrailingSeparator`, is deprecated too, and `UrlHandlerFilter` exists only from Spring 6.2 / Boot 3.4. Dropping it would break trailing-slash URLs (`HttpCompatibilityTest`). Replace it with `UrlHandlerFilter` when moving to Boot 3.4+, but keep the access-rule contract: a filter that rewrites `/tags/` -> `/tags` before Spring Security makes anonymous `GET /tags/` match the public `/tags` rule (200 instead of the 401 that `HttpCompatibilityTest.accessRulesUseExactPaths` pins). Register it after the security filter chain (or add matching security rules) and re-run `HttpCompatibilityTest`. This supersedes the "before Spring Security" hint in `## phase2`. |
| Gradle: `The org.gradle.api.plugins.Convention type has been deprecated` | `com.netflix.dgs.codegen` 6.3.0 plugin internals (`CodegenPlugin.apply(CodegenPlugin.kt:46)`) | Plugin-internal, not the build script. 7.0.3 still emits it; codegen 8.x pairs with DGS 9+/Boot 3.3+, so it is off this version line. |
| Gradle: Groovy space-assignment (`url mirror`) | VM init script `~/.gradle/init.d/maven-mirror.gradle` written by the repo blueprint | Not in the repo. The blueprint should write `url = mirror`. |
| javac `Note: ... uses unchecked or unsafe operations` | `GraphQLCustomizeExceptionHandler`, some tests | `-Xlint:unchecked` is not part of this phase's scope (no deprecation/removal involved). |

The pre-existing `@SuppressWarnings("serial")` (`InvalidRequestException`) and the IntelliJ-only
`@SuppressWarnings("SpringJavaAutowiringInspection")` (`JwtTokenFilter`) do not hide deprecations.

### Final summary of the migration

#### Versions (before the migration -> after phase3)

| Component | Before (`main` pre-phase1) | After |
|---|---|---|
| Java | 11 | 17 |
| Gradle wrapper | 7.4 | 8.14.3 |
| Spring Boot | 2.6.3 | 3.2.12 |
| Spring Framework | 5.3.15 | 6.1.15 |
| Spring Security | 5.6.1 | 6.2.8 |
| io.spring.dependency-management | 1.0.11.RELEASE | 1.1.7 |
| DGS framework | 4.9.21 | 8.7.1 |
| DGS codegen plugin | 5.0.6 | 6.3.0 |
| graphql-java | 17.3 | 21.5 |
| MyBatis Spring Boot starter | 2.2.2 | 3.0.3 |
| jjwt | 0.11.2 | 0.12.6 |
| Flyway | 8.0.5 | 9.22.3 |
| PostgreSQL JDBC | 42.3.10 | 42.6.2 |
| Tomcat | 9.0.56 | 10.1.33 |
| Hibernate Validator | 6.2.0.Final | 8.0.1.Final |
| Mockito | 4.0.0 | 5.7.0 |
| REST Assured (tests) | 4.x | 5.3.2 |
| Spotless plugin | 6.2.1 | 6.25.0 |
| JaCoCo | 0.8.7 | 0.8.12 |
| Selenium (test only, effective) | 3.141.59 | 4.15.0 |

#### Deprecations fixed (all phases)

- `WebSecurityConfigurerAdapter` -> `SecurityFilterChain` bean (phase1); `authorizeRequests`/`antMatchers` ->
  `authorizeHttpRequests` + `AntPathRequestMatcher.antMatcher(...)`, lambda DSL (phase2).
- graphql-java `onException` -> `handleException` (phase1).
- `javax.*` EE packages -> `jakarta.*` (phase2).
- jjwt 0.11 `setSubject`/`setExpiration`/`parserBuilder`/`parseClaimsJws` -> 0.12 `subject`/`expiration`/
  `parser().verifyWith(...).parseSignedClaims(...)` (phase2).
- Selenium `WebDriverWait(driver, long)` -> `WebDriverWait(driver, Duration)` (phase1).
- `mockito-inline` dropped (inline mock maker is the Mockito 5 default) (phase2).
- `ResponseEntityExceptionHandler.handleMethodArgumentNotValid(..., HttpStatus, ...)` -> `HttpStatusCode` (phase2).
- Gradle: top-level `sourceCompatibility` -> `java { }` block, explicit `junit-platform-launcher`, Spotless
  target excludes `build/**` (phase1); codegen 6.3.0 and the Boot 3.2 Gradle plugin removed the `Task.project` execution-time and
  Boot 2.7 `LenientConfiguration.getFiles()` warnings (phase2).

#### Forced behaviour changes

Only the GraphQL HTTP edge cases documented in `## phase1` (DGS 5: 415 for `text/plain`/missing
Content-Type, 400 for an empty query) and `## phase2` (DGS 8 / graphql-java 21: empty 415 body,
`locations` differences, `operationName` coercion, Jackson parse-error wording). REST URLs, payloads and
status codes are unchanged (`HttpCompatibilityTest`, `GraphQLHttpContractTest`).

#### Hand-offs

- The repo blueprint still defaults to JDK 11 and writes the init script with `url mirror`; it should default
  to JDK 17 and use `url = mirror`.
- Boot 3.2 is out of OSS support (Security 6.2.8 has known CVEs); a follow-up should plan Boot 3.4+, replacing
  `setUseTrailingSlashMatch` with `UrlHandlerFilter` (after Spring Security, see above), moving codegen to 8.x with DGS 9+, and adding signup
  password-length validation for Security 6.3+ BCrypt (72-byte limit).

### Gates

| Gate | Command | Result |
|---|---|---|
| build_java17 | `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 PATH=/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH && ./gradlew clean build` | PASS: BUILD SUCCESSFUL; 244 tests, 0 failures/errors/skipped; spotlessCheck passed; JaCoCo instruction coverage 81.87% (6588/8047; gate 80%, exclusions unchanged); Java 17 |
| versions | `... && ./gradlew -q dependencyInsight --dependency spring-boot --configuration runtimeClasspath && ./gradlew --version` | PASS: every `org.springframework.boot` artifact resolves to 3.2.12; Gradle 8.14.3 |
| no_javax_ee | `grep -rnE 'import (static )?javax\.' src build.gradle \| grep -vE 'javax\.(crypto\|net\|security\|sql\|naming\|xml\|management\|imageio)\.' \|\| true` | PASS: empty output |
| deprecations | `... && ./gradlew clean compileJava compileTestJava --warning-mode all --rerun-tasks` | PASS: exit 0; 0 javac deprecation/removal warnings (generated DGS sources included); the only Gradle deprecations are the codegen 6.3.0 `Convention` warning and the VM init-script warnings listed above |
