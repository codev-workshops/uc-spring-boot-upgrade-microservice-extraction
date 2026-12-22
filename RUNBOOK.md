# Incident Response Runbook

Operational runbook for the RealWorld Spring Boot backend (`uc-spring-boot-upgrade-microservice-extraction`), deployed to Kubernetes via the Helm chart in `helm/realworld`.

## Service Profile & Configuration Baseline

| Area | Current Configuration | Source |
| --- | --- | --- |
| Runtime | Spring Boot 3.2.12, Java 17, MyBatis 3.0.3, PostgreSQL, Flyway, Netflix DGS GraphQL | `build.gradle` |
| Actuator exposure | `health,info,metrics,prometheus` only | `src/main/resources/application.properties` |
| Actuator auth | `/actuator/health`, `/actuator/health/**`, `/actuator/info` are public; `/actuator/**` (including `/actuator/metrics` and `/actuator/prometheus`) require `Authorization: Token <jwt>` | `src/main/java/io/spring/api/security/WebSecurityConfig.java`, `JwtTokenFilter.java` |
| Health details | `management.endpoint.health.show-details=never`, `management.endpoint.health.probes.enabled=true` | `src/main/resources/application.properties` |
| K8s probes | Liveness: `/actuator/health/liveness` (delay 30s, period 10s, timeout 3s, failures 6); Readiness: `/actuator/health/readiness` (delay 20s, period 5s, timeout 3s, failures 12) | `helm/realworld/values.yaml` |
| Prod resources | Requests `500m` CPU / `768Mi` memory; Limits `2000m` CPU / `2Gi` memory; **no JVM flags set** | `helm/realworld/values-prod.yaml`, `helm/realworld/templates/backend-deployment.yaml` |
| Prod HPA | Enabled: `minReplicas: 2`, `maxReplicas: 10`, target CPU `70%` | `helm/realworld/values-prod.yaml`, `helm/realworld/templates/backend-hpa.yaml` |
| SQL & MyBatis | `mybatis.configuration.default-statement-timeout=3000` (seconds); `sql.slow-query-threshold=200ms` (logs `WARN` + times `mybatis.statement` at p50/p95/p99) | `src/main/resources/application.properties`, `SqlMetricsInterceptor.java` |
| Caches | Caffeine caches `tags`, `articleCounts` (`maximumSize=1000,expireAfterWrite=60s,recordStats`) | `src/main/resources/application.properties` |
| Logging | JSON console output (`LogstashEncoder`), request correlation via `X-Correlation-Id` (`correlationId` MDC key) | `src/main/resources/logback-spring.xml`, `CorrelationIdFilter.java` |
| Latency SLOs | Global: success >= 99%, p95 <= 2s, p99 <= 5s; `GET /tags` p95 <= 500ms; `GET /articles/{slug}` p95 <= 1s; `GET /articles/feed` p95 <= 3s, p99 <= 8s | `perf/README.md` |

Kubernetes selectors for the backend deployment (release name assumed `realworld`, namespace `<ns>`):
- Deployment / Service / HPA: `realworld-backend`
- Container name: `backend` (init container: `wait-for-postgres`)
- Pod selector: `-l app.kubernetes.io/component=backend,app.kubernetes.io/name=realworld`

---

## Quick Diagnostics Collection

Use [`scripts/collect-diagnostics.sh`](scripts/collect-diagnostics.sh) to capture a timestamped snapshot before restarting pods:

```bash
# Public health & info endpoints only
./scripts/collect-diagnostics.sh https://realworld.example.com/api

# Include authenticated /actuator/metrics/* and /actuator/prometheus snapshots
./scripts/collect-diagnostics.sh https://realworld.example.com/api "$JWT_TOKEN"

# Also capture thread dump and JVM flags from a backend pod via kubectl exec
./scripts/collect-diagnostics.sh \
  --url http://127.0.0.1:8080 \
  --token "$JWT_TOKEN" \
  --pod realworld-backend-xxxxxxxxxx-xxxxx \
  --namespace prod \
  --out-dir ./incident-2026-12-14
```

You can also pass `REALWORLD_JWT_TOKEN` in the environment instead of `--token` to avoid exposing the token in shell history. When targeting a pod directly without going through Ingress, port-forward first:

```bash
kubectl -n <ns> port-forward svc/realworld-backend 8080:8080
```

