#!/usr/bin/env bash
# 本地非 Docker 一键启动：API (Spring Boot) + Web (Next.js dev)。
# 读取根目录 .env；日志写入 logs/api.log 与 logs/web.log；Ctrl-C 停止全部。
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [[ ! -f .env ]]; then
  echo "Missing $ROOT_DIR/.env. Copy .env.example to .env and fill it in first." >&2
  exit 2
fi

set -a
# shellcheck disable=SC1091
source .env
set +a

API_PORT="${SERVER_PORT:-8080}"
WEB_PORT="${PORT:-3000}"

mkdir -p logs
: > logs/api.log
: > logs/web.log

API_PID=""
WEB_PID=""
TAIL_PID=""

# set -m：让每个后台任务独占进程组，kill 整组可以连带 mvn fork 出的 java 子进程。
set -m

cleanup() {
  [[ -n "$TAIL_PID" ]] && kill -- "-$TAIL_PID" 2>/dev/null || true
  [[ -n "$WEB_PID" ]] && kill -- "-$WEB_PID" 2>/dev/null || true
  [[ -n "$API_PID" ]] && kill -- "-$API_PID" 2>/dev/null || true
  [[ -n "$WEB_PID" ]] && wait "$WEB_PID" 2>/dev/null || true
  [[ -n "$API_PID" ]] && wait "$API_PID" 2>/dev/null || true
  TAIL_PID=""; WEB_PID=""; API_PID=""
  echo ""
  echo "==> Dev stack stopped. Logs kept in logs/api.log and logs/web.log."
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

echo "==> Starting API on http://localhost:$API_PORT (logs/api.log)"
(cd services/api && mvn spring-boot:run) > logs/api.log 2>&1 &
API_PID=$!

echo "==> Starting Web on http://localhost:$WEB_PORT (logs/web.log)"
(pnpm --filter @family-os/web dev) > logs/web.log 2>&1 &
WEB_PID=$!

echo "==> Streaming logs; press Ctrl-C to stop both."
tail -n +1 -f logs/api.log logs/web.log &
TAIL_PID=$!

# 任一进程退出即整体停止（wait -n 对 Ctrl-C 中断也成立，走 trap 清理）。
set +e
wait -n
STATUS=$?
set -e

echo "==> A dev process exited unexpectedly (status $STATUS); shutting down." >&2
exit 1
