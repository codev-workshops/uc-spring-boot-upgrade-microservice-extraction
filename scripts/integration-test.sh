#!/usr/bin/env bash
# Starts monolith + comments-service with docker compose, runs the end-to-end
# communication tests against them, and tears the stack down again.
set -euo pipefail
cd "$(dirname "$0")/.."

PROJECT=realworld-it
cleanup() { docker compose -p "$PROJECT" down -v; }
trap cleanup EXIT

docker compose -p "$PROJECT" up -d --build --wait
MONOLITH_URL=http://localhost:8080 COMMENTS_SERVICE_URL=http://localhost:8081 \
  ./gradlew integrationTest "$@"
