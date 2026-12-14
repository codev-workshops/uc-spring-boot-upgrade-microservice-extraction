#!/usr/bin/env bash
set -euo pipefail

SCENARIO="${1:-auth-spike}"
BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"

case "$SCENARIO" in
  auth-spike)
    echo "Injecting login failure spike (20 invalid login attempts across 2 scrapes) -> triggers RealWorldLoginFailureSpike..."
    for i in $(seq 1 20); do
      curl -s -o /dev/null -X POST "$BASE_URL/users/login" \
        -H "Content-Type: application/json" \
        -d "{\"user\":{\"email\":\"nonexistent-$i@example.com\",\"password\":\"wrong-password\"}}"
      if [[ "$i" -eq 1 ]]; then
        sleep 6
      fi
    done
    echo "Done. Watch http://127.0.0.1:9090/alerts (fires in ~15s) and http://127.0.0.1:8088/events."
    ;;

  db-outage)
    DURATION="${2:-35}"
    echo "Pausing PostgreSQL for ${DURATION}s and sending traffic -> triggers HikariCP exhaustion / 5xx..."
    docker pause realworld-postgres
    trap 'docker unpause realworld-postgres >/dev/null 2>&1 || true' EXIT
    for _ in $(seq 1 12); do
      curl -s -o /dev/null --max-time 4 "$BASE_URL/articles" &
    done
    sleep "$DURATION"
    docker unpause realworld-postgres
    trap - EXIT
    echo "PostgreSQL unpaused. Watch http://127.0.0.1:9090/alerts and http://127.0.0.1:8088/events."
    ;;

  *)
    echo "Usage: $0 [auth-spike|db-outage [seconds]]" >&2
    exit 1
    ;;
esac