When filing an incident using [`.github/ISSUE_TEMPLATE/incident.yml`](.github/ISSUE_TEMPLATE/incident.yml), attach only the relevant redacted excerpts rather than raw authenticated `/actuator/metrics` or `/actuator/prometheus` bundles if the issue tracker is readable by users without Actuator access; store full diagnostic bundles in a restricted internal location.

---

## Failure Mode 1: Database Connection Exhaustion

No custom `spring.datasource.hikari.*` properties are set, so Spring Boot uses HikariCP defaults (`maximumPoolSize=10`, `connectionTimeout=30000` ms) per backend replica. With prod HPA (`maxReplicas: 10`), up to 100 connections can be opened against PostgreSQL.

### Symptoms
- Elevated HTTP 500s and request latency spiking past the 2s p95 / 5s p99 SLOs.
- Application JSON logs contain `SQLTransientConnectionException: HikariPool-1 - Connection is not available, request timed out after 30000ms`.
- Readiness probe (`/actuator/health/readiness`) may remain `UP` while requests stall, or `/actuator/health` flips to `DOWN` once the DB health indicator times out.

### Diagnostic Commands

```bash
# 1. Check HikariCP metrics via Actuator (JWT required)
curl -sf -H "Authorization: Token $JWT_TOKEN" \
  "$BASE_URL/actuator/metrics/hikaricp.connections.active"
curl -sf -H "Authorization: Token $JWT_TOKEN" \
  "$BASE_URL/actuator/metrics/hikaricp.connections.pending"
curl -sf -H "Authorization: Token $JWT_TOKEN" \
  "$BASE_URL/actuator/metrics/hikaricp.connections.timeout"

# 2. Or grep Prometheus scrape for all HikariCP and MyBatis metrics
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/prometheus" \
  | grep -E '^(hikaricp_connections_(active|pending|timeout|max)|mybatis_statement_seconds)'

# 3. Inspect slow-query WARN logs (threshold: sql.slow-query-threshold=200ms)
kubectl -n <ns> logs -l app.kubernetes.io/component=backend -c backend --since=15m \
  | grep 'Slow SQL statement'

# 4. Inspect PostgreSQL active / idle-in-transaction / waiting sessions
psql "host=$DB_HOST port=5432 dbname=realworld user=realworld sslmode=verify-full" -c "
SELECT state, wait_event_type, wait_event, count(*),
       max(now() - query_start) AS max_age
FROM pg_stat_activity
WHERE datname = 'realworld'
GROUP BY 1, 2, 3
ORDER BY count(*) DESC;
"

# 5. Identify specific long-running or blocking queries
psql "host=$DB_HOST port=5432 dbname=realworld user=realworld sslmode=verify-full" -c "
SELECT pid, state, now() - query_start AS duration, left(query, 120) AS query
FROM pg_stat_activity
WHERE datname = 'realworld' AND state <> 'idle'
ORDER BY duration DESC
LIMIT 20;
"

# 6. Check for threads blocked waiting on HikariPool.getConnection()
kubectl -n <ns> exec <pod> -c backend -- jcmd 1 Thread.print \
  | grep -B2 -A8 'HikariPool.getConnection'
```

### Recovery Procedures
1. **Capture diagnostics first** (`scripts/collect-diagnostics.sh --pod <pod>`) so slow SQL and thread state are preserved.
2. **Terminate stuck PostgreSQL queries** (only after confirming the PID is a runaway read or idle-in-transaction blocker):
   ```sql
   SELECT pg_cancel_backend(<pid>);      -- graceful cancel
   -- If still stuck:
   SELECT pg_terminate_backend(<pid>);   -- force disconnect
   ```
3. **Rolling restart backend pods** if connections are leaked or stuck after a transient DB failover:
   ```bash
   kubectl -n <ns> rollout restart deployment/realworld-backend
   kubectl -n <ns> rollout status deployment/realworld-backend
   ```
4. **Follow-up tuning**: investigate the top statements from `Slow SQL statement` WARN logs and `mybatis_statement_seconds`. If pool size must be raised (`SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE`), ensure `maxReplicas * maximumPoolSize` stays below PostgreSQL `max_connections` with headroom for admin/migration sessions. Note that `mybatis.configuration.default-statement-timeout=3000` is in seconds (50 minutes), so rely on PostgreSQL `statement_timeout` or lower this value if runaway queries must be aborted quickly.

