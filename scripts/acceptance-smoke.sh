#!/usr/bin/env bash
set -euo pipefail

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

API_BASE="${API_BASE:-http://localhost:8080/api/v1}"
OWNER_PASSWORD="${FAMILYOS_OWNER_PASSWORD:-changeme}"
DATE="${DATE:-$(node -e "const d = new Date(); d.setDate(d.getDate() - 30); process.stdout.write(d.toLocaleDateString('en-CA'))")}"
MONTH="${DATE:0:7}"
SUGGESTION_DATE="$(node -e "const [y,m,d]=process.argv[1].split('-').map(Number); const dt=new Date(Date.UTC(y,m-1,d+1)); process.stdout.write(dt.toISOString().slice(0,10));" "$DATE")"

COOKIE_JAR="$(mktemp)"
WORK_DIR="$(mktemp -d)"

cleanup() {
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
    const path = process.argv[2].split(".");
    let value = data;
    for (const part of path) {
      if (part.endsWith("]")) {
        const [name, index] = part.slice(0, -1).split("[");
        value = value[name][Number(index)];
      } else {
        value = value[part];
      }
    }
    if (value === undefined || value === null) process.exit(2);
    process.stdout.write(String(value));
  ' "$file" "$path"
}

json_array_has_id() {
  local file="$1"
  local id="$2"
  node -e '
    const fs = require("fs");
    const rows = JSON.parse(fs.readFileSync(process.argv[1], "utf8"));
    if (!Array.isArray(rows) || !rows.some((row) => String(row.id) === process.argv[2])) process.exit(2);
  ' "$file" "$id"
}

json_array_missing_id() {
  local file="$1"
  local id="$2"
  node -e '
    const fs = require("fs");
    const rows = JSON.parse(fs.readFileSync(process.argv[1], "utf8"));
    if (!Array.isArray(rows) || rows.some((row) => String(row.id) === process.argv[2])) process.exit(2);
  ' "$file" "$id"
}

normalize_prompt_version() {
  node -e '
    const raw = process.argv[1] ?? "";
    const value = raw.trim() || "v2";
    if (!/^v\d+$/.test(value)) {
      console.error(`APP_AI_PROMPT_DAILY_SUMMARY_VERSION must match v<digits>, got ${value}`);
      process.exit(2);
    }
    process.stdout.write(value);
  ' "${1:-}"
}

api() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local output="${4:-$WORK_DIR/response.json}"

  if [[ -n "$body" ]]; then
    curl -sS -f -b "$COOKIE_JAR" -H "Content-Type: application/json" \
      -X "$method" -d "$body" "$API_BASE$path" > "$output"
  else
    curl -sS -f -b "$COOKIE_JAR" -X "$method" "$API_BASE$path" > "$output"
  fi
}

api_expect_status() {
  local method="$1"
  local path="$2"
  local expected_status="$3"
  local body="${4:-}"
  local output="${5:-$WORK_DIR/expected-status.json}"
  local status

  if [[ -n "$body" ]]; then
    status="$(curl -sS -o "$output" -w "%{http_code}" -b "$COOKIE_JAR" -H "Content-Type: application/json" \
      -X "$method" -d "$body" "$API_BASE$path")"
  else
    status="$(curl -sS -o "$output" -w "%{http_code}" -b "$COOKIE_JAR" -X "$method" "$API_BASE$path")"
  fi

  if [[ "$status" != "$expected_status" ]]; then
    echo "Expected $method $path to return $expected_status, got $status" >&2
    cat "$output" >&2
    exit 1
  fi
}

echo "==> Login"
curl -sS -f -c "$COOKIE_JAR" -H "Content-Type: application/json" \
  -d "{\"password\":\"$OWNER_PASSWORD\"}" "$API_BASE/auth/login" > /dev/null

echo "==> AI settings"
api GET /ai/settings "" "$WORK_DIR/ai-settings.json"
provider="$(json_get "$WORK_DIR/ai-settings.json" provider)"
model_name="$(json_get "$WORK_DIR/ai-settings.json" modelName)"
prompt_version="$(json_get "$WORK_DIR/ai-settings.json" promptVersion)"
cloud_allowed="$(json_get "$WORK_DIR/ai-settings.json" cloudAllowed)"
fake_response_enabled="$(json_get "$WORK_DIR/ai-settings.json" fakeResponseEnabled)"
api_key_configured="$(json_get "$WORK_DIR/ai-settings.json" apiKeyConfigured)"
expected_prompt_version="$(normalize_prompt_version "${APP_AI_PROMPT_DAILY_SUMMARY_VERSION:-}")"
if [[ "$provider" != "deepseek" || -z "$model_name" || -z "$prompt_version" ]]; then
  echo "AI settings should expose deepseek provider, modelName and promptVersion" >&2
  exit 1
