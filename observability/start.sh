#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
COMPOSE_FILE="$SCRIPT_DIR/docker-compose.yml"
SECRETS_DIR="$SCRIPT_DIR/prometheus/.secrets"
TOKEN_FILE="$SECRETS_DIR/scrape_token"
PASS_FILE="$SECRETS_DIR/scrape_password"
PID_FILE="$SCRIPT_DIR/.backend.pid"
LOG_FILE="$SCRIPT_DIR/.backend.log"

if [[ -f "$SCRIPT_DIR/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$SCRIPT_DIR/.env"
  set +a
fi

export DB_HOST="${DB_HOST:-127.0.0.1}"
export DB_PORT="${DB_PORT:-5432}"
export DB_NAME="${DB_NAME:-realworld}"
export DB_USER="${DB_USER:-realworld}"
export DB_PASSWORD="${DB_PASSWORD:-realworld_local_dev}"
if [[ -z "${JWT_SECRET:-}" ]]; then
  JWT_SECRET="$(python3 -c 'import secrets; print(secrets.token_hex(48))')"
fi
export JWT_SECRET

echo "[1/5] Starting PostgreSQL..."
docker compose -f "$COMPOSE_FILE" up -d postgres
for _ in $(seq 1 30); do
  if docker exec realworld-postgres pg_isready -U "$DB_USER" -d "$DB_NAME" >/dev/null 2>&1; then
    break
  fi
  sleep 1
done

echo "[2/5] Building Spring Boot jar (if needed)..."
JAR_PATH="$(ls -t "$REPO_ROOT"/build/libs/*.jar 2>/dev/null | grep -v -- '-plain\.jar$' | head -n1 || true)"
if [[ -z "$JAR_PATH" || "${REBUILD:-0}" == "1" ]]; then
  (cd "$REPO_ROOT" && ./gradlew bootJar -x test)
  JAR_PATH="$(ls -t "$REPO_ROOT"/build/libs/*.jar | grep -v -- '-plain\.jar$' | head -n1)"
fi

echo "[3/5] Starting RealWorld backend on :8080..."
if [[ -f "$PID_FILE" ]] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
  echo "  Backend already running (PID $(cat "$PID_FILE"))."
else
  nohup java -Xms256m -Xmx512m -jar "$JAR_PATH" >"$LOG_FILE" 2>&1 &
  echo $! >"$PID_FILE"
fi

for i in $(seq 1 45); do
  if curl -sf http://127.0.0.1:8080/actuator/health >/dev/null 2>&1; then
    echo "  Backend healthy."
    break
  fi
  if [[ "$i" -eq 45 ]]; then
    echo "ERROR: Backend failed to become healthy. Tail of $LOG_FILE:" >&2
    tail -n 40 "$LOG_FILE" >&2
    exit 1
  fi
  sleep 1
done

echo "[4/5] Minting JWT for Prometheus /actuator/prometheus scrape..."
mkdir -p "$SECRETS_DIR"
chmod 700 "$SECRETS_DIR"
SCRAPE_EMAIL="prometheus-scraper@local.test"
if [[ -n "${SCRAPE_PASSWORD:-}" ]]; then
  SCRAPE_PASS="$SCRAPE_PASSWORD"
  umask 077
  printf '%s' "$SCRAPE_PASS" >"$PASS_FILE"
elif [[ -f "$PASS_FILE" ]]; then
  SCRAPE_PASS="$(cat "$PASS_FILE")"
else
  SCRAPE_PASS="$(python3 -c 'import secrets; print(secrets.token_urlsafe(24))')"
  umask 077
  printf '%s' "$SCRAPE_PASS" >"$PASS_FILE"
fi
SCRAPE_EMAIL="$SCRAPE_EMAIL" SCRAPE_PASS="$SCRAPE_PASS" \
  python3 -c 'import json,os; print(json.dumps({"user":{"username":"prometheus_scraper","email":os.environ["SCRAPE_EMAIL"],"password":os.environ["SCRAPE_PASS"]}}))' \
  | curl -sf -X POST http://127.0.0.1:8080/users \
      -H "Content-Type: application/json" \
      --data-binary @- >/dev/null 2>&1 || true

SCRAPE_TOKEN="$(
  SCRAPE_EMAIL="$SCRAPE_EMAIL" SCRAPE_PASS="$SCRAPE_PASS" \
    python3 -c 'import json,os; print(json.dumps({"user":{"email":os.environ["SCRAPE_EMAIL"],"password":os.environ["SCRAPE_PASS"]}}))' \
  | curl -sf -X POST http://127.0.0.1:8080/users/login \
      -H "Content-Type: application/json" \
      --data-binary @- \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["user"]["token"])'
)"

umask 077
printf '%s' "$SCRAPE_TOKEN" >"$TOKEN_FILE"
chmod 644 "$TOKEN_FILE"

echo "[5/5] Starting Prometheus (:9090), Alertmanager (:9093), Webhook Relay (:8088), Grafana (:3000)..."
docker compose -f "$COMPOSE_FILE" up -d prometheus alertmanager webhook-relay grafana

echo ""
echo "Stack is up:"
echo "  RealWorld API : http://127.0.0.1:8080"
echo "  Prometheus    : http://127.0.0.1:9090/alerts"
echo "  Alertmanager  : http://127.0.0.1:9093"
echo "  Grafana       : http://127.0.0.1:3000/d/realworld-sre"
echo "  Webhook Relay : http://127.0.0.1:8088/events"
