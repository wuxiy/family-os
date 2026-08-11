#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

OWNER_PASSWORD_FROM_ENV="${FAMILYOS_OWNER_PASSWORD-}"
DEEPSEEK_KEY_FROM_ENV="${DEEPSEEK_API_KEY-}"
FAKE_MODE_FROM_ENV="${FAMILYOS_AI_FAKE_RESPONSE_ENABLED-}"
HAS_OWNER_PASSWORD_FROM_ENV="${FAMILYOS_OWNER_PASSWORD+x}"
HAS_DEEPSEEK_KEY_FROM_ENV="${DEEPSEEK_API_KEY+x}"
HAS_FAKE_MODE_FROM_ENV="${FAMILYOS_AI_FAKE_RESPONSE_ENABLED+x}"

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

# Environment variables are explicit overrides, matching normal dotenv
# tooling and making CI runs independent from the developer's .env file.
if [[ "$HAS_OWNER_PASSWORD_FROM_ENV" == "x" ]]; then
  export FAMILYOS_OWNER_PASSWORD="$OWNER_PASSWORD_FROM_ENV"
fi
if [[ "$HAS_DEEPSEEK_KEY_FROM_ENV" == "x" ]]; then
  export DEEPSEEK_API_KEY="$DEEPSEEK_KEY_FROM_ENV"
fi
if [[ "$HAS_FAKE_MODE_FROM_ENV" == "x" ]]; then
  export FAMILYOS_AI_FAKE_RESPONSE_ENABLED="$FAKE_MODE_FROM_ENV"
fi

: "${FAMILYOS_OWNER_PASSWORD:?FAMILYOS_OWNER_PASSWORD must be set in .env or the environment}"
: "${DEEPSEEK_API_KEY:?DEEPSEEK_API_KEY must be set for the real DeepSeek smoke}"

if [[ "${FAMILYOS_AI_FAKE_RESPONSE_ENABLED:-false}" == "true" ]]; then
  echo "FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true; set it to false before running the real smoke." >&2
  exit 2
fi

API_BASE="${API_BASE:-http://localhost:8080/api/v1}"
if [[ -z "${DATE:-}" ]]; then
  DATE="$(node -e 'const d = new Date(); d.setUTCDate(d.getUTCDate() - 30); process.stdout.write(d.toISOString().slice(0,10))')"
fi
COOKIE_JAR="$(mktemp)"
WORK_DIR="$(mktemp -d)"
JOURNAL_ID=""

cleanup() {
  if [[ "${KEEP_DATA:-false}" != "true" && -n "$JOURNAL_ID" ]]; then
    curl -sS -b "$COOKIE_JAR" -X DELETE "$API_BASE/summaries?date=$DATE" >/dev/null 2>&1 || true
    curl -sS -b "$COOKIE_JAR" -X DELETE "$API_BASE/journals/$JOURNAL_ID" >/dev/null 2>&1 || true
  fi
  rm -f "$COOKIE_JAR"
  rm -rf "$WORK_DIR"
}
trap cleanup EXIT

json_get() {
  local file="$1"
  local path="$2"
  node -e '
    const fs = require("fs");
    const data = JSON.parse(fs.readFileSync(process.argv[1], "utf8"));
    let value = data;
    for (const part of process.argv[2].split(".")) value = value?.[part];
    if (value === undefined || value === null) process.exit(2);
    process.stdout.write(String(value));
  ' "$file" "$path"
}

api() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local output="${4:-$WORK_DIR/response.json}"
  if [[ -n "$body" ]]; then
    if ! curl -sS --fail-with-body -b "$COOKIE_JAR" -H "Content-Type: application/json" \
      -X "$method" -d "$body" "$API_BASE$path" > "$output"; then
      echo "API request failed: $method $path" >&2
      [[ ! -s "$output" ]] || cat "$output" >&2
      return 1
    fi
  else
    if ! curl -sS --fail-with-body -b "$COOKIE_JAR" -X "$method" "$API_BASE$path" > "$output"; then
      echo "API request failed: $method $path" >&2
      [[ ! -s "$output" ]] || cat "$output" >&2
      return 1
    fi
  fi
}

echo "==> Login"
login_body="$(node -e 'process.stdout.write(JSON.stringify({password: process.env.FAMILYOS_OWNER_PASSWORD}))')"
curl -sS -f -c "$COOKIE_JAR" -H "Content-Type: application/json" \
  -d "$login_body" "$API_BASE/auth/login" > /dev/null

echo "==> Verify real provider configuration (key value is never printed)"
api GET /ai/settings "" "$WORK_DIR/ai-settings.json"
node -e '
  const fs = require("fs");
  const settings = JSON.parse(fs.readFileSync(process.argv[1], "utf8"));
  if (settings.provider !== "deepseek" || settings.fakeResponseEnabled || !settings.apiKeyConfigured || !settings.cloudAllowed || !settings.gatewayProtected) {
    console.error("AI settings are not real DeepSeek mode", {
      provider: settings.provider,
      fakeResponseEnabled: settings.fakeResponseEnabled,
      apiKeyConfigured: settings.apiKeyConfigured,
      cloudAllowed: settings.cloudAllowed,
      gatewayProtected: settings.gatewayProtected
    });
    process.exit(1);
  }
' "$WORK_DIR/ai-settings.json"

echo "==> Create an isolated AI-eligible journal"
journal_body="$(SMOKE_DATE="$DATE" node -e 'process.stdout.write(JSON.stringify({journal_date: process.env.SMOKE_DATE, content: "真实 DeepSeek 发布冒烟：孩子今天主动分享了一件小事，家庭成员认真回应。", involved_member_ids: [], tags: ["其他"], mood: "happy", has_conflict: false, memorable_moment: null, tomorrow_attention: "继续及时回应", sensitivity_level: "normal", ai_allowed: true, memory_candidate_allowed: false}))')"
api POST /journals "$journal_body" "$WORK_DIR/journal.json"
JOURNAL_ID="$(json_get "$WORK_DIR/journal.json" id)"

echo "==> Call DeepSeek through the API"
summary_body="$(SMOKE_DATE="$DATE" node -e 'process.stdout.write(JSON.stringify({journal_date: process.env.SMOKE_DATE}))')"
api POST /summaries "$summary_body" "$WORK_DIR/summary.json"
node -e '
  const fs = require("fs");
  const result = JSON.parse(fs.readFileSync(process.argv[1], "utf8"));
  if (!result.summary || !result.suggestion || result.summary.modelProvider !== "deepseek") {
    console.error("DeepSeek summary response is incomplete", result);
    process.exit(1);
  }
  console.log(`DeepSeek smoke response: provider=${result.summary.modelProvider} model=${result.summary.modelName}`);
' "$WORK_DIR/summary.json"

echo "Real DeepSeek smoke passed for $DATE via $API_BASE"
