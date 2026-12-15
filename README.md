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

The JWT signing key is read from the `JWT_SECRET` environment variable; it is never stored in the repository. See [Configuration](#configuration).

## Configuration

Sensitive settings in `src/main/resources/application.properties` come from environment variables:

| Variable | Required | Default | Purpose |
|----------|----------|---------|---------|
| `JWT_SECRET` | yes | none (startup fails without it) | HS512 signing key for JWTs; must be at least 64 bytes |
| `JWT_SESSION_TIME` | no | `86400` | Token lifetime in seconds |
| `DB_URL` | no | `jdbc:sqlite:dev.db` | JDBC URL |
| `DB_USERNAME` | no | empty | Database user |
| `DB_PASSWORD` | no | empty | Database password |

Generate a local signing key with:

    export JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')"

Tests use the `test` profile (`application-test.properties`), which sets a fake test-only `jwt.secret`, so `./gradlew test` needs no environment variables.

## Secret scanning

[gitleaks](https://github.com/gitleaks/gitleaks) scans for hardcoded secrets using `.gitleaks.toml` (the default rules plus a BCrypt hash rule). `.gitleaksignore` lists reviewed false positives only.

- Scan locally: `gitleaks detect --source . -v`
- Pre-commit hook with the [pre-commit](https://pre-commit.com) framework: `pip install pre-commit && pre-commit install`
- Without the framework (needs `gitleaks` on your `PATH`): `git config core.hooksPath scripts/git-hooks`
- Pull requests: `.github/workflows/gitleaks.yml` runs `gitleaks/gitleaks-action`. Because this repository belongs to an organization, the action needs a `GITLEAKS_LICENSE` repository or organization secret (free key from [gitleaks.io](https://gitleaks.io)). Repository admins should make the `gitleaks` check required in branch protection so pull requests with findings cannot merge.

# Database

It uses a ~~H2 in-memory database~~ sqlite database (for easy local test without losing test data after every restart), can be changed with the `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` environment variables.

## Sample Data & Login Credentials

The Flyway migration `V2__seed_data.sql` loads sample users, articles, tags, comments, and social interactions. **The seed users are for local development only:** their shared password is public, so never apply `V2` to a shared or production database (set `SPRING_FLYWAY_TARGET=1` to stop after the schema migration), and change the password of any seeded account that already exists outside local development. You can log in locally with any of these accounts:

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

You'll need Java 11 installed and `JWT_SECRET` set (see [Configuration](#configuration)).

    export JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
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

# Try it out with [Docker](https://www.docker.com/)

You'll need Docker installed.
	
    ./gradlew bootBuildImage --imageName spring-boot-realworld-example-app
    docker run -p 8081:8080 -e JWT_SECRET spring-boot-realworld-example-app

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
