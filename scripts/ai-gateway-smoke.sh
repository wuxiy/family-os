#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

OWNER_PASSWORD_FROM_ENV="${FAMILYOS_OWNER_PASSWORD-}"
HAS_OWNER_PASSWORD_FROM_ENV="${FAMILYOS_OWNER_PASSWORD+x}"
if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi
if [[ "$HAS_OWNER_PASSWORD_FROM_ENV" == "x" ]]; then
  export FAMILYOS_OWNER_PASSWORD="$OWNER_PASSWORD_FROM_ENV"
fi

: "${FAMILYOS_OWNER_PASSWORD:?FAMILYOS_OWNER_PASSWORD must be set in .env or the environment}"

API_BASE="${API_BASE:-http://localhost:8080/api/v1}"
DATE="${DATE:-$(node -e 'const d=new Date(); d.setUTCDate(d.getUTCDate()-29); process.stdout.write(d.toISOString().slice(0,10))')}"
COOKIE_JAR="$(mktemp)"
WORK_DIR="$(mktemp -d)"
JOURNAL_ID=""

cleanup() {
  if [[ -n "$JOURNAL_ID" ]]; then
    curl -sS -b "$COOKIE_JAR" -X DELETE "$API_BASE/summaries?date=$DATE" >/dev/null 2>&1 || true
    curl -sS -b "$COOKIE_JAR" -X DELETE "$API_BASE/journals/$JOURNAL_ID" >/dev/null 2>&1 || true
  fi
  rm -f "$COOKIE_JAR"
  rm -rf "$WORK_DIR"
}
trap cleanup EXIT

echo "==> Login"
login_body="$(node -e 'process.stdout.write(JSON.stringify({password:process.env.FAMILYOS_OWNER_PASSWORD}))')"
curl -sS --fail-with-body -c "$COOKIE_JAR" -H "Content-Type: application/json" \
  -d "$login_body" "$API_BASE/auth/login" >/dev/null

echo "==> Verify Fake AI runtime"
curl -sS --fail-with-body -b "$COOKIE_JAR" "$API_BASE/ai/settings" >"$WORK_DIR/settings.json"
node -e '
  const settings=require(process.argv[1]);
  if (!settings.fakeResponseEnabled || !settings.cloudAllowed || !settings.gatewayProtected || settings.gatewayMaxRequestsPerMinute !== 1) {
    console.error("API must run with Fake AI, cloud permission, and a one-request Gateway limit", settings);
    process.exit(1);
  }
' "$WORK_DIR/settings.json"

echo "==> Create isolated journal"
journal_body="$(SMOKE_DATE="$DATE" node -e 'process.stdout.write(JSON.stringify({journal_date:process.env.SMOKE_DATE,content:"AI Gateway 运行时限流冒烟记录。",involved_member_ids:[],tags:["其他"],mood:"happy",has_conflict:false,memorable_moment:null,tomorrow_attention:null,sensitivity_level:"normal",ai_allowed:true,memory_candidate_allowed:false}))')"
curl -sS --fail-with-body -b "$COOKIE_JAR" -H "Content-Type: application/json" \
  -d "$journal_body" "$API_BASE/journals" >"$WORK_DIR/journal.json"
JOURNAL_ID="$(node -e 'process.stdout.write(String(require(process.argv[1]).id))' "$WORK_DIR/journal.json")"

summary_body="$(SMOKE_DATE="$DATE" node -e 'process.stdout.write(JSON.stringify({journal_date:process.env.SMOKE_DATE}))')"
echo "==> First call must pass"
curl -sS --fail-with-body -b "$COOKIE_JAR" -H "Content-Type: application/json" \
  -d "$summary_body" "$API_BASE/summaries" >"$WORK_DIR/first.json"

echo "==> Second call must be rate limited"
status="$(curl -sS -o "$WORK_DIR/second.json" -w '%{http_code}' -b "$COOKIE_JAR" \
  -H "Content-Type: application/json" -d "$summary_body" "$API_BASE/summaries")"
node -e '
  const fs=require("fs");
  const status=Number(process.argv[1]);
  const error=JSON.parse(fs.readFileSync(process.argv[2],"utf8"));
  if (status !== 502 || error.code !== "AI_CALL_FAILED" || !error.message?.includes("频繁")) {
    console.error("Expected the second call to be rejected by the rate limit", {status,error});
    process.exit(1);
  }
' "$status" "$WORK_DIR/second.json"

echo "AI Gateway runtime rate-limit smoke passed for $DATE via $API_BASE"
