# FamilyOS P1 MVP 验收状态

> 日期：2026-06-27
> 范围：`docs/requirements/2026-06-18-p1-mvp-loop-design.md` §9 的 P1 验收项
> 结论：非 Docker 路径已具备可验收实现；Docker 全栈和真实 PostgreSQL smoke 按用户要求留待手动验证。

## 1. 当前实现栈

- Web：Next.js 16.x + React 19 + TypeScript + Tailwind 4 + TanStack Query。
- API：Maven + JDK 21 + Spring Boot 3.5.3 + Spring AI DeepSeek starter 1.0.0。
- Data：PostgreSQL 17 + Flyway。
- AI Provider：DeepSeek 优先；默认 prompt 版本 `v2`；默认允许云模型，支持 Fake AI 本地闭环验收。

Spring Boot 4 / Spring AI 2 保留为后续升级目标，不作为 P1 当前运行前提。

## 2. 验收矩阵

| # | 验收项 | 当前状态 | 证据 |
|---|---|---|---|
| 1 | 创建/编辑家庭档案和 4 个成员 | 已实现 | `FamilyController`、`MemberController`、设置页、`scripts/acceptance-smoke.sh` 家庭与成员段 |
| 2 | journal 多条；`ai_allowed=false` 不进 AI；`memory_candidate_allowed=false` 不生成候选 | 已实现 | `JournalService` 归一化、`ContextAssemblerTest`、`JournalServiceUnitTest`、`FamilyCoachServiceUnitTest` 越权候选丢弃、smoke 脚本 |
| 3 | AI 总结页手动生成，五状态机正确 | 已实现，页面已做非 Docker 抽查 | `AiSummaryPanel` 状态机；浏览器抽查过 empty/ready/URL 日期流 |
| 4 | 总结含 1 条明日行动、记忆候选、风险提醒 | 已实现 | `DailySummaryOutput`、`FamilyCoachService.normalize`、`FamilyCoachServiceUnitTest` |
| 5 | 新增 journal 后 stale；重新生成保留已处理候选和反馈 | 已实现 | `JournalStalePropagationTest`、`FamilyCoachServiceTest`、smoke 脚本 |
| 6 | 记忆候选确认/拒绝/编辑，sensitive 二次确认 | 已实现 | `MemoryServiceUnitTest`、`MemoryCandidateItem`、smoke 脚本 |
| 7 | 首页按家庭时区显示明日行动并保存反馈 | 已实现 | `SuggestionController` 时区逻辑、`SuggestionControllerTest`、`FeedbackControl`、smoke 脚本含反馈约束与总结删除保护 |
| 8 | 当月 Markdown 导出 | 已实现 | `ExportControllerTest`、`ExportController`、设置页、smoke 脚本 |
| 9 | 1280px + 375px 关键页面可用 | 已抽查今日/记录/总结 | Browser 抽查过 `/`、`/journal?date=2026-06-19`、`/summary?date=2026-06-19` |
| 10 | 后端测试护栏全绿 | 已通过 | 最近一次完整非 Docker 验证：`CI=true pnpm verify` 通过 |
| 11 | Docker compose 起 PostgreSQL + API + Web | 未验证 | 按用户要求跳过 Docker，留待手动验证 |

## 3. 已补强的关键护栏

- `ai_allowed=false` 时后端强制 `memoryCandidateAllowed=false`，前端同步禁用记忆候选开关。
- 模型若返回引用了非 memory-eligible journal 的 `memoryCandidates`，后端会丢弃该候选且不落库；单元测试覆盖回归。
- suggestion 反馈约束：`done/skipped` 必须带 `feedbackScore`；`pending` 不允许携带反馈分数或备注。
- `DELETE /summaries` 会阻止删除已有建议反馈或已处理候选的总结，避免破坏 P1 反馈/记忆闭环数据；smoke 脚本覆盖反馈保护路径。
- AI 调用失败或结构化解析失败时不写 summary / suggestion / candidate。
- `AI_CALL_FAILED` / `AI_PARSE_FAILED` 返回 `502` 且 `retryable=true`，供前端显示重试。
- prompt 模板提供 `v1` / `v2` 两版，默认指向 `v2`，可通过 `APP_AI_PROMPT_DAILY_SUMMARY_VERSION` 回滚；版本名会被规范化为 `v数字`，避免异常路径拼接。
- 首页最近记录对缺失 `tags` 的历史/异常数据做兜底，避免整页崩溃。
- 前端 DTO 将历史/异常响应中可能缺省的数组声明为可选，并在页面层归一化为空数组，避免单个坏响应拖垮工作台。
- 前端日期工具统一生成本地 `YYYY-MM-DD`，并校验 URL `date` 参数，避免非法日期触发无效 API 请求。
- pnpm 版本固定到 `11.7.0`，并显式允许 `sharp` build script，保证非交互验证可复现。

## 4. 手动验证命令

非 Docker 验证：

```bash
CI=true pnpm verify
```

本地 API + smoke：

```bash
cp .env.example .env
# 在 .env 中设置：
# FAMILYOS_AI_FAKE_RESPONSE_ENABLED=true

pnpm dev:api
pnpm acceptance:smoke
```

Docker 全栈：

```bash
pnpm compose:up
pnpm compose:down
```

## 5. 剩余风险

- Docker 全栈未在当前环境验证。
- 真实 DeepSeek 调用未自动化验证，P1 仍建议先用 Fake AI 做闭环 smoke，再用真实 key 手动校准 prompt。
- 视觉验收已覆盖关键页面和断点，但没有建立自动化 E2E；这符合 P1 设计稿中“不上 E2E”的策略。