---

## Failure Mode 2: JVM Heap Issues / OOM

In production (`helm/realworld/values-prod.yaml`), the backend container memory limit is `2Gi` (`1Gi` in dev) with **no JVM memory flags** (`-Xmx` or `JAVA_TOOL_OPTIONS`) configured in `helm/realworld/templates/backend-deployment.yaml`. Java 17 defaults `MaxRAMPercentage` to ~25%, giving only ~512 MiB of heap inside a 2Gi container.

### Symptoms
Distinguish the two OOM modes before acting:
- **Java heap `OutOfMemoryError`**: `java.lang.OutOfMemoryError: Java heap space` or `GC overhead limit exceeded` appears in application logs. The JVM process may stay alive in a degraded GC loop (failing liveness probes after 60s) without a cgroup kill.
- **Container cgroup OOMKill (exit code 137)**: The pod restarts abruptly with **no** Java `OutOfMemoryError` stack trace. `kubectl describe pod` shows `Last State: Terminated`, `Reason: OOMKilled`, `Exit Code: 137`. This indicates total RSS (heap + metaspace + thread stacks + direct/native buffers) exceeded the `2Gi` cgroup limit.

### Diagnostic Commands

```bash
# 1. Check pod restart counts and OOMKilled / Exit Code 137 status
kubectl -n <ns> get pods -l app.kubernetes.io/component=backend
kubectl -n <ns> describe pod <pod> | grep -A10 'Last State:'

# 2. Check previous container logs for Java OutOfMemoryError
kubectl -n <ns> logs <pod> -c backend --previous \
  | grep -E 'OutOfMemoryError|GC overhead|Metaspace'

# 3. Inspect JVM heap usage, GC pause times, and Caffeine cache metrics (JWT required)
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/metrics/jvm.memory.used"
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/metrics/jvm.gc.pause"
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/metrics/cache.gets"

# Or via Prometheus endpoint
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/prometheus" \
  | grep -E '^(jvm_memory_(used|max)_bytes|jvm_gc_pause_seconds|cache_gets_total)'

# 4. Inspect effective JVM flags and live heap / top allocating classes inside the pod
kubectl -n <ns> exec <pod> -c backend -- jcmd 1 VM.flags
kubectl -n <ns> exec <pod> -c backend -- jcmd 1 GC.heap_info
kubectl -n <ns> exec <pod> -c backend -- jcmd 1 GC.class_histogram | head -n 40
```

### Recovery Procedures
1. **Immediate mitigation**: restart degraded pods if a replica is stuck in full-GC thrashing:
   ```bash
   kubectl -n <ns> delete pod <pod>
   ```
2. **Right-size JVM heap for the 2Gi container limit**: add `JAVA_TOOL_OPTIONS` to `helm/realworld/templates/backend-deployment.yaml` (and expose via `values.yaml`):
   ```yaml
   - name: JAVA_TOOL_OPTIONS
     value: "-XX:MaxRAMPercentage=75 -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp/heapdump.hprof"
   ```
   - `MaxRAMPercentage=75` raises heap from ~512 MiB to ~1.5 GiB inside a 2Gi container while leaving ~512 MiB for metaspace, code cache, thread stacks, and native memory.
   - If the container hits cgroup exit 137 (native/non-heap growth), lower `MaxRAMPercentage` (e.g. `65`) or raise `backend.resources.limits.memory` in `values-prod.yaml`.
3. **Check caches & payload sizes**: Caffeine caches `tags` and `articleCounts` are bounded at `maximumSize=1000,expireAfterWrite=60s`, so unbounded cache growth is unlikely unless new caches were added without bounds. Use `GC.class_histogram` or an offline heap dump analysis to pinpoint retained objects.

---

## Failure Mode 3: API Timeouts / Latency

Reference SLOs (`perf/README.md`): global p95 <= 2s, p99 <= 5s, success >= 99% (`GET /tags` p95 <= 500ms; `GET /articles/{slug}` p95 <= 1s; `GET /articles/feed` p95 <= 3s, p99 <= 8s).

### Symptoms
- Client 504 Gateway Timeout from `ingress-nginx` or latency breaching the 2s p95 / 5s p99 SLOs.
- Readiness/liveness probes timing out (`timeoutSeconds: 3`), causing pods to be removed from Service endpoints or restarted.
- HPA scaling toward `maxReplicas: 10` (`targetCPUUtilizationPercentage: 70`) without latency recovering.

