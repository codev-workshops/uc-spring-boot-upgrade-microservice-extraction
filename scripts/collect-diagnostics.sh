#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOF'
Usage:
  collect-diagnostics.sh [BASE_URL] [JWT_TOKEN] [OPTIONS]

Collects Spring Boot Actuator health, info, and metrics snapshots, plus optional
JVM thread dump and VM flags from a Kubernetes backend pod via kubectl exec.

Arguments:
  BASE_URL                  Base URL of the backend (e.g. http://localhost:8080 or https://realworld.example.com/api)
  JWT_TOKEN                 Optional JWT token for authenticated /actuator/metrics and /actuator/prometheus endpoints
                            (can also be supplied via --token or REALWORLD_JWT_TOKEN env var)

Options:
  -u, --url URL             Base URL of the backend
  -t, --token TOKEN         JWT token (sent as "Authorization: Token <jwt>")
  -o, --out-dir DIR         Output directory (default: ./diagnostics-<UTC-timestamp>)
  -p, --pod POD             Kubernetes pod name to run jcmd diagnostics against via kubectl exec
  -n, --namespace NS        Kubernetes namespace for --pod (optional; uses current kubectl context if omitted)
  -c, --container NAME      Container name for --pod (default: backend)
  -h, --help                Show this help message

Examples:
  ./scripts/collect-diagnostics.sh http://localhost:8080
  ./scripts/collect-diagnostics.sh http://localhost:8080 "$JWT_TOKEN"
  ./scripts/collect-diagnostics.sh --url http://127.0.0.1:8080 --token "$JWT_TOKEN" \
    --pod realworld-backend-xxxx --namespace prod
EOF
}

BASE_URL=""
JWT_TOKEN=""
OUT_DIR=""
POD=""
NAMESPACE=""
CONTAINER="backend"

