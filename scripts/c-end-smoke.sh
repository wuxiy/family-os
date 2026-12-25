#!/usr/bin/env bash
# C 端小程序第一期 API 冒烟（GATE-03）：
# Owner 生成邀请码 → 假微信 join → member 会话闭环（记录/回顾/任务/记忆）
# → Owner-only 403 反例 → 邀请码一次性与限流 → 登出。
# 前置：API 以 local profile + FAMILYOS_C_END_ENABLED=true +
# FAMILYOS_WECHAT_FAKE_ENABLED=true + FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true 启动。
set -euo pipefail

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

API_BASE="${API_BASE:-http://localhost:8080/api/v1}"
OWNER_PASSWORD="${FAMILYOS_OWNER_PASSWORD:-changeme}"
DATE="${DATE:-$(node -e "process.stdout.write(new Date().toLocaleDateString('en-CA'))")}"
MEMBER_NAME="C端冒烟成员-$(date +%s)"
IDENTITY="c-smoke-identity-$(date +%s)"
BOGUS_CODE="ZZZZ9999"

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

owner_api() {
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

member_api() {
  local method="$1"
  local path="$2"
  local token="$3"
  local body="${4:-}"
  local output="${5:-$WORK_DIR/member-response.json}"

  if [[ -n "$body" ]]; then
    curl -sS -f -H "Content-Type: application/json" -H "familyos_token: $token" \
      -X "$method" -d "$body" "$API_BASE$path" > "$output"
  else
    curl -sS -f -H "familyos_token: $token" -X "$method" "$API_BASE$path" > "$output"
  fi
}

# 断言 HTTP 状态（member/匿名请求）。
expect_member_status() {
  local method="$1"
  local path="$2"
  local expected="$3"
  local token="${4:-}"
  local body="${5:-}"
  local output="$WORK_DIR/expected-status.json"
  local args=(-sS -o "$output" -w "%{http_code}" -X "$method")
  [[ -n "$token" ]] && args+=(-H "familyos_token: $token")
  [[ -n "$body" ]] && args+=(-H "Content-Type: application/json" -d "$body")
  local status
  status="$(curl "${args[@]}" "$API_BASE$path")"
  if [[ "$status" != "$expected" ]]; then
    echo "Expected $method $path to return $expected (member), got $status" >&2
    cat "$output" >&2 || true
    exit 1
  fi
  echo "$status $output"
}

echo "==> Owner login"
curl -sS -f -c "$COOKIE_JAR" -H "Content-Type: application/json" \
  -d "{\"password\":\"$OWNER_PASSWORD\"}" "$API_BASE/auth/login" > /dev/null

echo "==> 准备家庭成员（每次运行独立成员，避免同一 provider 重复绑定身份）"
owner_api POST /members "{\"displayName\":\"$MEMBER_NAME\",\"role\":\"other\",\"birth_date\":null,\"notes\":\"C 端冒烟\"}" "$WORK_DIR/member-created.json"
MEMBER_ID="$(json_get "$WORK_DIR/member-created.json" id)"
echo "member id: $MEMBER_ID"

echo "==> Owner 生成指定成员邀请码（AUTH-04）"
owner_api POST /invite-codes "{\"memberId\":$MEMBER_ID}" "$WORK_DIR/invite-created.json"
INVITE_CODE="$(json_get "$WORK_DIR/invite-created.json" code)"
INVITE_ID="$(json_get "$WORK_DIR/invite-created.json" id)"
if [[ "${#INVITE_CODE}" != "8" ]]; then
  echo "Expected 8-char invite code, got $INVITE_CODE" >&2
  exit 1
fi
owner_api GET /invite-codes "" "$WORK_DIR/invite-list.json"
node -e '
  const rows = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
  const hit = rows.find((row) => String(row.id) === process.argv[2]);
  if (!hit) { console.error("invite list missing created code"); process.exit(2); }
  if (!hit.codeHint || "code" in hit) { console.error("invite list must expose codeHint only, no plaintext"); process.exit(2); }
' "$WORK_DIR/invite-list.json" "$INVITE_ID"

echo "==> 未绑定身份登录返回 JOIN_REQUIRED（AUTH-03）"
JOIN_REQUIRED_STATUS="$(curl -sS -o "$WORK_DIR/login-unbound.json" -w "%{http_code}" \
  -H "Content-Type: application/json" -d "{\"code\":\"$IDENTITY\"}" "$API_BASE/c/auth/wechat-login")"
if [[ "$JOIN_REQUIRED_STATUS" != "409" ]]; then
  echo "Expected unbound wechat-login to return 409, got $JOIN_REQUIRED_STATUS" >&2
  cat "$WORK_DIR/login-unbound.json" >&2
  exit 1
fi
UNBOUND_CODE="$(json_get "$WORK_DIR/login-unbound.json" code)"
if [[ "$UNBOUND_CODE" != "JOIN_REQUIRED" ]]; then
  echo "Expected JOIN_REQUIRED business code, got $UNBOUND_CODE" >&2
  exit 1
fi

echo "==> 邀请码 join 成功（FLOW-01）"
curl -sS -f -H "Content-Type: application/json" \
  -d "{\"inviteCode\":\"$INVITE_CODE\",\"wechatCode\":\"$IDENTITY\"}" \
  "$API_BASE/c/auth/join" > "$WORK_DIR/join.json"
TOKEN="$(json_get "$WORK_DIR/join.json" token)"
JOINED_NOW="$(json_get "$WORK_DIR/join.json" joinedNow)"
ACCOUNT_ID="$(json_get "$WORK_DIR/join.json" member.accountId)"
if [[ "$JOINED_NOW" != "true" ]]; then
  echo "Expected joinedNow=true on first join" >&2
  exit 1
fi
echo "member account: $ACCOUNT_ID"

echo "==> 再次登录恢复同一账号且不消耗邀请码（FLOW-02）"
curl -sS -f -H "Content-Type: application/json" -d "{\"code\":\"$IDENTITY\"}" \
  "$API_BASE/c/auth/wechat-login" > "$WORK_DIR/login-again.json"
TOKEN="$(json_get "$WORK_DIR/login-again.json" token)"
LOGIN_ACCOUNT="$(json_get "$WORK_DIR/login-again.json" member.accountId)"
LOGIN_JOINED_NOW="$(json_get "$WORK_DIR/login-again.json" joinedNow)"
if [[ "$LOGIN_ACCOUNT" != "$ACCOUNT_ID" || "$LOGIN_JOINED_NOW" != "false" ]]; then
  echo "Expected repeat login to reuse account $ACCOUNT_ID with joinedNow=false, got $LOGIN_ACCOUNT/$LOGIN_JOINED_NOW" >&2
  exit 1
fi

echo "==> 匿名与 member 会话边界（AUTH-01/AUTH-02）"
ANON_ME="$(curl -sS -o /dev/null -w "%{http_code}" "$API_BASE/c/auth/me")"
if [[ "$ANON_ME" != "401" ]]; then
  echo "Expected anonymous /c/auth/me to return 401, got $ANON_ME" >&2
  exit 1
fi
member_api GET /c/auth/me "$TOKEN" "" "$WORK_DIR/me.json"
ME_MEMBER_ID="$(json_get "$WORK_DIR/me.json" member.memberId)"
if [[ "$ME_MEMBER_ID" != "$MEMBER_ID" ]]; then
  echo "Expected me.memberId=$MEMBER_ID, got $ME_MEMBER_ID" >&2
  exit 1
fi
member_api GET /c/ai-status "$TOKEN" "" "$WORK_DIR/ai-status.json"
CLOUD_ALLOWED="$(json_get "$WORK_DIR/ai-status.json" cloudAllowed)"
if [[ "$CLOUD_ALLOWED" != "true" && "$CLOUD_ALLOWED" != "false" ]]; then
  echo "Expected /c/ai-status cloudAllowed boolean" >&2
  exit 1
fi

echo "==> Owner-only 接口对 member 返回 403（AUTH-10/GATE-03）"
for CASE in \
  "GET /invite-codes" \
  "POST /invite-codes|{\"memberId\":$MEMBER_ID}" \
  "PUT /families/me|{\"name\":\"x\",\"timezone\":\"Asia/Shanghai\"}" \
  "POST /members|{\"displayName\":\"x\",\"role\":\"other\"}" \
  "PUT /ai/settings/cloud-permission|{\"allowed\":false}" \
  "GET /export/full" \
  "POST /families/me/data-deletion|{\"password\":\"x\",\"confirmation\":\"x\"}"; do
  METHOD="${CASE%% *}"
  REST="${CASE#* }"
  PATH_PART="${REST%%|*}"
  BODY_PART="${REST#*|}"
  [[ "$BODY_PART" == "$REST" ]] && BODY_PART=""
  echo "  403 <- $METHOD $PATH_PART"
  expect_member_status "$METHOD" "$PATH_PART" 403 "$TOKEN" "$BODY_PART" > /dev/null
done
# 白名单外的新路径也默认 403（AUTH-09）。
expect_member_status GET /timeline 403 "$TOKEN" > /dev/null

echo "==> 快速记录：作者由会话强制（AUTH-11/FLOW-03/FLOW-04）"
member_api POST /journals "$TOKEN" \
  "{\"journalDate\":\"$DATE\",\"authorMemberId\":null,\"content\":\"C 端冒烟记录：孩子今天主动收拾了积木。她看起来很自豪。\",\"involvedMemberIds\":[$MEMBER_ID],\"tags\":[\"育儿\"],\"mood\":\"happy\",\"hasConflict\":false,\"memorableMoment\":null,\"tomorrowAttention\":null,\"sensitivityLevel\":\"normal\",\"aiAllowed\":true,\"memoryCandidateAllowed\":true}" \
  "$WORK_DIR/journal.json"
JOURNAL_AUTHOR="$(json_get "$WORK_DIR/journal.json" authorMemberId)"
if [[ "$JOURNAL_AUTHOR" != "$MEMBER_ID" ]]; then
  echo "Expected server-forced authorMemberId=$MEMBER_ID, got $JOURNAL_AUTHOR" >&2
  exit 1
fi
JOURNAL_ID="$(json_get "$WORK_DIR/journal.json" id)"
member_api GET "/journals?date=$DATE" "$TOKEN" "" "$WORK_DIR/journals-date.json"
node -e '
  const rows = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
  if (!rows.some((row) => String(row.id) === process.argv[2])) { process.exit(2); }
' "$WORK_DIR/journals-date.json" "$JOURNAL_ID"

echo "==> Owner 记录对 member 只读（AUTH-11）"
owner_api POST /journals "{\"journal_date\":\"$DATE\",\"author_member_id\":null,\"content\":\"Owner 冒烟记录，member 只能读。\",\"involved_member_ids\":[],\"tags\":[],\"mood\":\"relaxed\",\"has_conflict\":false,\"memorable_moment\":null,\"tomorrow_attention\":null,\"sensitivity_level\":\"normal\",\"ai_allowed\":true,\"memory_candidate_allowed\":true}" "$WORK_DIR/owner-journal.json"
OWNER_JOURNAL_ID="$(json_get "$WORK_DIR/owner-journal.json" id)"
member_api GET "/journals/$OWNER_JOURNAL_ID" "$TOKEN" "" "$WORK_DIR/owner-journal-read.json"
expect_member_status PUT "/journals/$OWNER_JOURNAL_ID" 403 "$TOKEN" '{"journalDate":"2026-01-01"}' > /dev/null
expect_member_status DELETE "/journals/$OWNER_JOURNAL_ID" 403 "$TOKEN" > /dev/null

echo "==> 生成今日回顾（FLOW-06，需 Fake AI 或真实 key）"
member_api POST /summaries "$TOKEN" "{\"journalDate\":\"$DATE\"}" "$WORK_DIR/summary.json"
SUGGESTION_ID="$(json_get "$WORK_DIR/summary.json" suggestion.id)"
CANDIDATE_ID="$(json_get "$WORK_DIR/summary.json" "candidates[0].id")"
MODEL_NAME="$(json_get "$WORK_DIR/summary.json" summary.modelName)"
if [[ -z "$SUGGESTION_ID" || -z "$CANDIDATE_ID" || -z "$MODEL_NAME" ]]; then
  echo "Expected summary to return suggestion/candidates/modelName" >&2
  exit 1
fi

echo "==> 确认行动：草稿 → 任务（FLOW-07）"
member_api POST "/task-drafts/from-suggestion/$SUGGESTION_ID" "$TOKEN" "" "$WORK_DIR/draft.json"
DRAFT_TITLE="$(json_get "$WORK_DIR/draft.json" title)"
DRAFT_DUE="$(json_get "$WORK_DIR/draft.json" dueDate)"
member_api POST /tasks "$TOKEN" \
  "{\"title\":\"$DRAFT_TITLE\",\"description\":null,\"assignedMemberId\":null,\"dueDate\":\"$DRAFT_DUE\",\"dueTime\":null,\"sourceType\":\"ai_suggestion\",\"sourceId\":$SUGGESTION_ID,\"sensitivityLevel\":\"normal\"}" \
  "$WORK_DIR/task.json"
TASK_ID="$(json_get "$WORK_DIR/task.json" id)"
member_api GET "/summaries?date=$DATE" "$TOKEN" "" "$WORK_DIR/linked-summary.json"
if [[ "$(json_get "$WORK_DIR/linked-summary.json" sourceTaskStatus)" != "pending" ]]; then
  echo "Expected confirmed action to be in plan, not completed" >&2
  exit 1
fi
# 重复建任务被服务端拒绝（无半成品/不重复）。
REPEAT_STATUS="$(curl -sS -o "$WORK_DIR/task-repeat.json" -w "%{http_code}" \
  -H "Content-Type: application/json" -H "familyos_token: $TOKEN" \
  -d "{\"title\":\"$DRAFT_TITLE\",\"description\":null,\"assignedMemberId\":null,\"dueDate\":\"$DRAFT_DUE\",\"dueTime\":null,\"sourceType\":\"ai_suggestion\",\"sourceId\":$SUGGESTION_ID,\"sensitivityLevel\":\"normal\"}" \
  "$API_BASE/tasks")"
if [[ "$REPEAT_STATUS" != "400" ]]; then
  echo "Expected repeated suggestion->task to be rejected with 400, got $REPEAT_STATUS" >&2
  exit 1
fi

echo "==> 计划页两次独立请求 + 完成任务带反馈（FLOW-08）"
member_api GET "/tasks?scope=today" "$TOKEN" "" "$WORK_DIR/today-tasks.json"
member_api GET "/tasks?scope=overdue" "$TOKEN" "" "$WORK_DIR/overdue-tasks.json"
member_api POST "/tasks/$TASK_ID/complete" "$TOKEN" "{\"feedbackScore\":5,\"feedbackNote\":\"冒烟反馈\"}" "$WORK_DIR/completed.json"
COMPLETED_STATUS="$(json_get "$WORK_DIR/completed.json" status)"
COMPLETED_SCORE="$(json_get "$WORK_DIR/completed.json" feedbackScore)"
member_api GET "/summaries?date=$DATE" "$TOKEN" "" "$WORK_DIR/completed-summary.json"
if [[ "$(json_get "$WORK_DIR/completed-summary.json" sourceTaskStatus)" != "done" ]]; then
  echo "Expected summary to show the completed task" >&2
  exit 1
fi
if [[ "$COMPLETED_STATUS" != "done" || "$COMPLETED_SCORE" != "5" ]]; then
  echo "Expected completed task with feedbackScore=5, got $COMPLETED_STATUS/$COMPLETED_SCORE" >&2
  exit 1
fi

echo "==> 确认记忆候选（FLOW-09）"
member_api POST "/memory-candidates/$CANDIDATE_ID/confirm" "$TOKEN" '{"confirmSensitive":false}' "$WORK_DIR/memory.json"
MEMORY_ID="$(json_get "$WORK_DIR/memory.json" id)"
if [[ -z "$MEMORY_ID" ]]; then
  echo "Expected confirmed family memory id" >&2
  exit 1
fi

echo "==> 邀请码一次性：其他身份复用被拒（AUTH-05/ERR-03）"
REUSE_STATUS="$(curl -sS -o "$WORK_DIR/reuse.json" -w "%{http_code}" -H "Content-Type: application/json" \
  -d "{\"inviteCode\":\"$INVITE_CODE\",\"wechatCode\":\"$IDENTITY-other\"}" "$API_BASE/c/auth/join")"
if [[ "$REUSE_STATUS" != "400" ]]; then
  echo "Expected reused invite to return 400, got $REUSE_STATUS" >&2
  cat "$WORK_DIR/reuse.json" >&2
  exit 1
fi

echo "==> join 失败限流：第 6 次 429 + Retry-After（AUTH-07）"
RATE_LIMITED="false"
for _ in 1 2 3 4 5 6; do
  ATTEMPT="$(curl -sS -D "$WORK_DIR/join-headers.txt" -o "$WORK_DIR/join-attempt.json" -w "%{http_code}" \
    -H "Content-Type: application/json" \
    -d "{\"inviteCode\":\"$BOGUS_CODE\",\"wechatCode\":\"$IDENTITY-rate\"}" "$API_BASE/c/auth/join")"
  if [[ "$ATTEMPT" == "429" ]]; then
    RATE_LIMITED="true"
    grep -qi "^retry-after:" "$WORK_DIR/join-headers.txt" || {
      echo "429 response missing Retry-After header" >&2
      exit 1
    }
    break
  fi
done
if [[ "$RATE_LIMITED" != "true" ]]; then
  echo "Expected 6th failed join to be rate limited (429)" >&2
  exit 1
fi

echo "==> 登出后服务端会话失效（FLOW-11）"
member_api POST /c/auth/logout "$TOKEN" "" "$WORK_DIR/logout.json"
POST_LOGOUT="$(curl -sS -o /dev/null -w "%{http_code}" -H "familyos_token: $TOKEN" "$API_BASE/c/auth/me")"
if [[ "$POST_LOGOUT" != "401" ]]; then
  echo "Expected /c/auth/me after logout to return 401, got $POST_LOGOUT" >&2
  exit 1
fi

echo "C-end smoke passed for $DATE via $API_BASE (member $MEMBER_NAME)"