### Diagnostic Commands

```bash
# 1. Check HTTP request percentiles (p50/p95/p99 configured in application.properties)
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/metrics/http.server.requests"
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/prometheus" \
  | grep -E '^http_server_requests_seconds\{.*quantile="0\.(95|99)"'

# 2. Check MyBatis statement latency percentiles (rule out DB vs app CPU)
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/prometheus" \
  | grep -E '^mybatis_statement_seconds\{.*quantile="0\.(95|99)"'

# 3. Check Tomcat / JVM thread saturation
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/metrics/jvm.threads.live"
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/prometheus" \
  | grep -E '^(tomcat_threads_(busy|current|config_max)_threads|jvm_threads_(live|blocked|states)_threads)'

# 4. Capture thread dump to diagnose deadlocks or blocked Tomcat worker threads
kubectl -n <ns> exec <pod> -c backend -- jcmd 1 Thread.print > thread-dump.txt
grep -E 'Found one Java-level deadlock|BLOCKED|WAITING' thread-dump.txt | head -n 40
# Fallback if jcmd is unavailable but jstack is present:
kubectl -n <ns> exec <pod> -c backend -- jstack -l 1 > thread-dump.txt

# 5. Check HPA status and pod CPU/memory utilization
kubectl -n <ns> get hpa realworld-backend
kubectl -n <ns> describe hpa realworld-backend
kubectl -n <ns> top pods -l app.kubernetes.io/component=backend

# 6. Check CPU CFS throttling (Prometheus / cAdvisor)
# PromQL:
#   rate(container_cpu_cfs_throttled_periods_total{container="backend"}[5m])
#     / rate(container_cpu_cfs_periods_total{container="backend"}[5m])
#   rate(container_cpu_cfs_throttled_seconds_total{container="backend"}[5m])

# 7. Trace a slow request across logs using X-Correlation-Id
kubectl -n <ns> logs -l app.kubernetes.io/component=backend -c backend --since=15m \
  | grep '<correlation-id>'
```

### Recovery Procedures
1. **Deadlock detected in `Thread.print`**: capture the full thread dump (`scripts/collect-diagnostics.sh --pod <pod>`), then recycle the affected pod (`kubectl -n <ns> delete pod <pod>`).
2. **CPU throttling (`container_cpu_cfs_throttled_*` elevated) with HPA at or near `maxReplicas: 10`**:
   - Temporarily raise HPA ceiling or replica count:
     ```bash
     kubectl -n <ns> patch hpa realworld-backend -p '{"spec":{"maxReplicas":15}}'
     ```
   - Review `backend.resources.limits.cpu` (`2000m` in prod) if single-pod bursts are throttled before HPA reacts.
3. **Tomcat thread saturation (`tomcat_threads_busy_threads` near 200)**: inspect `Thread.print` to see what worker threads are waiting on (typically HikariCP `getConnection` — see Failure Mode 1 — or slow downstream/DB queries).
4. **Excessive SQL debug logging under load**: `application.properties` sets `io.spring.infrastructure.mybatis.mapper=DEBUG` and `ArticleReadService=DEBUG`. Override to `INFO` in production (`LOGGING_LEVEL_IO_SPRING_INFRASTRUCTURE_MYBATIS_MAPPER=INFO`, `LOGGING_LEVEL_IO_SPRING_APPLICATION_READSERVICE_ARTICLEREADSERVICE=INFO`) if log I/O is saturating CPU.

---

## Failure Mode 4: Authentication Failures

JWT signing and verification are handled by `DefaultJwtService` (`jwt.secret=${JWT_SECRET}`, `jwt.sessionTime=86400` seconds = 24h) and `JwtTokenFilter` (`Authorization: Token <jwt>`). `WebSecurityConfig` returns `401 Unauthorized` on any protected endpoint (including `/actuator/metrics` and `/actuator/prometheus`) when the token is missing, malformed, expired, or signed with a different key.

