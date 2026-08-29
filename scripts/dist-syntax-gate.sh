#!/usr/bin/env bash
# 构建产物语法门槛（CEND-UI-008 复验门）：对指定 dist 目录下所有 JS
# 执行 node --check，任何解析失败即退出非零。
# 用法：bash scripts/dist-syntax-gate.sh [dist目录]（默认 apps/miniapp/dist）
set -euo pipefail

cd "$(dirname "$0")/.."
DIST="${1:-apps/miniapp/dist}"
# 显式传参时相对调用方当前目录解析。
if [[ "$#" -ge 1 && -d "$OLDPWD/$1" ]]; then
  DIST="$OLDPWD/$1"
fi

if [[ ! -d "$DIST" ]]; then
  echo "dist-syntax-gate: 目录不存在：$DIST" >&2
  exit 1
fi

fail=0
count=0
while IFS= read -r -d '' file; do
  count=$((count + 1))
  if ! node --check "$file" >/dev/null 2>&1; then
    echo "语法错误：$file" >&2
    fail=1
  fi
done < <(find "$DIST" -name "*.js" -print0)

echo "dist-syntax-gate：$count 个文件，$([ $fail -eq 0 ] && echo 全部通过 || echo 存在失败)"
exit $fail
