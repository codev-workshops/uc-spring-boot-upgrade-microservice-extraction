# Load tests (Gatling)

Gatling 3.11 simulations (Java DSL) under [`src/gatling/java/io/spring/perf`](../src/gatling/java/io/spring/perf),
wired with the `io.gatling.gradle` plugin. They live in their own `gatling` source set and never run as part of
`test`, `check`, JaCoCo or PIT.

| Simulation | What it does |
|---|---|
| `RestApiSimulation` | `POST /users` (unique user) → `POST /users/login` (saves `user.token`) → follows 5 seeded authors, then loops: `GET /articles` (plain, `tag`, `author`, `favorited`, `offset`), `GET /articles/feed`, `GET /articles/{slug}` (seeded), `POST /articles` → `GET`/`PUT /articles/{slug}` → `POST`/`GET /articles/{slug}/comments` → `GET /tags` → `DELETE /articles/{slug}` |
| `GraphQLSimulation` | `createUser` + `login` mutations (saves `data.login.user.token`), `followUser` ×5, then loops: `articles(first: 20)`, `feed(first: 20)`, `article(slug:)`, `createArticle`, `updateArticle`, `addComment`, `tags`, two nested N+1 probes (`profile(username: "johndoe") { profile { feed(first: 10) … } }` and `article(slug:) { comments(first: 20) { edges { node { body article { slug } } } } }`), `deleteArticle` |
| `CombinedRealisticSimulation` | Register + login + follow, load the home page (feed + tags) and one article, then each iteration picks one operation: ~70% REST reads (25% list, 10% filtered list, 25% single article, 10% tags), ~15% REST feed, ~10% GraphQL queries, ~5% writes (3% create article, 2% comment), so REST and GraphQL share the same Hikari pool |

Every request authenticates with `Authorization: Token #{token}`. Reads use CSV feeders of rows that
`seed-large-dataset.sql` creates ([`src/gatling/resources/data`](../src/gatling/resources/data): 1,000 article slugs,
500 usernames, 50 tags). Each virtual user registers a fresh `gl<random>` account, so runs don't collide. The REST and
GraphQL journeys delete the articles they create; the combined mix keeps its new articles and comments.

## 1. Start Postgres, the app and seed data

```bash
docker run -d --name rw-pg -e POSTGRES_USER=realworld -e POSTGRES_PASSWORD=realworld -e POSTGRES_DB=realworld \
  -p 127.0.0.1:5432:5432 postgres:16 -c max_connections=200
./gradlew bootJar && java -jar build/libs/*-SNAPSHOT.jar   # Flyway creates the schema + the small V2 seed
# once the app is up (seed needs the migrated schema; run it once per fresh database):
docker exec -i rw-pg psql -q -U realworld -d realworld < perf/seed-large-dataset.sql
```

The datasource defaults (`localhost:5432/realworld`, user/password `realworld`) come from
`src/main/resources/application.properties` and can be overridden with `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`,
`DB_PASSWORD`. For load tests, lower the SQL debug logging that `application.properties` enables:
`--logging.level.io.spring.infrastructure.mybatis.mapper=INFO --logging.level.io.spring.application.readservice.ArticleReadService=INFO`.
`perf/profile.sh` remains the single-request latency + `pg_stat_statements` profiler.

## 2. Run

```bash
./gradlew gatlingRun                                   # all three simulations, one after another
./gradlew gatlingRun-RestApiSimulation                 # one simulation (also gatlingRun-GraphQLSimulation,
./gradlew gatlingRun --simulation io.spring.perf.CombinedRealisticSimulation   # gatlingRun-CombinedRealisticSimulation)

# smoke run (~25 s per simulation)
./gradlew gatlingRun -Dusers=3 -DwarmupUsers=1 -DwarmupDuration=5s -DrampDuration=5s -Dduration=15s
```

Reports: `build/reports/gatling/<simulation>-<timestamp>/index.html`. The task fails when an assertion fails.
Set `io.gatling.http.engine.response` to `DEBUG` in `src/gatling/resources/logback.xml` to log failed requests.

## Load profile

