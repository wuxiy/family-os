#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"
# API 不发布宿主端口，健康状态以容器 healthcheck 为准；Web 仍通过宿主端口探测。
WEB_URL="${WEB_URL:-http://localhost:${WEB_PORT:-3000}}"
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
: "${DATABASE_URL:?DATABASE_URL must be set in $ENV_FILE}"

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

wait_container_healthy() {
  local service="$1"
  local container_id
  container_id="$("${COMPOSE[@]}" ps -q "$service")"
  for attempt in $(seq 1 60); do
    local status
    status="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$container_id")"
    if [[ "$status" == "healthy" ]]; then
      echo "$service: healthy"
      return 0
    fi
    if [[ "$status" == "unhealthy" || "$status" == "none" || "$attempt" == 60 ]]; then
      echo "$service health status is $status (waited 120 seconds)." >&2
      return 1
    fi
    sleep 2
  done
}

echo "==> Build and start api + web (PostgreSQL runs on Aliyun via DATABASE_URL)"
"${COMPOSE[@]}" up -d --build --remove-orphans

echo "==> Wait for API container health (no host port published)"
wait_container_healthy api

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
for service in api web; do
  wait_container_healthy "$service"
done

echo "Docker API/Web health gate passed. Set KEEP_STACK=false to stop the stack after the gate."