### Symptoms
- **Startup crash-loop**: `JWT_SECRET` is unset (`Could not resolve placeholder 'JWT_SECRET'`) or shorter than the minimum HMAC key length (`io.jsonwebtoken.security.WeakKeyException` from `Keys.hmacShaKeyFor`; HS512 requires >= 64 bytes).
- **Widespread 401s on protected API and Actuator endpoints**: `/actuator/health/**` and `/actuator/info` still return `200`, while `/actuator/metrics`, `/actuator/prometheus`, `GET /articles/feed`, and write endpoints return `401`.
- **Single-user / triage 401s**: token expired after `86400` seconds (24h), user deleted from DB (`JwtTokenFilter` looks up the subject in `UserRepository`), or wrong header format (missing `Token ` prefix).

### Diagnostic Commands

```bash
# 1. Verify public vs authenticated Actuator behavior
curl -i "$BASE_URL/actuator/health"   # Expected: 200 {"status":"UP"}
curl -i "$BASE_URL/actuator/info"     # Expected: 200
curl -i "$BASE_URL/actuator/metrics"  # Expected: 401 without token

# 2. Check pod logs for JWT_SECRET startup failures
kubectl -n <ns> logs -l app.kubernetes.io/component=backend -c backend --previous \
  | grep -E 'JWT_SECRET|jwt\.secret|WeakKeyException|PlaceholderResolutionException'

# 3. Verify Secret exists and JWT_SECRET byte length is >= 64 (never print the secret itself)
kubectl -n <ns> get secret realworld-prod-secrets -o jsonpath='{.data.JWT_SECRET}' \
  | base64 -d | wc -c
```

### Minting a JWT Token for Actuator Access During Triage

`POST /users/login` is public (`WebSecurityConfig.java`). Because `spring.jackson.deserialization.UNWRAP_ROOT_VALUE=true`, wrap credentials in a `user` object:

```bash
# Login with an existing account (do not hardcode credentials in scripts or tickets)
JWT_TOKEN="$(curl -sf -X POST "$BASE_URL/users/login" \
  -H 'Content-Type: application/json' \
  -d "{\"user\":{\"email\":\"${TRIAGE_EMAIL}\",\"password\":\"${TRIAGE_PASSWORD}\"}}" \
  | jq -r '.user.token')"

# Verify token works against /actuator/metrics
curl -sf -H "Authorization: Token $JWT_TOKEN" "$BASE_URL/actuator/metrics" | jq '.names | length'
```

In non-production environments with seed data loaded, see `README.md` ("Sample Data & Login Credentials") for seeded accounts. In production (`values-prod.yaml` omits `db/seed/{vendor}`), use a dedicated operational/triage account or register one only if policy permits.

### Recovery Procedures
1. **Missing or short `JWT_SECRET`**: update the external Secret (`realworld-prod-secrets`) with a >= 64-byte key (`openssl rand -base64 64 | tr -d '\n'`), then roll the deployment:
   ```bash
   kubectl -n <ns> rollout restart deployment/realworld-backend
   ```
   **Note:** Rotating `JWT_SECRET` immediately invalidates all previously issued tokens; all users must log in again.
2. **Split-brain key across replicas**: if a rolling update or manual secret edit left old and new pods using different `JWT_SECRET` values, force a full rollout restart so every replica loads the same Secret.
3. **Expired triage token**: re-run the `POST /users/login` command above (tokens expire after `86400`s / 24h).

---

## Failure Mode 5: Startup Failures

Backend pods run an init container (`wait-for-postgres`) using `pg_isready`, then start Spring Boot which runs Flyway migrations before opening port `8080`.

### Symptoms
- Pod stuck in `Init:0/1` (`wait-for-postgres` cannot reach PostgreSQL).
- Pod in `CrashLoopBackOff` or `CreateContainerConfigError`.
- Readiness probe (`/actuator/health/readiness`) fails past `initialDelaySeconds: 20` + `12 * 5s` (80s total) or liveness kills the pod after `30s + 6 * 10s` (90s).

### Diagnostic Commands

```bash
# 1. Inspect pod status, init containers, and recent cluster events
kubectl -n <ns> get pods -l app.kubernetes.io/component=backend
kubectl -n <ns> describe pod <pod>
kubectl -n <ns> get events --sort-by=.lastTimestamp | tail -n 30

# 2. Check wait-for-postgres init container logs
kubectl -n <ns> logs <pod> -c wait-for-postgres

# 3. Check previous crashed backend container logs
kubectl -n <ns> logs <pod> -c backend --previous

# 4. Filter for common root causes (Flyway, missing env vars, DB TLS/auth)
kubectl -n <ns> logs <pod> -c backend --previous \
  | grep -E 'Flyway|flyway_schema_history|DB_PASSWORD|JWT_SECRET|PSQLException|SSLHandshakeException|PKIX'

# 5. Verify required ConfigMap and Secrets exist (keys only, not values)
kubectl -n <ns> get configmap realworld-config -o jsonpath='{.data}' && echo
kubectl -n <ns> get secret realworld-prod-secrets -o jsonpath='{.data}' | jq 'keys'
kubectl -n <ns> get secret realworld-db-ca -o jsonpath='{.data}' | jq 'keys'
```

