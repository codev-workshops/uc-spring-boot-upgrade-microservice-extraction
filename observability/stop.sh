#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PID_FILE="$SCRIPT_DIR/.backend.pid"

if [[ -f "$PID_FILE" ]]; then
  PID="$(cat "$PID_FILE")"
  if kill -0 "$PID" 2>/dev/null; then
    echo "Stopping RealWorld backend (PID $PID)..."
    kill "$PID"
  fi
  rm -f "$PID_FILE"
fi

docker compose -f "$SCRIPT_DIR/docker-compose.yml" down