| Property | Default | Meaning |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | Target app |
| `users` | `100` | Peak concurrent virtual users |
| `warmupUsers` / `warmupDuration` | `10` / `30s` | First users, arriving evenly (`rampUsers(10).during(30s)`) |
| `rampDuration` | `2m` | The other `users - warmupUsers` arrive evenly (`rampUsers(90).during(2m)`) |
| `duration` | `5m` | Sustained load at `users` concurrent users after the ramp |
| `pause` | `1s` | Mean think time between requests (uniform 0.5×–1.5×); `0` = no think time |

Durations take `300`, `30s`, `5m`, `1h`, `500ms` or ISO-8601 (`PT5M`). Each virtual user keeps looping its scenario
until warmup + ramp + `duration` has elapsed since the first user started (then finishes its current iteration), so the
run holds a closed population of `users` concurrent users for the steady window: ≈ 7.5–8 min per simulation by default.

## Assertions

| Scope | Threshold |
|---|---|
| Global, every simulation | successful requests ≥ 99%; p95 ≤ 2,000 ms; p99 ≤ 5,000 ms |
| `GET /tags`, `gql tags` (cached) | p95 ≤ 500 ms |
| `GET /articles/{slug}`, `gql article` | p95 ≤ 1,000 ms |
| `GET /articles/feed` | p95 ≤ 3,000 ms; p99 ≤ 8,000 ms (p99 only in the REST simulation) |
| `gql feed` | p95 ≤ 3,000 ms; p99 ≤ 8,000 ms (GraphQL simulation) |
| `gql profile.feed (nested)`, `gql article.comments (nested)` | p95 ≤ 3,000 ms |

## Baseline results

Default profile (`./gradlew gatlingRun`: 10 → 100 users over 2.5 min, then 5 min sustained, 1 s mean think time),
run on 2026-12-05 against the boot JAR (SQL debug logging off) and Postgres 16 in Docker on the same 8-vCPU / 32 GB
VM, with `seed-large-dataset.sql` loaded (≈ 52k articles, 2.5k users, 106k comments). Every assertion passed. The only
errors were article-list `NullPointerException`s: 1 of 2,670 `GET /articles` calls in `RestApiSimulation` (HTTP 500)
and 2 of 3,700 `gql articles` calls in `GraphQLSimulation`. They happened when another user deleted an article between
the page query and the favorite-count lookup in `ArticleQueryService`. That is now fixed: on the same setup, re-runs
of `RestApiSimulation` (38,010 requests) and `GraphQLSimulation` (37,830 requests) had 0 failed requests. The tables
below are from the earlier baseline run.

Throughput is the mean over the whole run, ramp included. Times are in ms. Load generator, app and database
share one host, so treat these as a relative baseline for regressions, not production capacity.

### RestApiSimulation

| Endpoint | Requests | p50 (ms) | p95 (ms) | p99 (ms) | Throughput (req/s) | Error rate |
|---|---:|---:|---:|---:|---:|---:|
| `POST /users` | 100 | 76 | 81 | 149 | 0.2 | 0.00% |
| `POST /users/login` | 100 | 74 | 81 | 90 | 0.2 | 0.00% |
| `POST /profiles/{username}/follow` | 500 | 2 | 2 | 4 | 1.1 | 0.00% |
| `GET /articles` | 2,670 | 7 | 24 | 55 | 5.7 | 0.04% |
| `GET /articles?tag` | 2,670 | 29 | 63 | 105 | 5.7 | 0.00% |
| `GET /articles?author` | 2,670 | 4 | 16 | 46 | 5.7 | 0.00% |
| `GET /articles?favorited` | 2,670 | 5 | 21 | 52 | 5.7 | 0.00% |
| `GET /articles?offset` | 2,670 | 9 | 28 | 58 | 5.7 | 0.00% |
| `GET /articles/feed` | 2,670 | 4 | 19 | 52 | 5.7 | 0.00% |
| `GET /articles/{slug}` | 5,340 | 2 | 13 | 42 | 11.5 | 0.00% |
| `POST /articles` | 2,670 | 3 | 21 | 50 | 5.7 | 0.00% |
| `PUT /articles/{slug}` | 2,670 | 3 | 16 | 51 | 5.7 | 0.00% |
| `POST /articles/{slug}/comments` | 2,670 | 2 | 14 | 40 | 5.7 | 0.00% |
| `GET /articles/{slug}/comments` | 2,670 | 2 | 9 | 33 | 5.7 | 0.00% |
| `GET /tags` | 2,670 | 1 | 5 | 20 | 5.7 | 0.00% |
| `DELETE /articles/{slug}` | 2,670 | 2 | 12 | 37 | 5.7 | 0.00% |
| **All requests** | 38,080 | 3 | 30 | 73 | 81.9 | 0.00% |