POSITIONAL=()
while [[ $# -gt 0 ]]; do
  case "$1" in
    -u|--url)
      [[ $# -ge 2 ]] || { echo "Error: $1 requires a value" >&2; exit 2; }
      BASE_URL="$2"
      shift 2
      ;;
    -t|--token)
      [[ $# -ge 2 ]] || { echo "Error: $1 requires a value" >&2; exit 2; }
      JWT_TOKEN="$2"
      shift 2
      ;;
    -o|--out-dir)
      [[ $# -ge 2 ]] || { echo "Error: $1 requires a value" >&2; exit 2; }
      OUT_DIR="$2"
      shift 2
      ;;
    -p|--pod)
      [[ $# -ge 2 ]] || { echo "Error: $1 requires a value" >&2; exit 2; }
      POD="$2"
      shift 2
      ;;
    -n|--namespace)
      [[ $# -ge 2 ]] || { echo "Error: $1 requires a value" >&2; exit 2; }
      NAMESPACE="$2"
      shift 2
      ;;
    -c|--container)
      [[ $# -ge 2 ]] || { echo "Error: $1 requires a value" >&2; exit 2; }
      CONTAINER="$2"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    -*)
      echo "Error: Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
    *)
      POSITIONAL+=("$1")
      shift
      ;;
  esac
done

if [[ -z "$BASE_URL" && ${#POSITIONAL[@]} -ge 1 ]]; then
  BASE_URL="${POSITIONAL[0]}"
fi
if [[ -z "$JWT_TOKEN" && ${#POSITIONAL[@]} -ge 2 ]]; then
  JWT_TOKEN="${POSITIONAL[1]}"
fi
if [[ -z "$JWT_TOKEN" && -n "${REALWORLD_JWT_TOKEN:-}" ]]; then
  JWT_TOKEN="${REALWORLD_JWT_TOKEN}"
fi
if [[ ${#POSITIONAL[@]} -gt 2 ]]; then
  echo "Error: Too many positional arguments." >&2
  usage >&2
  exit 2
fi

if [[ -z "$BASE_URL" && -z "$POD" ]]; then
  echo "Error: Provide BASE_URL (or --url) and/or --pod." >&2
  usage >&2
  exit 2
fi

BASE_URL="${BASE_URL%/}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_DIR="${OUT_DIR:-./diagnostics-${TIMESTAMP}}"
mkdir -p "$OUT_DIR"

SUMMARY_FILE="${OUT_DIR}/${TIMESTAMP}-summary.txt"
{
  echo "Collected at (UTC): ${TIMESTAMP}"
  echo "Base URL: ${BASE_URL:-<none>}"
  echo "JWT token provided: $( [[ -n "$JWT_TOKEN" ]] && echo "yes" || echo "no" )"
  echo "Pod mode: ${POD:-<none>} (namespace: ${NAMESPACE:-<default>}, container: ${CONTAINER})"
  echo "---"
} > "$SUMMARY_FILE"

AUTH_CONFIG=""
cleanup() {
  if [[ -n "$AUTH_CONFIG" && -f "$AUTH_CONFIG" ]]; then
    rm -f "$AUTH_CONFIG"
  fi
}
trap cleanup EXIT

if [[ -n "$JWT_TOKEN" ]]; then
  AUTH_CONFIG="$(umask 077 && mktemp)"
  escaped_token="${JWT_TOKEN//\\/\\\\}"
  escaped_token="${escaped_token//\"/\\\"}"
  printf 'header = "Authorization: Token %s"\n' "$escaped_token" > "$AUTH_CONFIG"
fi

SUCCESS_COUNT=0
FAILURE_COUNT=0

fetch_endpoint() {
  local path="$1"
  local filename="$2"
  local use_auth="$3"
  local outfile="${OUT_DIR}/${TIMESTAMP}-${filename}"
  local errfile="${outfile}.err"
  local url="${BASE_URL}${path}"
  local http_code="000"

  local curl_args=(
    --silent
    --show-error
    --connect-timeout 5
    --max-time 15
    --output "$outfile"
    --write-out '%{http_code}'
  )

  if [[ "$use_auth" == "true" ]]; then
    curl_args+=(--config "$AUTH_CONFIG")
  fi

  if http_code="$(curl "${curl_args[@]}" "$url" 2>"$errfile")"; then
    rm -f "$errfile"
    if [[ "$http_code" =~ ^2[0-9][0-9]$ ]] || { [[ "$path" == /actuator/health* && "$http_code" == "503" ]] && grep -q '"status"' "$outfile"; }; then
      SUCCESS_COUNT=$((SUCCESS_COUNT + 1))
      printf '[HTTP %s] %s -> %s\n' "${http_code:-000}" "$path" "$(basename "$outfile")" | tee -a "$SUMMARY_FILE"
    else
      FAILURE_COUNT=$((FAILURE_COUNT + 1))
      printf '[WARN HTTP %s] %s -> %s\n' "${http_code:-000}" "$path" "$(basename "$outfile")" | tee -a "$SUMMARY_FILE" >&2
    fi
  else
    local curl_rc=$?
    FAILURE_COUNT=$((FAILURE_COUNT + 1))
    printf '[ERROR curl=%s HTTP=%s] %s -> %s (see %s)\n' "$curl_rc" "${http_code:-000}" "$path" "$(basename "$outfile")" "$(basename "$errfile")" | tee -a "$SUMMARY_FILE" >&2
  fi
}

if [[ -n "$BASE_URL" ]]; then
  if ! command -v curl >/dev/null 2>&1; then
    echo "Error: curl is required for HTTP diagnostics." >&2
    exit 1
  fi

  # Public Actuator endpoints (WebSecurityConfig permits /actuator/health/** and /actuator/info)
  fetch_endpoint "/actuator/health"           "actuator-health.json"           "false"
  fetch_endpoint "/actuator/health/liveness"  "actuator-health-liveness.json"  "false"
  fetch_endpoint "/actuator/health/readiness" "actuator-health-readiness.json" "false"
  fetch_endpoint "/actuator/info"             "actuator-info.json"             "false"

  # Authenticated Actuator endpoints (/actuator/metrics and /actuator/prometheus require JWT)
  if [[ -n "$JWT_TOKEN" ]]; then
    fetch_endpoint "/actuator/metrics" "actuator-metrics-index.json" "true"

    METRICS=(
      "jvm.memory.used"
      "jvm.gc.pause"
      "jvm.threads.live"
      "hikaricp.connections.active"
      "hikaricp.connections.pending"
      "http.server.requests"
      "mybatis.statement"
      "cache.gets"
    )
    for metric in "${METRICS[@]}"; do
      safe_name="${metric//./-}"
      fetch_endpoint "/actuator/metrics/${metric}" "metric-${safe_name}.json" "true"
    done

    fetch_endpoint "/actuator/prometheus" "actuator-prometheus.txt" "true"
  else
    echo "[SKIP] No JWT token provided; skipping /actuator/metrics/* and /actuator/prometheus (pass --token or set REALWORLD_JWT_TOKEN)." | tee -a "$SUMMARY_FILE"
  fi
fi

if [[ -n "$POD" ]]; then
  if ! command -v kubectl >/dev/null 2>&1; then
    echo "Error: kubectl is required for --pod mode." >&2
    exit 1
  fi

  KUBECTL_ARGS=()
  if [[ -n "$NAMESPACE" ]]; then
    KUBECTL_ARGS+=(--namespace "$NAMESPACE")
  fi

  run_jcmd() {
    local subcmd="$1"
    local filename="$2"
    local outfile="${OUT_DIR}/${TIMESTAMP}-${filename}"
    local errfile="${outfile}.err"

    if kubectl "${KUBECTL_ARGS[@]}" exec "$POD" -c "$CONTAINER" -- jcmd 1 "$subcmd" >"$outfile" 2>"$errfile"; then
      rm -f "$errfile"
      SUCCESS_COUNT=$((SUCCESS_COUNT + 1))
      printf '[OK] kubectl exec %s (-c %s) jcmd 1 %s -> %s\n' "$POD" "$CONTAINER" "$subcmd" "$(basename "$outfile")" | tee -a "$SUMMARY_FILE"
    else
      FAILURE_COUNT=$((FAILURE_COUNT + 1))
      printf '[ERROR] kubectl exec %s (-c %s) jcmd 1 %s failed (see %s)\n' "$POD" "$CONTAINER" "$subcmd" "$(basename "$errfile")" | tee -a "$SUMMARY_FILE" >&2
    fi
  }

  if kubectl "${KUBECTL_ARGS[@]}" exec "$POD" -c "$CONTAINER" -- sh -c 'command -v jcmd >/dev/null 2>&1' 2>/dev/null; then
    run_jcmd "Thread.print" "jcmd-thread-print.txt"
    run_jcmd "VM.flags"     "jcmd-vm-flags.txt"
  else
    ns_flag=""
    if [[ -n "$NAMESPACE" ]]; then
      ns_flag=" -n ${NAMESPACE}"
    fi
    printf '[WARN] jcmd not found in %s (-c %s) (expected on JRE-only images such as eclipse-temurin:17-jre); falling back to /proc/1/cmdline. For thread dumps use: kubectl%s debug -i --target=%s --image=eclipse-temurin:17-jdk %s -- jcmd 1 Thread.print\n' \
      "$POD" "$CONTAINER" "$ns_flag" "$CONTAINER" "$POD" | tee -a "$SUMMARY_FILE" >&2
    cmdline_file="${OUT_DIR}/${TIMESTAMP}-proc-1-cmdline.txt"
    cmdline_err="${cmdline_file}.err"
    if kubectl "${KUBECTL_ARGS[@]}" exec "$POD" -c "$CONTAINER" -- sh -c "tr '\\0' ' ' < /proc/1/cmdline; echo" >"$cmdline_file" 2>"$cmdline_err"; then
      rm -f "$cmdline_err"
      SUCCESS_COUNT=$((SUCCESS_COUNT + 1))
      printf '[OK] kubectl exec %s (-c %s) /proc/1/cmdline -> %s\n' "$POD" "$CONTAINER" "$(basename "$cmdline_file")" | tee -a "$SUMMARY_FILE"
    else
      FAILURE_COUNT=$((FAILURE_COUNT + 1))
      printf '[ERROR] kubectl exec %s (-c %s) /proc/1/cmdline failed (see %s)\n' "$POD" "$CONTAINER" "$(basename "$cmdline_err")" | tee -a "$SUMMARY_FILE" >&2
    fi
  fi
fi

if [[ "$SUCCESS_COUNT" -eq 0 ]]; then
  echo "Error: All diagnostic collection commands failed (${FAILURE_COUNT} failures). See ${OUT_DIR}." | tee -a "$SUMMARY_FILE" >&2
  exit 1
fi

echo "Diagnostics saved to: ${OUT_DIR} (${SUCCESS_COUNT} succeeded, ${FAILURE_COUNT} failed)"
