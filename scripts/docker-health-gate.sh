#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"
API_URL="${API_URL:-http://localhost:8080}"
WEB_URL="${WEB_URL:-http://localhost:3000}"
KEEP_STACK="${KEEP_STACK:-true}"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "Missing $ENV_FILE. Copy .env.example to .env first." >&2
  exit 2
fi

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

: "${FAMILYOS_OWNER_PASSWORD:?FAMILYOS_OWNER_PASSWORD must be set in $ENV_FILE}"

COMPOSE=(docker compose --env-file "$ENV_FILE" -f infra/docker-compose.yml)

on_error() {
  echo "Docker health gate failed; current stack state:" >&2
  "${COMPOSE[@]}" ps >&2 || true
  "${COMPOSE[@]}" logs --tail=120 api web >&2 || true
}

cleanup() {
  if [[ "$KEEP_STACK" != "true" ]]; then
    "${COMPOSE[@]}" down --remove-orphans >/dev/null 2>&1 || true
  fi
}

trap on_error ERR
trap cleanup EXIT

echo "==> Build and start postgres + api + web"
"${COMPOSE[@]}" up -d --build --remove-orphans

echo "==> Wait for API health"
for attempt in $(seq 1 60); do
  if health="$(curl -fsS "$API_URL/actuator/health" 2>/dev/null)" \
      && node -e 'const value=JSON.parse(process.argv[1]); if (value.status !== "UP") process.exit(1)' "$health"; then
    echo "API health: UP"
    break
  fi
  if [[ "$attempt" == 60 ]]; then
    echo "API did not become healthy within 120 seconds." >&2
    exit 1
  fi
  sleep 2
done

echo "==> Wait for Web health"
for attempt in $(seq 1 60); do
  if curl -fsS -o /dev/null "$WEB_URL/"; then
    echo "Web health: HTTP 200"
    break
  fi
  if [[ "$attempt" == 60 ]]; then
    echo "Web did not become healthy within 120 seconds." >&2
    exit 1
  fi
  sleep 2
done

echo "==> Verify container health statuses"
for service in postgres api web; do
  container_id="$("${COMPOSE[@]}" ps -q "$service")"
  for attempt in $(seq 1 30); do
    status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$container_id")"
    if [[ "$status" == "healthy" ]]; then
      echo "$service: healthy"
      break
    fi
    if [[ "$status" == "unhealthy" || "$status" == "none" || "$attempt" == 30 ]]; then
      echo "$service health status is $status" >&2
      exit 1
    fi
    sleep 2
  done
done

echo "Docker API/Web health gate passed. Set KEEP_STACK=false to stop the stack after the gate."