### GraphQLSimulation

| Endpoint | Requests | p50 (ms) | p95 (ms) | p99 (ms) | Throughput (req/s) | Error rate |
|---|---:|---:|---:|---:|---:|---:|
| `gql createUser` | 100 | 77 | 115 | 145 | 0.2 | 0.00% |
| `gql login` | 100 | 74 | 124 | 155 | 0.2 | 0.00% |
| `gql followUser` | 500 | 2 | 7 | 26 | 1.1 | 0.00% |
| `gql articles` | 3,700 | 9 | 70 | 143 | 8.0 | 0.05% |
| `gql feed` | 3,700 | 10 | 72 | 147 | 8.0 | 0.00% |
| `gql article` | 3,700 | 3 | 23 | 55 | 8.0 | 0.00% |
| `gql createArticle` | 3,700 | 4 | 34 | 75 | 8.0 | 0.00% |
| `gql updateArticle` | 3,700 | 3 | 29 | 56 | 8.0 | 0.00% |
| `gql addComment` | 3,700 | 3 | 23 | 48 | 8.0 | 0.00% |
| `gql tags` | 3,700 | 1 | 12 | 29 | 8.0 | 0.00% |
| `gql profile.feed (nested)` | 3,700 | 6 | 41 | 76 | 8.0 | 0.00% |
| `gql article.comments (nested)` | 3,700 | 5 | 44 | 88 | 8.0 | 0.00% |
| `gql deleteArticle` | 3,700 | 2 | 22 | 42 | 8.0 | 0.00% |
| **All requests** | 37,700 | 4 | 39 | 91 | 81.8 | 0.01% |

### CombinedRealisticSimulation

| Endpoint | Requests | p50 (ms) | p95 (ms) | p99 (ms) | Throughput (req/s) | Error rate |
|---|---:|---:|---:|---:|---:|---:|
| `GET /articles/{slug}` | 9,272 | 2 | 5 | 32 | 20.5 | 0.00% |
| `GET /articles` | 9,152 | 3 | 12 | 40 | 20.2 | 0.00% |
| `GET /articles/feed` | 5,547 | 5 | 11 | 46 | 12.3 | 0.00% |
| `GET /tags` | 3,734 | 1 | 2 | 10 | 8.3 | 0.00% |
| `POST /articles` | 1,101 | 3 | 7 | 42 | 2.4 | 0.00% |
| `GET /articles?offset` | 971 | 5 | 14 | 49 | 2.1 | 0.00% |
| `GET /articles?author` | 937 | 4 | 9 | 36 | 2.1 | 0.00% |
| `GET /articles?favorited` | 929 | 6 | 12 | 42 | 2.1 | 0.00% |
| `GET /articles?tag` | 909 | 29 | 49 | 92 | 2.0 | 0.00% |
| `POST /articles/{slug}/comments` | 707 | 2 | 6 | 28 | 1.6 | 0.00% |
| `gql feed` | 647 | 9 | 22 | 128 | 1.4 | 0.00% |
| `gql articles` | 628 | 9 | 25 | 113 | 1.4 | 0.00% |
| `gql article` | 619 | 2 | 7 | 28 | 1.4 | 0.00% |
| `gql profile.feed (nested)` | 598 | 5 | 14 | 50 | 1.3 | 0.00% |
| `gql tags` | 590 | 1 | 2 | 8 | 1.3 | 0.00% |
| `gql article.comments (nested)` | 585 | 4 | 19 | 74 | 1.3 | 0.00% |
| `POST /profiles/{username}/follow` | 500 | 2 | 3 | 11 | 1.1 | 0.00% |
| `POST /users` | 100 | 77 | 124 | 187 | 0.2 | 0.00% |
| `POST /users/login` | 100 | 75 | 122 | 142 | 0.2 | 0.00% |
| **All requests** | 37,626 | 3 | 23 | 61 | 83.2 | 0.00% |

To refresh: run `./gradlew gatlingRun` and copy p50 / p95 / p99 (`percentiles1/3/4`), `meanNumberOfRequestsPerSecond` and
KO / total from each report's `js/stats.json` (or the report's statistics table).