fi
if [[ "$prompt_version" != "$expected_prompt_version" ]]; then
  echo "Expected AI settings promptVersion=$expected_prompt_version, got $prompt_version" >&2
  exit 1
fi
if [[ "$cloud_allowed" != "true" ]]; then
  echo "AI cloud model access is disabled. Set FAMILYOS_AI_CLOUD_ALLOWED=true for acceptance smoke." >&2
  exit 1
fi
if [[ "$fake_response_enabled" != "true" && "$api_key_configured" != "true" ]]; then
  echo "Enable FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true or configure DEEPSEEK_API_KEY before running acceptance smoke." >&2
  exit 1
fi

echo "==> Family + members"
api PUT /families/me '{"name":"FamilyOS 验收家庭","timezone":"Asia/Shanghai"}'

api POST /members '{"display_name":"爸爸","role":"father","birth_date":null,"notes":"验收成员"}' "$WORK_DIR/father.json"
father_id="$(json_get "$WORK_DIR/father.json" id)"
api POST /members '{"display_name":"妈妈","role":"mother","birth_date":null,"notes":"验收成员"}' "$WORK_DIR/mother.json"
mother_id="$(json_get "$WORK_DIR/mother.json" id)"
api POST /members '{"display_name":"孩子","role":"child","birth_date":"2020-05-20","notes":"验收成员"}' "$WORK_DIR/child.json"
child_id="$(json_get "$WORK_DIR/child.json" id)"
child_birth_date="$(json_get "$WORK_DIR/child.json" birthDate)"
if [[ "$child_birth_date" != "2020-05-20" ]]; then
  echo "Expected child birthDate to persist, got $child_birth_date" >&2
  exit 1
fi
api POST /members '{"display_name":"奶奶","role":"grandmother","birth_date":null,"notes":"验收成员"}' "$WORK_DIR/grandmother.json"
grandmother_id="$(json_get "$WORK_DIR/grandmother.json" id)"

echo "==> Journals"
api POST /journals "{\"journal_date\":\"$DATE\",\"author_member_id\":$father_id,\"content\":\"孩子今天主动说谢谢，晚饭时大家都笑了。\",\"involved_member_ids\":[$child_id,$mother_id],\"tags\":[\"育儿\",\"记忆\"],\"mood\":\"happy\",\"has_conflict\":false,\"memorable_moment\":\"孩子第一次主动说谢谢\",\"tomorrow_attention\":\"继续及时回应\",\"sensitivity_level\":\"normal\",\"ai_allowed\":true,\"memory_candidate_allowed\":true}" "$WORK_DIR/journal-1.json"
journal_1_id="$(json_get "$WORK_DIR/journal-1.json" id)"

api POST /journals "{\"journal_date\":\"$DATE\",\"author_member_id\":$mother_id,\"content\":\"这条是私密冲突记录，不允许 AI 分析。\",\"involved_member_ids\":[$father_id,$mother_id],\"tags\":[\"伴侣\",\"冲突\"],\"mood\":\"anxious\",\"has_conflict\":true,\"memorable_moment\":null,\"tomorrow_attention\":null,\"sensitivity_level\":\"private\",\"ai_allowed\":false,\"memory_candidate_allowed\":true}" "$WORK_DIR/journal-2.json"
journal_2_memory_allowed="$(json_get "$WORK_DIR/journal-2.json" memoryCandidateAllowed)"
if [[ "$journal_2_memory_allowed" != "false" ]]; then
  echo "Expected AI-disallowed journal to normalize memoryCandidateAllowed=false, got $journal_2_memory_allowed" >&2
  exit 1
fi

api POST /journals "{\"journal_date\":\"$DATE\",\"author_member_id\":$father_id,\"content\":\"这条允许总结，但不允许进入长期记忆候选。\",\"involved_member_ids\":[$grandmother_id],\"tags\":[\"老人\"],\"mood\":\"relaxed\",\"has_conflict\":false,\"memorable_moment\":null,\"tomorrow_attention\":\"明天问候奶奶\",\"sensitivity_level\":\"normal\",\"ai_allowed\":true,\"memory_candidate_allowed\":false}" "$WORK_DIR/journal-3.json"
journal_3_id="$(json_get "$WORK_DIR/journal-3.json" id)"