### Common Root Causes & Recovery Procedures
1. **Missing `DB_PASSWORD` or `JWT_SECRET` (`CreateContainerConfigError` or `PlaceholderResolutionException`)**:
   - Confirm `secret.existingSecret` (`realworld-prod-secrets` in prod) exists in the namespace and contains both `DB_PASSWORD` and `JWT_SECRET`.
   - Reconcile External Secrets / Sealed Secrets, then verify new pods start cleanly.
2. **Missing DB CA Secret or TLS failure (`dbSslMode: verify-full`)**:
   - Prod mounts `realworld-db-ca` (`ca.crt`) at `/etc/realworld/db-ca/ca.crt`. If missing, the pod fails to mount the volume; if wrong CA, `PSQLException` / `PKIX path building failed` appears in logs.
   - Create or update the CA Secret from the managed Postgres provider's bundle and restart pods.
3. **Flyway migration failure (`FlywayValidateException` / `FlywaySqlException`)**:
   - Inspect `flyway_schema_history` in PostgreSQL:
     ```sql
     SELECT installed_rank, version, description, script, checksum, success, installed_on
     FROM flyway_schema_history
     ORDER BY installed_rank DESC
     LIMIT 10;
     ```
   - If a bad release was just deployed, roll back the Helm release first if the migration did not commit DDL:
     ```bash
     helm -n <ns> history realworld
     helm -n <ns> rollback realworld <previous-revision>
     ```
   - If a failed migration left a `success = false` row in `flyway_schema_history`, verify what DDL actually applied, manually clean up partial state if needed, and fix the migration before redeploying. Do **not** blindly delete rows or run `flyway repair` without confirming schema state.
4. **Stuck in `Init:0/1` (`wait-for-postgres`)**:
   - Verify `config.dbHost` / `config.dbPort` in `realworld-config`, check PostgreSQL health, and verify Kubernetes NetworkPolicies / cloud security groups allow TCP 5432 from the backend pods.

---

## Known Observability & Operational Gaps

Track and prioritize these gaps when hardening the production deployment:

1. **Restricted Actuator endpoints**: `management.endpoints.web.exposure.include=health,info,metrics,prometheus` omits `threaddump`, `heapdump`, `env`, and `loggers`. Thread dumps require `kubectl exec` + `jcmd` (or on JRE-only images such as `eclipse-temurin:17-jre` that lack `jcmd`, an ephemeral JDK container via `kubectl -n <ns> debug -i --target=backend --image=eclipse-temurin:17-jdk <pod> -- jcmd 1 Thread.print`), and log levels cannot be changed dynamically at runtime without a redeploy.
2. **Hidden health component breakdown**: `management.endpoint.health.show-details=never` causes `/actuator/health` to return only `{"status":"UP"}` (or `DOWN`) without showing whether PostgreSQL, disk space, or another indicator failed.
3. **No automatic heap dump capture**: `helm/realworld/templates/backend-deployment.yaml` does not set `-XX:+HeapDumpOnOutOfMemoryError` or `-XX:HeapDumpPath`, and no dedicated volume is mounted for heap dumps — post-mortem heap analysis after an OOM is not possible without manual capture beforehand.
4. **No explicit JVM memory sizing**: no `JAVA_TOOL_OPTIONS` / `-XX:MaxRAMPercentage` is set, leaving the JVM heap at ~25% (~512 MiB) of the `2Gi` production container limit.
5. **High MyBatis statement timeout**: `mybatis.configuration.default-statement-timeout=3000` is interpreted in seconds (50 minutes), which does not protect against stuck queries.
6. **Verbose SQL logging defaults**: `application.properties` enables `DEBUG` logging for `io.spring.infrastructure.mybatis.mapper` and `ArticleReadService`, which increases CPU/log overhead unless overridden in production.
