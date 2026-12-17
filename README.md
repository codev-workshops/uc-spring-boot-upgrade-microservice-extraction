# ![RealWorld Example App using Kotlin and Spring](example-logo.png)

[![Actions](https://github.com/gothinkster/spring-boot-realworld-example-app/workflows/Java%20CI/badge.svg)](https://github.com/gothinkster/spring-boot-realworld-example-app/actions)

> ### Spring boot + MyBatis codebase containing real world examples (CRUD, auth, advanced patterns, etc) that adheres to the [RealWorld](https://github.com/gothinkster/realworld-example-apps) spec and API.

This codebase was created to demonstrate a fully fledged full-stack application built with Spring boot + Mybatis including CRUD operations, authentication, routing, pagination, and more.

For more information on how to this works with other frontends/backends, head over to the [RealWorld](https://github.com/gothinkster/realworld) repo.

# *NEW* GraphQL Support  

Following some DDD principles. REST or GraphQL is just a kind of adapter. And the domain layer will be consistent all the time. So this repository implement GraphQL and REST at the same time.

The GraphQL schema is https://github.com/gothinkster/spring-boot-realworld-example-app/blob/master/src/main/resources/schema/schema.graphqls and the visualization looks like below.

![](graphql-schema.png)

And this implementation is using [dgs-framework](https://github.com/Netflix/dgs-framework) which is a quite new java graphql server framework.
# How it works

The application uses Spring Boot (Web, Mybatis).

* Use the idea of Domain Driven Design to separate the business term and infrastructure term.
* Use MyBatis to implement the [Data Mapper](https://martinfowler.com/eaaCatalog/dataMapper.html) pattern for persistence.
* Use [CQRS](https://martinfowler.com/bliki/CQRS.html) pattern to separate the read model and write model.

And the code is organized as this:

1. `api` is the web layer implemented by Spring MVC
2. `core` is the business model including entities and services
3. `application` is the high-level services for querying the data transfer objects
4. `infrastructure`  contains all the implementation classes as the technique details

# Security

Integration with Spring Security and add other filter for jwt token process.

The signing key is read from the `JWT_SECRET` environment variable. There is no default: the application fails to start without it.

## Configuration

Secrets have no defaults in `application.properties` and must come from the environment (Kubernetes `Secret`, CI secret store, or your shell for local runs). All other backend tunables have defaults matching the previous hardcoded values and can be overridden via environment variables or `helm/realworld/values.yaml` (`config.*`):

| Variable | Required | Default | Purpose |
| --- | --- | --- | --- |
| `JWT_SECRET` | yes | — | HMAC key for signing JWTs; at least 64 bytes (HS512). Generate with `openssl rand -base64 64 \| tr -d '\n'` |
| `DB_PASSWORD` | yes | — | PostgreSQL password |
| `DB_HOST` | no | `localhost` | PostgreSQL hostname |
| `DB_PORT` | no | `5432` | PostgreSQL port |
| `DB_NAME` | no | `realworld` | PostgreSQL database name |
| `DB_USER` | no | `realworld` | PostgreSQL username |
| `JWT_SESSION_TIME` | no | `86400` | JWT token lifetime in seconds |
| `DEFAULT_IMAGE` | no | `https://static.productionready.io/images/smiley-cyrus.jpg` | Default avatar URL assigned to new users |
| `SQL_SLOW_QUERY_THRESHOLD` | no | `200ms` | Slow SQL `WARN` logging threshold (Spring Boot `Duration`) |
| `CACHE_SPEC` | no | `maximumSize=1000,expireAfterWrite=60s,recordStats` | Caffeine cache specification for `tags` and `articleCounts` |
| `MYBATIS_STATEMENT_TIMEOUT` | no | `3000` | MyBatis default statement timeout in seconds |
| `PAGINATION_DEFAULT_LIMIT` | no | `20` | Default page size for REST and GraphQL queries |
| `PAGINATION_MAX_LIMIT` | no | `100` | Maximum page size for REST offset/limit queries |
| `PAGINATION_CURSOR_MAX_LIMIT` | no | `1000` | Maximum page size for GraphQL cursor connections |
| `BCRYPT_STRENGTH` | no | `10` | BCrypt password hashing cost factor (`4`–`31`) |
| `CORS_ALLOWED_ORIGINS` | no | `*` | Comma-separated allowed CORS origins (set to your frontend origin in production; `values-prod.yaml` uses `https://realworld.example.com`) |
| `CORS_ALLOWED_METHODS` | no | `HEAD,GET,POST,PUT,DELETE,PATCH` | Comma-separated allowed CORS HTTP methods |
| `CORS_ALLOWED_HEADERS` | no | `Authorization,Cache-Control,Content-Type,X-Correlation-Id` | Comma-separated allowed CORS request headers (`X-Correlation-Id` is always included) |
| `CORS_EXPOSED_HEADERS` | no | `X-Correlation-Id` | Comma-separated exposed CORS response headers (`X-Correlation-Id` is always included) |

Frontend build-time overrides (`frontend/lib/utils/constant.ts`):

| Variable | When read | Default | Purpose |
| --- | --- | --- | --- |
| `NEXT_PUBLIC_DEFAULT_PROFILE_IMAGE` | build time | `https://static.productionready.io/images/smiley-cyrus.jpg` | Fallback profile avatar URL in the UI |
| `NEXT_PUBLIC_DEFAULT_LIMIT` | build time | `20` | Default article page size in the UI |

Tests use the `test` profile (`src/test/resources/application-test.properties`), which sets an obviously fake `jwt.secret` (`test-secret-do-not-use-...`) and needs no environment variables.

**Rotation:** earlier commits shipped a fallback `JWT_SECRET` in `application.properties`. It is in public git history, so treat it as compromised: any deployment that ran without `JWT_SECRET` must set a new one (this invalidates tokens signed with the old key).

## Secrets detection

[gitleaks](https://github.com/gitleaks/gitleaks) scans for hardcoded secrets using `.gitleaks.toml` (default rules plus a `spring-jwt-secret` rule, with JWT test fixtures allowlisted). `.gitleaksignore` holds the baseline of historical findings that were removed and must be rotated.

- **CI:** the `Secrets scan (gitleaks)` job scans the full git history on every pull request and push to `main`, and fails on new findings.
- **Pre-commit:** install [pre-commit](https://pre-commit.com) and run `pre-commit install` once per clone; `.pre-commit-config.yaml` then runs gitleaks on staged changes before each commit.
- **Manually:** `gitleaks git .` (full history) or `gitleaks dir .` (working tree).

# Database

The application uses PostgreSQL. Connection settings come from environment variables (defaults in brackets): `DB_HOST` (`localhost`), `DB_PORT` (`5432`), `DB_NAME` (`realworld`), `DB_USER` (`realworld`), `DB_PASSWORD` (required, no default).

Tests use an in-memory SQLite database (`application-test.properties`), so `./gradlew test` needs no running database. See [SCHEMA_CHANGES.md](SCHEMA_CHANGES.md) for how migrations are split per database.

## Sample Data & Login Credentials

The application includes seed data with sample users, articles, tags, comments, and social interactions. You can log in with any of these accounts:

| Username | Email | Password |
|----------|-------|----------|
| johndoe | john@example.com | password123 |
| janedoe | jane@example.com | password123 |
| bobsmith | bob@example.com | password123 |

**Seed data includes:**
- 3 users with profiles
- 5 articles on Spring Boot, REST APIs, Microservices, Docker, and Testing
- 7 tags (java, spring-boot, web-development, tutorial, best-practices, microservices, api-design)
- 5 comments on articles
- 6 article favorites
- 4 follow relationships between users

# Getting started

## Backend (Spring Boot)

You'll need Java 17 and a PostgreSQL database, for example:

    docker run -d -p 127.0.0.1:5432:5432 -e POSTGRES_DB=realworld -e POSTGRES_USER=realworld -e POSTGRES_PASSWORD=realworld postgres:15
    export DB_PASSWORD=realworld JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
    ./gradlew bootRun

Flyway creates the schema and loads the seed data on first start; data persists across restarts.

To test that it works, open a browser tab at http://localhost:8080/tags .  
Alternatively, you can run

    curl http://localhost:8080/tags

## Frontend (Next.js)

You'll need Node.js installed. **Recommended: Node v14-16** (specified in `frontend/.nvmrc`).

If using `nvm`, switch to the correct version:
```bash
cd frontend
nvm use
```

Then install and run:
```bash
npm install
npm run dev
```

The frontend will run on http://localhost:3000 and connect to the backend on port 8080.

**Note**: On Node 17+ (OpenSSL 3), webpack 4 needs `NODE_OPTIONS=--openssl-legacy-provider` for `npm run dev` and `npm run build`. Node 14-16 (and the `node:16` Docker image) need no extra flags.

### How the frontend reaches the backend

The browser calls the backend through the same-origin path prefix `/api` (e.g. `/api/articles` → backend `/articles`). Server-side rendering (`getInitialProps`) calls the backend directly. The frontend's own `pages/api/[...path].ts` route proxies `/api/*` to the backend, so the same setup works in `npm run dev`, in `docker run` and behind an Ingress.

| Variable | When read | Default | Purpose |
| --- | --- | --- | --- |
| `BACKEND_INTERNAL_URL` | runtime (Next server only) | `http://localhost:8080` | Backend base URL for SSR fetches and the `/api` proxy |
| `NEXT_PUBLIC_API_URL` | **build time** (inlined into the browser bundle) | unset → `/api` | Optional absolute backend URL for the browser; leave unset so one image works everywhere |
| `PORT` | runtime | `3000` | Port `next start` listens on |

### Frontend Docker image

```bash
cd frontend
docker build -t realworld-frontend .
docker run -p 3000:3000 --add-host=host.docker.internal:host-gateway \
  -e BACKEND_INTERNAL_URL=http://host.docker.internal:8080 realworld-frontend
```

Behind an Ingress, either send every path to the frontend (port 3000) and let it proxy `/api`, or route the `/api` prefix straight to the backend (port 8080) with the `/api` prefix stripped and everything else to the frontend. The backend has no `/api` context path, so the prefix must be stripped.

# Try it out with [Docker](https://www.docker.com/)

You'll need Docker installed.
	
    ./gradlew bootBuildImage --imageName spring-boot-realworld-example-app
    docker network create realworld
    docker run -d --name realworld-db --network realworld -e POSTGRES_DB=realworld -e POSTGRES_USER=realworld -e POSTGRES_PASSWORD=realworld postgres:15
    until docker exec realworld-db pg_isready -h localhost -U realworld -d realworld; do sleep 1; done
    docker run -p 8081:8080 --network realworld -e DB_HOST=realworld-db -e DB_PASSWORD=realworld \
      -e JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')" spring-boot-realworld-example-app

# Deploy to Kubernetes with Helm

The `helm/realworld/` chart deploys the Spring Boot backend, Next.js frontend, Ingress (`ingress-nginx`), optional HPA, and an optional in-cluster PostgreSQL instance.

## 1. Build both container images

```bash
# Backend image (Spring Boot Cloud Native Buildpacks; requires Java 17)
./gradlew bootBuildImage --imageName spring-boot-realworld-example-app

# Frontend image (leave NEXT_PUBLIC_API_URL unset so one image works across environments)
docker build -t realworld-frontend ./frontend
```

> **Note (Docker Engine 29+):** `bootBuildImage` (still true on Spring Boot 3.2.12) uses Docker API `v1.24`, which Docker Engine 29+ (`MinAPI >= 1.40`) rejects. On Docker 29+, build the fat JAR (`./gradlew bootJar`) and wrap `build/libs/*.jar` in an `eclipse-temurin:17-jre` image tagged `spring-boot-realworld-example-app:latest`.

If deploying to a local `kind` cluster, load both images into the cluster:

```bash
kind load docker-image spring-boot-realworld-example-app:latest realworld-frontend:latest
```

## 2. Configuration and secrets

The chart wires non-secret settings via a `ConfigMap` (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, optional `SPRING_PROFILES_ACTIVE`) and sensitive values via a `Secret` (`DB_PASSWORD`, `JWT_SECRET`). The frontend receives `BACKEND_INTERNAL_URL` pointing at the backend `ClusterIP` Service (`:8080`).

- **PostgreSQL**: Enabled in-cluster by default in `values-dev.yaml` (`postgres.enabled: true`, 1-replica Deployment + PVC). Disabled in `values-prod.yaml`, where `config.dbHost` must point to an external managed PostgreSQL instance; Flyway runs migrations and seed scripts on backend startup (the backend waits for Postgres via an init container).
- **Secrets**: `JWT_SECRET` must be at least 64 bytes (HS512). In production, do not commit credentials in values files — create a Kubernetes `Secret` via an external secrets manager (External Secrets Operator, Sealed Secrets, Vault, etc.) containing `DB_PASSWORD` and `JWT_SECRET`, and set `secret.existingSecret`.
- **Ingress routing**: `/api/*` routes to the backend (`:8080`) with the `/api` prefix stripped (`rewrite-target: /$2`), and `/*` routes to the frontend (`:3000`). Bare `/user`, `/profile`, and `/articles` paths stay on the frontend.

## 3. Install on a local cluster (dev)

With `ingress-nginx` installed on your cluster:

```bash
helm install realworld ./helm/realworld -f helm/realworld/values-dev.yaml
```

Wait for all pods to become ready, then test through the Ingress (using the `realworld.local` Host header):

```bash
curl -H "Host: realworld.local" http://localhost/api/tags
curl -H "Host: realworld.local" http://localhost/
```

## 4. Production deployment

`helm/realworld/values-prod.yaml` disables in-cluster Postgres, omits Flyway seed migrations, enforces PostgreSQL TLS (`dbSslMode: verify-full`, verified against the CA in the `realworld-db-ca` Secret set by `config.dbCaCert`; create it from your provider's CA bundle, e.g. `kubectl create secret generic realworld-db-ca --from-file=ca.crt=global-bundle.pem` for AWS RDS), enables the backend HPA (min 2, max 10, 70% CPU), raises resource limits, pins image tags, and enables TLS with `cert-manager` annotations. Tag and push both images to your registry matching `backend.image` and `frontend.image` in `values-prod.yaml` before deploying:

```bash
helm upgrade --install realworld ./helm/realworld -f helm/realworld/values-prod.yaml \
  --set config.dbHost=postgres.prod.example.com \
  --set secret.existingSecret=realworld-prod-secrets
```

# Try it out with a RealWorld frontend

The entry point address of the backend API is at http://localhost:8080, **not** http://localhost:8080/api as some of the frontend documentation suggests.

# Run test

The repository contains a lot of test cases to cover both api test and repository test.

    ./gradlew test

# Code format

Use spotless for code format.

    ./gradlew spotlessJavaApply

# Incident response

- **Runbook:** [RUNBOOK.md](RUNBOOK.md) — triage, diagnostic commands (`kubectl`, Actuator, `jcmd`), recovery procedures, and known observability gaps for the Spring Boot backend.
- **Diagnostics script:** [scripts/collect-diagnostics.sh](scripts/collect-diagnostics.sh) — collects timestamped Actuator health/info/metrics snapshots (and optional `kubectl exec` `jcmd` thread dump and VM flags with `--pod`).
- **Incident template:** [.github/ISSUE_TEMPLATE/incident.yml](.github/ISSUE_TEMPLATE/incident.yml) — GitHub issue form for tracking incidents with Spring Boot diagnostic attachments.

# Help

Please fork and PR to improve the project.
