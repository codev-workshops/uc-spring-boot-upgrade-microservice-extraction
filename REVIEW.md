# Review rules

## Hardcoded configuration

Flag every configuration value that a PR hardcodes in source code, build files, or deployment files, in the monolith (`src/`), any extracted `*-service/` module, and `frontend/`. Examples:

- URLs, hostnames, ports, and service base URLs (for example `http://localhost:8081` in a REST client)
- Credentials, secrets, API keys, tokens, and JWT signing keys
- Timeouts, retry counts, pool sizes, page sizes, and other limits
- File paths, database URLs, and database file names
- Feature toggles and environment-specific values

Report each one as its own finding. Start the finding title with "Hardcoded" (for example "Hardcoded comments-service base URL") and say which environment variable it should come from.

Expected fix:

- Spring Boot: a property in the module's `application.properties` written as `key=${ENV_VAR:default}`, bound with `@ConfigurationProperties` or `@Value`. Secrets have no real default.
- Next.js frontend: `process.env.NEXT_PUBLIC_<NAME>` in `frontend/lib/utils/constant.ts`.
- Every new variable is listed in `.env.example`.

Only flag values introduced or changed by the PR. Constants with no environment-specific meaning (HTTP status codes, field names, test fixtures under `src/test/`) are not configuration.