api GET "/journals?date=$DATE" "" "$WORK_DIR/journals-by-date.json"
json_array_has_id "$WORK_DIR/journals-by-date.json" "$journal_1_id"
json_array_has_id "$WORK_DIR/journals-by-date.json" "$journal_3_id"
api GET "/journals?from=$DATE&to=$DATE" "" "$WORK_DIR/journals-by-range.json"
json_array_has_id "$WORK_DIR/journals-by-range.json" "$journal_1_id"
api GET "/journals?days=31" "" "$WORK_DIR/journals-recent-days.json"
json_array_has_id "$WORK_DIR/journals-recent-days.json" "$journal_1_id"
api_expect_status GET "/journals?from=$DATE" 400

echo "==> Member delete guard"
api_expect_status DELETE "/members/$child_id" 400

echo "==> Generate summary"
api POST /summaries "{\"journal_date\":\"$DATE\"}" "$WORK_DIR/summary.json"
candidate_id="$(json_get "$WORK_DIR/summary.json" "candidates[0].id")"
candidate_source_id="$(json_get "$WORK_DIR/summary.json" "candidates[0].sourceJournalIds[0]")"
suggestion_id="$(json_get "$WORK_DIR/summary.json" "suggestion.id")"

if [[ "$candidate_source_id" == "$journal_3_id" ]]; then
  echo "Candidate source journal id must not reference memory-disallowed journal $journal_3_id" >&2
  exit 1
fi
api GET "/suggestions?for_date=$SUGGESTION_DATE" "" "$WORK_DIR/suggestion-for-date.json"
suggestion_for_date_id="$(json_get "$WORK_DIR/suggestion-for-date.json" id)"
if [[ "$suggestion_for_date_id" != "$suggestion_id" ]]; then
  echo "Expected for_date suggestion id $suggestion_id, got $suggestion_for_date_id" >&2
  exit 1
fi
api GET "/suggestions?forDate=$SUGGESTION_DATE" "" "$WORK_DIR/suggestion-for-date-alias.json"
suggestion_for_date_alias_id="$(json_get "$WORK_DIR/suggestion-for-date-alias.json" id)"
if [[ "$suggestion_for_date_alias_id" != "$suggestion_id" ]]; then
  echo "Expected forDate suggestion id $suggestion_id, got $suggestion_for_date_alias_id" >&2
  exit 1
fi

echo "==> Feedback suggestion"
api_expect_status PATCH "/suggestions/$suggestion_id" 400 '{"status":"done"}'
api_expect_status PATCH "/suggestions/$suggestion_id" 400 '{"status":"pending","feedback_score":3}'
api_expect_status PATCH "/suggestions/$suggestion_id" 400 '{"status":"pending","feedback_note":"还没执行先记录"}'
api PATCH "/suggestions/$suggestion_id" '{"status":"done","feedback_score":4,"feedback_note":"验收反馈：可执行"}' "$WORK_DIR/feedback.json"
feedback_status="$(json_get "$WORK_DIR/feedback.json" status)"
feedback_score="$(json_get "$WORK_DIR/feedback.json" feedbackScore)"
feedback_note="$(json_get "$WORK_DIR/feedback.json" feedbackNote)"
if [[ "$feedback_status" != "done" || "$feedback_score" != "4" || "$feedback_note" != "验收反馈：可执行" ]]; then
  echo "Expected persisted feedback status/score/note, got $feedback_status/$feedback_score/$feedback_note" >&2
  exit 1
fi
api_expect_status DELETE "/summaries?date=$DATE" 400 "" "$WORK_DIR/summary-delete-blocked-by-feedback.json"

echo "==> Edit candidate"
api PATCH "/memory-candidates/$candidate_id" '{"title":"编辑后的记忆候选","content":"编辑后的候选正文"}' "$WORK_DIR/candidate-edited.json"
edited_candidate_title="$(json_get "$WORK_DIR/candidate-edited.json" title)"
if [[ "$edited_candidate_title" != "编辑后的记忆候选" ]]; then
  echo "Expected edited candidate title to persist" >&2
  exit 1
fi

echo "==> Confirm candidate"
api POST "/memory-candidates/$candidate_id/confirm" '{}' "$WORK_DIR/memory.json"
memory_id="$(json_get "$WORK_DIR/memory.json" id)"
api GET /memories "" "$WORK_DIR/memory-count.json"
memory_count="$(json_get "$WORK_DIR/memory-count.json" count)"
if [[ "$memory_count" -lt 1 ]]; then
  echo "Expected confirmed memory count to be at least 1, got $memory_count" >&2
  exit 1
