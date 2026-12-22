#!/usr/bin/env bash
# Profiles the article listing and feed endpoints against a running app (default http://localhost:8080).
# Prints per-endpoint latency from Actuator's http.server.requests timer and the top SQL statements
# from pg_stat_statements (needs the extension enabled; set PG_CONTAINER to the Postgres container name).
set -euo pipefail
BASE=${BASE:-http://localhost:8080}
N=${N:-30}
PG_CONTAINER=${PG_CONTAINER:-rw-pg}

TOKEN=$(curl -s -X POST "$BASE/users/login" -H 'Content-Type: application/json' \
  -d '{"user":{"email":"john@example.com","password":"password123"}}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

docker exec "$PG_CONTAINER" psql -q -U realworld -d realworld -c "select pg_stat_statements_reset()" >/dev/null

declare -A ENDPOINTS=(
  [list]="/articles?limit=20"
  [list_offset]="/articles?limit=20&offset=10000"
  [list_tag]="/articles?tag=perftag7&limit=20"
  [list_author]="/articles?author=perfuser42&limit=20"
  [list_favorited]="/articles?favorited=perfuser42&limit=20"
  [feed]="/articles/feed?limit=20"
  [feed_offset]="/articles/feed?limit=20&offset=1000"
  [tags]="/tags"
)
for name in "${!ENDPOINTS[@]}"; do
  url="$BASE${ENDPOINTS[$name]}"
  curl -s -o /dev/null -H "Authorization: Token $TOKEN" "$url"  # warm-up
  total=0
  for _ in $(seq 1 "$N"); do
    t=$(curl -s -o /dev/null -w '%{time_total}' -H "Authorization: Token $TOKEN" "$url")
    total=$(echo "$total + $t" | bc -l)
  done
  printf '%-16s avg %7.1f ms  %s\n' "$name" "$(echo "$total * 1000 / $N" | bc -l)" "${ENDPOINTS[$name]}"
done | sort

echo
echo "Actuator http.server.requests since app start:"
for uri in /articles /articles/feed /tags; do
  curl -s -H "Authorization: Token $TOKEN" "$BASE/actuator/metrics/http.server.requests?tag=uri:$uri" \
    | python3 -c "import json,sys; m={x['statistic']:x['value'] for x in json.load(sys.stdin)['measurements']}; \
print(f'  $uri: count {m[\"COUNT\"]:.0f}  mean {m[\"TOTAL_TIME\"]/m[\"COUNT\"]*1000:.1f} ms  max {m[\"MAX\"]*1000:.1f} ms')"
done

echo
echo "Top SQL by total time:"
docker exec "$PG_CONTAINER" psql -U realworld -d realworld -c \
  "select calls, round(total_exec_time::numeric,1) total_ms, round(mean_exec_time::numeric,2) mean_ms,
          left(regexp_replace(query, '\s+', ' ', 'g'), 110) query
   from pg_stat_statements where query not ilike '%pg_stat_statements%'
   order by total_exec_time desc limit 10"
