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

The secret key is stored in `application.properties`.

# Database

It uses a ~~H2 in-memory database~~ sqlite database (for easy local test without losing test data after every restart), can be changed easily in the `application.properties` for any other database.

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

You'll need Java 11 installed.

    ./gradlew bootRun

**Note**: `bootRun` automatically cleans and recreates the database with seed data on each run to avoid Flyway migration conflicts during development.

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

**Note**: The `npm run dev` script includes `NODE_OPTIONS=--openssl-legacy-provider` for compatibility with newer Node versions, but Node 14-16 is still recommended for best compatibility.

# Configuration (Environment Variables)

Runtime settings in `src/main/resources/application.properties` can be overridden via environment variables:

| Environment Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:sqlite:dev.db` | JDBC connection URL |
| `DB_DRIVER` | `org.sqlite.JDBC` | JDBC driver class name |
| `DB_USERNAME` | *(empty)* | Database username |
| `DB_PASSWORD` | *(empty)* | Database password |
| `JWT_SECRET` | *(dev default)* | HS512 JWT signing secret (override in production) |
| `JWT_SESSION_TIME` | `86400` | JWT expiration time in seconds |
| `IMAGE_DEFAULT` | `https://static.productionready.io/images/smiley-cyrus.jpg` | Default user profile image URL |
| `SERVER_PORT` | `8080` | HTTP server port |
| `MYBATIS_LOG_LEVEL` | `INFO` | Log level for MyBatis read service and mappers |
| `SHUTDOWN_TIMEOUT` | `20s` | Graceful shutdown timeout per lifecycle phase |

# Actuator Endpoints

Spring Boot Actuator exposes unauthenticated health and info endpoints for monitoring and Kubernetes probes:

- `GET /actuator/health` — overall health status (`show-details=never`)
- `GET /actuator/health/liveness` — Kubernetes liveness probe (`livenessState`)
- `GET /actuator/health/readiness` — Kubernetes readiness probe (`readinessState` + DataSource check)
- `GET /actuator/info` — application info

# Try it out with [Docker](https://www.docker.com/)

You'll need Docker installed.

Build the multi-stage image using the `Dockerfile`:

```bash
docker build -t spring-boot-realworld-example-app:latest .
docker run -p 8080:8080 \
  -e JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')" \
  spring-boot-realworld-example-app:latest
```

Verify the container is healthy:

```bash
curl http://localhost:8080/actuator/health
```

# Deploy to Kubernetes

1. Create the required `conduit-secrets` Secret (do not commit real credentials):

```bash
kubectl create secret generic conduit-secrets \
  --from-literal=DB_URL='jdbc:postgresql://postgres:5432/conduit' \
  --from-literal=DB_USERNAME='conduit' \
  --from-literal=DB_PASSWORD='change-me' \
  --from-literal=JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
```

2. Apply the Deployment and ClusterIP Service:

```bash
kubectl apply -f k8s/deployment.yaml
```

**Note**: SQLite is file-based and cannot be shared across pods. Running with `replicas: 2` requires an external database configured via `DB_URL` (and `DB_DRIVER` if not using SQLite); otherwise set `replicas: 1`.

# Try it out with a RealWorld frontend

The entry point address of the backend API is at http://localhost:8080, **not** http://localhost:8080/api as some of the frontend documentation suggests.

# Run test

The repository contains a lot of test cases to cover both api test and repository test.

    ./gradlew test

# Code format

Use spotless for code format.

    ./gradlew spotlessJavaApply

# Help

Please fork and PR to improve the project.