fi
api_expect_status PATCH "/memory-candidates/$candidate_id" 400 '{"status":"rejected"}'

echo "==> Edit confirmed memory"
api PATCH "/memories/$memory_id" "{\"title\":\"编辑后的家庭记忆\",\"content\":\"编辑后的家庭记忆正文\",\"tags\":[\"验收\",\"记忆\"],\"occurred_date\":\"$DATE\",\"sensitivity_level\":\"normal\"}" "$WORK_DIR/memory-updated.json"
updated_memory_title="$(json_get "$WORK_DIR/memory-updated.json" title)"
if [[ "$updated_memory_title" != "编辑后的家庭记忆" ]]; then
  echo "Expected updated memory title to persist" >&2
  exit 1
fi

echo "==> Stale propagation"
api POST /journals "{\"journal_date\":\"$DATE\",\"author_member_id\":$father_id,\"content\":\"追加一条记录，用于验证 stale。\",\"involved_member_ids\":[],\"tags\":[\"其他\"],\"mood\":\"relaxed\",\"has_conflict\":false,\"memorable_moment\":null,\"tomorrow_attention\":null,\"sensitivity_level\":\"normal\",\"ai_allowed\":true,\"memory_candidate_allowed\":true}" "$WORK_DIR/journal-4.json"
api GET "/summaries?date=$DATE" "" "$WORK_DIR/summary-view.json"
stale="$(json_get "$WORK_DIR/summary-view.json" stale)"
view_model_name="$(json_get "$WORK_DIR/summary-view.json" meta.modelName)"
view_prompt_version="$(json_get "$WORK_DIR/summary-view.json" meta.promptVersion)"
if [[ "$stale" != "true" ]]; then
  echo "Expected summary stale=true after appending journal, got $stale" >&2
  exit 1
fi
if [[ -z "$view_model_name" || -z "$view_prompt_version" ]]; then
  echo "Expected summary view meta.modelName and meta.promptVersion" >&2
  exit 1
fi
if [[ "$view_prompt_version" != "$expected_prompt_version" ]]; then
  echo "Expected summary view promptVersion=$expected_prompt_version, got $view_prompt_version" >&2
  exit 1
fi

echo "==> Regenerate summary and reject new candidate"
api POST /summaries "{\"journalDate\":\"$DATE\"}" "$WORK_DIR/summary-regenerated.json"
new_candidate_id="$(json_get "$WORK_DIR/summary-regenerated.json" "candidates[0].id")"
new_suggestion_id="$(json_get "$WORK_DIR/summary-regenerated.json" "suggestion.id")"
api GET "/suggestions?for_date=$SUGGESTION_DATE" "" "$WORK_DIR/suggestion-after-regenerate.json"
latest_suggestion_id="$(json_get "$WORK_DIR/suggestion-after-regenerate.json" id)"
latest_suggestion_status="$(json_get "$WORK_DIR/suggestion-after-regenerate.json" status)"
if [[ "$latest_suggestion_id" != "$new_suggestion_id" || "$latest_suggestion_status" != "pending" ]]; then
  echo "Expected regenerated pending suggestion $new_suggestion_id, got $latest_suggestion_id/$latest_suggestion_status" >&2
  exit 1
fi
api PATCH "/memory-candidates/$new_candidate_id" '{"status":"rejected"}' "$WORK_DIR/candidate-rejected.json"
api GET "/memory-candidates?status=confirmed" "" "$WORK_DIR/candidates-confirmed.json"
json_array_has_id "$WORK_DIR/candidates-confirmed.json" "$candidate_id"
api GET "/memory-candidates?status=rejected" "" "$WORK_DIR/candidates-rejected.json"
json_array_has_id "$WORK_DIR/candidates-rejected.json" "$new_candidate_id"
api_expect_status GET "/memory-candidates?status=archived" 400

echo "==> Export monthly markdown"
api_expect_status GET "/export/monthly?month=not-a-month" 400
api GET "/export/monthly?month=$MONTH" "" "$WORK_DIR/export.md"
grep -q "# $MONTH 家庭记录" "$WORK_DIR/export.md"
grep -q "编辑后的家庭记忆" "$WORK_DIR/export.md"

echo "==> Delete confirmed memory"
api DELETE "/memories/$memory_id"
api GET "/memories/recent?limit=100" "" "$WORK_DIR/memories-after-delete.json"
json_array_missing_id "$WORK_DIR/memories-after-delete.json" "$memory_id"

echo "Acceptance smoke passed for $DATE via $API_BASE"
