# FamilyOS Phase 1 MVP 闭环 — 设计稿

> 版本：v0.1
> 日期：2026-06-18
> 状态：已确认（2026-06-18），待用户复核后进入实现计划
> 范围：FamilyOS 的第一个可用闭环 —— 记录 → AI 总结 → 明日行动 → 记忆沉淀
> 上游文档：`docs/design/product-plan.md`、`docs/architecture/system-baseline.md`、`docs/design/app-overview.md`、`docs/plans/2026-06-19-p1-mvp-loop.md`

---

## 0. 设计目标与定位

验证一个最小问题：

> 这个系统能否让家庭每天用 3–5 分钟记录真实生活，并在第二天给出一个真的愿意执行的建议？

只要这个闭环成立，后续的孩子成长、老人陪伴、亲密关系、家庭记忆和家族传承才有数据基础与产品生命力。本设计稿只覆盖 P1，不做完整 FamilyOS。

P1 不是「做一个完整家庭操作系统」，而是「一个每日记录与 AI 明日建议工作台」。

---

## 1. 锁定的决策

来自本轮 brainstorming 的确认，是本设计稿的不可动摇前提：

1. **Phase 0 校准在产品内进行** —— 不单独做手动验证步骤；用真实家庭数据在产品里校准 prompt 和输出。
2. **DeepSeek 通过 Spring AI ChatClient 接入** —— P1 当前实现采用 JDK 21 + Spring Boot 3.5.3 + Spring AI DeepSeek starter 1.0.0；结构化输出（BeanOutputConverter）、prompt 模板外部化、带版本。Spring Boot 4.1 / Spring AI 2.x 作为后续升级目标保留。
3. **手动触发总结** —— 提交记录只入库，AI 总结由「AI 总结」页手动触发；无 `ai_tasks` 表、P1 不引入 Redis；重试 = 重新生成。
4. **按天聚合一条总结** —— `ai_summaries` 以 `(family_id, journal_date)` 为唯一键；当天新增 journal 后旧 summary 标记 stale，需重新生成。
5. **记忆只做候选确认** —— `family_memories` 为纯文本；pgvector / embedding / 记忆检索全部推迟到 Phase 1.5。
6. **AI 子系统为单一服务** —— 一个 `FamilyCoachService` 完成全闭环（读上下文 → 拼 prompt → 调 DeepSeek → 解析结构化输出 → 落库）；不做子 Agent 编排。
7. **prompt 版本用配置指向 latest** —— `app.ai.prompt.daily-summary.version=v2`，显式、可回滚。
8. **重新生成采用覆盖** —— P1 不保留 summary 历史版本；Phase 1.5 若需 prompt 演进对比再加历史表。
9. **recentJournals 窗口 7 天、字符截断** —— P1 不做精确 token 计数。
10. **P1 不上 OpenAPI → TS client 自动生成** —— 手动维护 `packages/types` DTO；接口稳定后再上生成管线。
11. **`POST /summaries` 同步返回完整 SummaryResult** —— 含 suggestion + candidates，AI 总结页一次请求渲染全部分区。
12. **建议反馈（score/note）先存库，是否接入 prompt 为可选项** —— P1 不强制喂回 prompt。

UI 决策（已写入 `docs/design/app-overview.md` §13）：

13. **P0/P1 五页工作台 = 安静工作台风格**；未来 dashboard 模块 = 温馨家庭风。dashboard 后置，温馨家庭风留待 dashboard 阶段，不改变 P1 安静基调。

---

## 2. 范围边界

### 2.1 P1 构建内容

- 五页工作台：今日家庭、记录今天、AI 总结、记忆候选、设置（IA 与视觉对齐 `docs/design/app-overview.md` §3/§5/§8/§10）。
- 闭环：记录 → 入库 →（手动触发）AI 总结 → 拆出明日行动 + 记忆候选 → 第二天反馈 → 沉淀。
- 后端模块（`docs/architecture/system-baseline.md` §8.3 modular monolith）：family / member / journal / ai（含 FamilyCoachService）/ memory。
- 数据层：PostgreSQL + Flyway。P1 不启用 pgvector。

### 2.2 P1 明确不做

为防范围蔓延，下列一律 P1 不做：

- 多 Agent 编排、子 Agent（MemoryExtractionService / RiskGuardService 等）。
- pgvector / embedding / 记忆检索与搜索页（Phase 1.5）。
- `ai_tasks` 表、Redis、异步任务管道（手动触发同步即可）。
- 多用户授权 / 多家庭空间（单 owner，最小鉴权）。
- 多媒体：音频 / 照片 / 视频、MinIO、语音转写、图片描述。
- 移动端原生 App（仅响应式 Web/PWA）。
- Obsidian 双向同步（仅 Markdown 导出）。
- 完整 dashboard、温馨家庭风视觉、周报 / 月报 / 年鉴。
- `memory_chunks`、`memory_embeddings`、`ai_conversations`、`ai_messages`、`files`、`reminders` 表。

---

## 3. 系统上下文与依赖

P1 构建于四个上游文档之上，本稿与它们的关系：

- `docs/design/product-plan.md` §10.2 P0 —— 忠实实现第 1（家庭档案）、2（每日日志）、3（AI 总结）、6（记忆提取）项；第 4（child-advice）、5（conflict-review）、7（weekly report）项折叠为 FamilyCoachService 的**输出**，不作为独立模块。
- `docs/design/app-overview.md` —— 5 页 IA、配色、字体、间距、组件清单照此实现；§9 Impeccable 策略作为页面验收依据；§13 五页工作台安静风确认。
- `docs/architecture/system-baseline.md` —— §8.3 modular-monolith 包结构、§6 Next.js 页面结构照此；§3.2 的「先 PostgreSQL，不引 Redis / MinIO」指导意见在此适用。
- `docs/plans/2026-06-19-p1-mvp-loop.md` —— §4.3 数据模型与 AI 输出 schema 为起点（本稿对 `tomorrowAction` 收紧为单条、`memoryCandidate` 补 `content` 字段）；§2.3 / §6 的 Phase 切分在此沿用。

技术栈（沿用 `docs/architecture/system-baseline.md` §23）：

```
Web: Next.js 16.x + React 19 + TypeScript + Tailwind 4 + 自定义轻量组件 + TanStack Query
Backend: Maven + JDK 21 + Spring Boot 3.5.3 + Spring AI DeepSeek starter 1.0.0 + Spring Web MVC + Spring Security（最小）+ Flyway
Data: PostgreSQL 17+
Infra: Docker Compose（P1 仅 postgres + api + web）
```

---

## 4. 数据模型

P1 共 7 张表，全部 PostgreSQL，Flyway 管理 schema。

### 4.1 约定

- ID：`BIGINT IDENTITY`。家庭规模本地应用足够；后续要支持多端同步时再迁 UUID，不阻塞 P1。
- 时间戳统一 `TIMESTAMPTZ`。
- 枚举用 `TEXT` + 应用层校验（P1 不引 DB 枚举类型，便于演进）。
- 数组（`involved_member_ids` / `tags`）用 PostgreSQL 原生数组类型，不做关联表。

### 4.2 表结构

**`families`** —— 单家庭 owner 模型

```
id, name, timezone, created_at, updated_at
```

**`family_members`** —— 爸爸 / 妈妈 / 孩子 / 奶奶

```
id, family_id, display_name, role, birth_date, notes, created_at, updated_at
role: father | mother | child | grandmother | other
```

**`daily_journals`** —— 一天可多条（早上一条育儿、晚上一条关系）

```
id, family_id, author_member_id, journal_date, content,
involved_member_ids BIGINT[], tags TEXT[], mood, has_conflict,
memorable_moment, tomorrow_attention,
sensitivity_level, ai_allowed, memory_candidate_allowed,
created_at, updated_at

mood: relaxed | tired | anxious | happy | angry | sad
sensitivity_level: normal | private | sensitive
tags 值域（应用层校验）: 育儿 | 伴侣 | 老人 | 冲突 | 记忆 | 健康 | 其他
不加 UNIQUE(family_id, journal_date) —— 一天多条，靠应用层不去重
约束：ai_allowed=false 时，后端必须把 memory_candidate_allowed 归一化为 false；前端同步禁用「允许进入记忆候选」开关，避免出现“不进 AI 但可进记忆”的矛盾状态。
```

**`ai_summaries`** —— 按天聚合一条（决策 #4）

```
id, family_id, journal_date,
summary_json JSONB,
model_provider, model_name, prompt_version,
stale BOOLEAN NOT NULL DEFAULT false,
created_at, updated_at

UNIQUE(family_id, journal_date)
summary_json 存完整 DailySummaryOutput 快照
stale: journal 插入/更新时若该日期已有 summary 则置 true；重新生成时重置 false
```

**`ai_suggestions`** —— 明日行动（1:1 关联 summary，独立表以承载反馈生命周期）

```
id, family_id, source_summary_id, for_date DATE,
title, reason, steps JSONB, suggested_words,
status, feedback_score SMALLINT, feedback_note,
created_at, updated_at

status: pending | done | skipped
for_date = source_summary.journal_date + 1
feedback_score: 1-5（建议有用度）
约束：status=done/skipped 时必须填写 feedback_score；status=pending 时不得填写 feedback_score/feedback_note。
首页查询: WHERE for_date = :familyLocalDate
```

**`memory_candidates`** —— 总结拆出的候选（来自 summary，不关联单条 journal）

```
id, family_id, source_summary_id, journal_date,
source_journal_ids BIGINT[],
title, content, reason, sensitivity_level,
status, created_at, updated_at

status: pending | confirmed | rejected
sensitivity_level: normal | private | sensitive
source_journal_ids: 候选引用的 journal id 集合；P1 主要用于权限校验和审计，Phase 1.5 可用于更精确的记忆检索溯源
```

**`family_memories`** —— 确认后的长期记忆，纯文本（决策 #5）

```
id, family_id, source_candidate_id,
title, content, tags TEXT[], occurred_date, sensitivity_level,
created_at, updated_at
```

### 4.3 排除的表（Phase 1.5+）

`memory_chunks`、`memory_embeddings`、`ai_conversations`、`ai_messages`、`ai_tasks`、`files`、`reminders`、独立 `tags` 关联表。

### 4.4 非显然决策

1. **`ai_suggestions` 独立成表而非折进 `ai_summaries.summary_json`** —— 它有独立生命周期（pending→done/skipped + feedback），会和不可变的 summary 分开演化。代价是多一张 1:1 表。
2. **`memory_candidates.source_summary_id` + `source_journal_ids`** —— 候选仍来自当天 summary，但必须保留引用到的 journal id 集合，用于校验 `memory_candidate_allowed`、审计和后续溯源。UI 的「来源日期」映射 `journal_date`。
3. **`involved_member_ids` / `tags` 用 PG 原生数组而非关联表** —— 单 owner、一天多条、无多对多检索需求，关联表是过度设计。Phase 1.5 若做记忆检索再独立讨论 chunk 结构。
4. **“今天”不能依赖数据库 `CURRENT_DATE`** —— 所有 today / for_date 查询由后端按 `families.timezone` 计算 `familyLocalDate` 后传参，避免 VPS / 数据库连接时区与家庭时区不一致。

---

## 5. AI 子系统

P1 只有一个服务：`FamilyCoachService`，完成完整闭环。

### 5.1 服务边界（单一职责）

```
services/api/.../ai/application/FamilyCoachService.java
  generateSummary(familyId, journalDate) : SummaryResult
    1. 读当天所有 daily_journals
    2. 读家庭档案 + 成员
    3. 读最近 7 天（不含今天）journals 做近况上下文
    4. 敏感过滤：剔除所有 ai_allowed=false 的 journal（硬门槛，与 sensitivity 无关）
    5. 拆分 summaryEligibleJournals / memoryEligibleJournals
    6. 渲染 prompt 模板
    7. Spring AI ChatClient 调 DeepSeek，BeanOutputConverter → DailySummaryOutput
    8. 单事务写 ai_summaries + ai_suggestions + memory_candidates
    9. 置 ai_summaries.stale = false
```

不做：子 Agent 编排、多轮 chat memory、RAG 检索、异步任务。

### 5.2 Prompt 管理

**存储与版本**：prompt 作为带版本的外部资源，支持热替换。

```
services/api/src/main/resources/prompts/
  daily-family-summary/
    v1.st
    v2.st
```

- 模板用 Spring AI `StringTemplate`（`.st`）或纯 `String.format`，变量：`{familyProfile}` `{summaryEligibleJournals}` `{memoryEligibleJournals}` `{recentJournals}` `{safetyBoundaries}` `{outputSchema}`。
- 版本号（`v2`）写入 `ai_summaries.prompt_version`，用于「重新生成时知道用的是哪版 prompt」。
- 版本指向用配置：`app.ai.prompt.daily-summary.version=v2`（决策 #7）。
- **热替换**：调用时从 classpath 读取；开发期 `spring-boot-devtools` 重启即生效，生产重启服务也接受。P1 不做文件监听热重载（YAGNI）。

**`safetyBoundaries` 常量块**（固定字符串，每版 prompt 注入）：

```
1. 不做医疗诊断 / 心理诊断 / 对错判断
2. 不鼓励控制、监视、操纵家庭成员
3. 儿童 / 老人 / 高压冲突：只提醒 + 建议专业求助，不下结论
4. high 风险只能建议关注或就医，不解释症状
5. 输出必须符合给定 JSON schema，不得加自然语言前言
```

### 5.3 结构化输出 schema

Spring AI `BeanOutputConverter` 绑定的 Java record，也是 prompt 里 `{outputSchema}` 注入的 JSON Schema 来源。对 `docs/plans/2026-06-19-p1-mvp-loop.md` §4.3 做了收紧：

```java
public record DailySummaryOutput(
    String summary,                          // 今天家庭整体状态
    List<String> positiveSignals,            // 值得肯定
    List<String> attentionPoints,            // 需要注意
    TomorrowAction tomorrowAction,           // 固定一条
    List<MemoryCandidate> memoryCandidates,  // 可空
    List<RiskFlag> riskFlags                 // 可空
) {
  record TomorrowAction(
      String title, String reason,
      List<String> steps, String suggestedWords
  ) {}
  record MemoryCandidate(
      String title, String content, String reason,
      String sensitivity                      // normal|private|sensitive
  ) {}
  record RiskFlag(
      String level, String message, String boundary
                                             // level: low|medium|high
  ) {}
}
```

与 `IMPLEMENTATION_PLAN` 的差异：

- `tomorrowAction` 不再是 list，固定一条（锁定「明日一个行动」语义，首页视觉中心）。
- `memoryCandidate.content` 新增（确认后写 `family_memories` 需要正文）。
- `riskFlag.boundary` 内容固定为「不诊断，只建议关注或专业求助」（prompt 强约束）。

### 5.4 上下文组装策略

P1 不做 RAG。上下文 = 家庭档案 + 当天记录 + 近况窗口。

```
拼装顺序（注入 system / user prompt）:
  1. safetyBoundaries          ← 固定
  2. outputSchema              ← 固定，由 BeanOutputConverter 生成
  3. familyProfile             ← family.name + 所有 member 的 role/display_name/notes
  4. summaryEligibleJournals   ← 当天 ai_allowed=true 的 journal，用于 summary / suggestion / riskFlags
                                 字段：id + content + tags + mood + involved_members + memorable_moment
                                 预算：总字符 ≤ 12000，超预算时保留最新记录并截断单条 content
  5. memoryEligibleJournals    ← 当天 ai_allowed=true 且 memory_candidate_allowed=true 的 journal
                                 字段同上，prompt 明确 memoryCandidates 只能引用这些 journal id
                                 预算：总字符 ≤ 8000，超预算时保留最新记录并截断单条 content
  6. recentJournals            ← 最近 7 天（不含今天）精简版：content 前 200 字 + tags + mood
                                 预算：总字符 ≤ 8000（约 2–3k token），超预算时按日期从远到近截断
```

**敏感过滤**（落 prompt 前）：

- `ai_allowed = false` 的 journal：完全剔除，不进上下文。
- `sensitivity_level = sensitive` 且 `ai_allowed = true`：保留，加标记 `[敏感]`，prompt 要求输出更克制。
- `memory_candidate_allowed = false`：可参与 summary / suggestion / riskFlags，但不得进入 `memoryEligibleJournals`。
- memoryCandidates 必须带 `sourceJournalIds`，后端落库前校验这些 id 均来自 `memoryEligibleJournals`；若模型引用了不允许记忆化的 journal，直接丢弃该候选并记录 warning。

**Token 预算**：P1 不做精确 token 计数，用字符数粗估。后端限制单条 `daily_journals.content` 最大 5000 字符，`memorable_moment` / `tomorrow_attention` 各 1000 字符；前端同步做输入长度提示。DeepSeek 上下文窗口足够，P1 不做更细 token 优化。

### 5.5 错误与重试

手动触发同步调用，后端约定 + 前端渲染：

| 场景 | 后端 | 前端 |
|---|---|---|
| 当天无 journal | 业务错误 `NO_JOURNALS_FOR_DATE` | AI 总结页空态：「今天还没有记录，先去记录」 |
| 当天 journal 全被敏感过滤剔除 | 业务错误 `NO_AI_ELIGIBLE_JOURNALS` | 「今天的记录都不允许 AI 分析」 |
| DeepSeek 超时 / 网络错 | 捕获，不写库，`AI_CALL_FAILED`（retryable） | 失败态 + 「重试」（重试 = 重新调同接口） |
| 结构化输出解析失败 | 捕获，原始响应进日志，`AI_PARSE_FAILED`（retryable） | 失败态 + 「重试」 |
| 成功 | 单事务写 3 张表，置 stale=false | 就绪态展示 |

**AI 失败不污染数据**：调用或解析失败时不写任何表，旧 summary 保持原样且不置 stale。事务边界 = 整个 `generateSummary` 方法。

**幂等与覆盖语义**：同一 `(family_id, journal_date)` 重新生成时，`ai_summaries` 原地更新并重置 `stale=false`；`ai_suggestions` 若仍为 `pending` 且无 `feedback_score/feedback_note` 则覆盖，否则保留旧反馈并新建一条 `pending` suggestion；`memory_candidates` 只替换旧的 `pending` 候选，`confirmed/rejected` 候选不删除，避免 `family_memories.source_candidate_id` 引用断裂。`ai_summaries` UNIQUE 约束 + 事务保证一天一条 summary。

---

## 6. 前端

### 6.1 约束

- Next.js 16 App Router + React 19 + TypeScript + Tailwind 4 + 自定义轻量组件 + TanStack Query。
- 数据获取全部走 Java API，不在 Next.js Server Actions 写业务逻辑。
- P1 不上 OpenAPI → TS client 自动生成（决策 #10），手动维护 `packages/types` DTO。
- 单 owner，鉴权最小：本地 token（httpOnly cookie）。
- 视觉系统、组件清单、文案原则、验收标准遵循 `docs/design/app-overview.md` §8 / §10 / §11 / §9.4。

### 6.2 五页交互

**① 今日家庭 `/`**

- 首屏第一焦点：`for_date = familyLocalDate` 的 `ai_suggestions`（明日行动）。`familyLocalDate` 由后端按 `families.timezone` 计算。没有则空态「今天还没有建议，去记录并生成总结」。
- 建议卡含 `title` / `reason` / `steps` / `suggestedWords` + 反馈控件（done/skipped + score + note）。
- 次级区：最近一条 journal、待确认 memory_candidates 计数（带跳转）、过去 7 天记录状态。
- 主按钮唯一：`记录今天` → `/journal`。
- 移动端：行动卡置顶，其余折叠。

**② 记录今天 `/journal`**

- 表单字段对齐 §4.2 `daily_journals`：主记录 textarea（首屏可见）、涉及成员（多选）、场景标签、情绪、是否冲突（toggle）、值得保存瞬间、明天注意、敏感等级（radio）、允许 AI 分析（toggle）、允许进记忆候选（toggle）。
- `journal_date` 默认今天，支持选日期补记。
- 提交 = `POST /journals`，成功后 toast「已记录」，不自动跳 AI 总结（决策 #3）。两个出口：`再记一条`（清空表单）/ `去生成今日总结`（跳 `/summary`）。

**③ AI 总结 `/summary`**

- 顶部日期选择，默认今天。
- 五状态机（对应 `docs/design/app-overview.md` §9.4 修复后的 AI 总结验收）：

| 状态 | 触发条件 | 主操作 |
|---|---|---|
| empty | 当天无 summary 且无 journal | 引导去记录 |
| ready | 有 summary 且 stale=false | 展示总结分区 |
| stale | 有 summary 但 stale=true | 主操作「重新生成」 |
| loading | 生成请求 in-flight | 骨架屏，禁用操作 |
| failed | 生成返回错误码 | 错误态 + 「重试」 |

- 就绪态分区：值得肯定 / 需要注意 / **明日一个行动（视觉中心）** / 建议话术（复制按钮）/ 风险提醒（克制样式）。底部生成信息：`model_name` + `prompt_version` + 时间。
- 主操作：`生成今日总结` → `POST /summaries`（同步，10–30s loading）。

**④ 记忆候选 `/memory`**

- 列表 pending 候选，每项：标题 / 来源日期 / reason / 敏感等级 / 三动作（确认保存 / 暂不保存 / 编辑）。
- `sensitive` 候选默认折叠 + 二次确认，落 `family_memories` 前提示。
- 确认 → `POST /memory-candidates/{id}/confirm`（candidate → memory）；拒绝 → `PATCH candidate status=rejected`；编辑 → `PATCH candidate title/content`。
- P1 不做已确认记忆列表/检索（决策 #5）。可选加轻量「已确认 N 条」计数。

**⑤ 设置 `/settings`**

- 家庭档案（family.name + members 增删改）、AI 设置（DeepSeek model、API key 状态、云模型许可开关）、数据设置（P1 只做 Markdown 导出；删除数据推迟到 P1.5+，需要备份/恢复策略和二次确认设计）。
- API key 不明文回显，只显示状态。云模型许可 = 全局开关，关闭时 FamilyCoachService 拒绝生成。

### 6.3 状态机与交互要点

- **stale 传播**：journal POST/PATCH 成功后，后端置同日 `ai_summaries.stale=true`。前端 AI 总结页用 TanStack Query 拿到的 `stale` 字段渲染状态，不做前端推断。
- **反馈闭环**：建议 done/skipped + score + note 写回 `ai_suggestions`，作为 prompt 的可选输入。P1 先只存不喂 prompt（决策 #12），校准期再决定是否接入。后端要求 done/skipped 必须带 score，pending 不允许携带 score/note，避免未执行建议污染反馈数据。
- **乐观更新边界**：记忆候选确认/拒绝、建议反馈用乐观更新；journal 提交、summary 生成不用。

### 6.4 API 契约

全部 REST，`/api/v1` 前缀，JSON。

```
# 家庭与成员
GET    /families/me
PUT    /families/me
GET    /members
POST   /members
PUT    /members/{id}
DELETE /members/{id}

# 记录
GET    /journals?date=YYYY-MM-DD          # 当天所有
GET    /journals?from=&to=                # 7 天状态用
POST   /journals                          # 含 journal_date，一天多条
PUT    /journals/{id}
DELETE /journals/{id}

# AI 总结（手动触发）
GET    /summaries?date=YYYY-MM-DD         # 返回 summary + stale + 关联 suggestion/candidates
POST   /summaries                         # body: {journal_date}，同步，返回完整 SummaryResult
DELETE /summaries?date=YYYY-MM-DD         # 可选，删除当天

# 建议
GET    /suggestions?for_date=YYYY-MM-DD   # 首页明日行动；默认可省略，由后端按 family.timezone 使用 familyLocalDate
PATCH  /suggestions/{id}                  # status / feedback_score / feedback_note

# 记忆
GET    /memory-candidates?status=pending
PATCH  /memory-candidates/{id}            # status / title / content
POST   /memory-candidates/{id}/confirm    # → 生成 family_memory，候选置 confirmed
GET    /memories                          # 轻量计数用，P1 不做检索
```

**`GET /summaries` 返回结构**（聚合，减少前端请求）：

```json
{
  "journalDate": "2026-06-18",
  "summary": { "summary": "...", "positiveSignals": [], ... } | null,
  "stale": false,
  "suggestion": { "id": 1, "title": "...", "status": "pending" } | null,
  "candidates": [ { "id": 2, "title": "...", "status": "pending", "sourceJournalIds": [10, 11] } ]
}
```

**`POST /summaries` 返回**：完整 `SummaryResult`（summary + suggestion + candidates），AI 总结页一次请求渲染全部分区（决策 #11）。

**统一错误响应**：

```json
{ "code": "AI_CALL_FAILED", "message": "...", "retryable": true }
```

`retryable` 让前端决定是否显示「重试」。

---

## 7. 错误处理（全局）

- **统一异常 → 错误码映射**：后端 `@RestControllerAdvice` 把业务异常映射成 `{code, message, retryable}`。`retryable` 由异常类型决定（网络/解析/超时 = true；业务校验如 `NO_JOURNALS` = false）。
- **AI 失败不污染数据**：见 §5.5。
- **前端 TanStack Query 错误处理**：`retryable=false` 只提示不提供重试；`retryable=true` 显示重试。loading 态失败回退到上一有效态（stale/ready），不卡在 loading。
- **空态与加载态**：所有列表页（journals / candidates / memories）用 `docs/design/app-overview.md` §10 的 `EmptyState` / `LoadingState` / `ErrorState` 组件。

---

## 8. 测试策略

P1 不追求高覆盖率，但 AI 闭环和敏感过滤必须有测试护栏（防回归 + 防隐私事故）。

### 8.1 后端分层

| 层 | 测试类型 | P1 必测 |
|---|---|---|
| prompt 渲染 + 上下文组装 | 单元测试（不调真实模型） | ✅ 验证敏感过滤剔除 `ai_allowed=false`、`memory_candidate_allowed=false` 不进 memoryEligibleJournals、today/recent 截断、模板变量正确填充 |
| `FamilyCoachService` 落库 | 单元测试，mock ChatClient 返回固定 JSON | ✅ 验证 summary+suggestion+candidates 单事务写入、stale 重置、覆盖语义、confirmed/rejected candidate 不被删除 |
| 结构化输出解析 | 单元测试，喂合法/非法 JSON | ✅ 合法 → record；非法 → 抛 `AI_PARSE_FAILED` |
| API 契约 | MockMvc / `@WebMvcTest` | ✅ 5 页核心端点 happy path + 错误码 |
| 日期计算 | 单元测试 | ✅ 按 `families.timezone` 计算 familyLocalDate，不依赖 DB `CURRENT_DATE` |
| Flyway migration | 启动即验证 | ✅ schema 能干净建表 |
| 真实 DeepSeek 调用 | 集成测试，`@Disabled` 或 profile 隔离 | ❌ P1 不强制，手动校准期用 |

### 8.2 前端

- 关键交互组件（DailyJournalForm 提交校验、AiSummaryPanel 五状态机、MemoryCandidateItem 三动作）写组件测试。
- P1 不上 E2E。校准期页面会频繁变，E2E 维护成本不值。

### 8.3 不测

视觉样式、自定义轻量组件基础样式、Tailwind/CSS 类。

---

## 9. P1 验收标准

对齐 `docs/plans/2026-06-19-p1-mvp-loop.md` §9，但更可测。

### 9.1 功能闭环（全部成立才算 P1 完成）

1. 能创建/编辑家庭档案和 4 个成员。
2. 能提交一条 journal，当天可多条，`ai_allowed=false` 的记录不进 AI 上下文，`memory_candidate_allowed=false` 的记录不生成记忆候选（有测试）。
3. AI 总结页点「生成今日总结」→ 10–30s 返回结构化结果，五状态机正确。
4. 总结含明日行动（1 条）+ 记忆候选（≥0 条）+ 风险提醒（可空）。
5. 当天新增 journal 后，AI 总结页正确显示 stale 态并支持重新生成；重新生成不删除 confirmed/rejected 候选，不丢已填写反馈。
6. 记忆候选能确认（→ family_memories）/ 拒绝 / 编辑，sensitive 候选有二次确认。
7. 首页按家庭时区显示 `for_date=familyLocalDate` 的明日行动，能标记 done/skipped + score + note。
8. 能导出当月 Markdown。

### 9.2 非功能

9. 桌面 1280px + 移动 375px 两断点关键页面（今日 / 记录 / 总结）可用，过 `docs/design/app-overview.md` §9.4 五页验收清单。
10. 后端测试护栏全绿（§8.1 表中标 ✅ 的）。
11. `docker compose up` 能起 PostgreSQL + API + Web，本地 owner 登录可用。

### 9.3 明确不算 P1 完成（防范围蔓延）

删除数据、记忆检索/搜索、多 Agent、pgvector、移动端原生、语音/图片、周报、多用户、完整 dashboard、温馨家庭风视觉。

---

## 10. 风险与回退

延续 `docs/architecture/system-baseline.md` §22 与 `docs/plans/2026-06-19-p1-mvp-loop.md` §3.2：

- **Spring Boot 4.1 / Spring AI 2.x 兼容性**：P1 已采用 JDK 21 + Spring Boot 3.5.3 + Spring AI DeepSeek starter 1.0.0 作为可运行实现栈；Spring Boot 4.1 / Spring AI 2.x 保留为后续升级目标。ModelGateway 抽象可在 P1 之后再加。
- **DeepSeek 输出不稳定**：强制结构化输出 + `safetyBoundaries` + 风险场景只提醒不诊断；校准期通过手动触发 + 重新生成迭代 prompt 版本。
- **Phase 0 未独立验证**：风险已由「产品内校准」吸收（决策 #1），prompt 可热替换（决策 #7）+ 重新生成（决策 #8）支撑快速迭代。
- **范围蔓延**：§2.2、§9.3 两处「明确不做」清单作为护栏。

---

## 11. 不在本稿范围（后续阶段）

明确推迟，避免 P1 设计被拉宽：

- **Phase 1.5**：pgvector 启用、`memory_chunks` / `memory_embeddings`、记忆检索与搜索页、上下文 RAG 增强。
- **Phase 2+**：多 Agent（Child / Elder / Relationship / Memory / Risk）、垂直模块、报告（周报/月报/年报）、多用户授权、多媒体、移动端原生、完整 dashboard（温馨家庭风）。

这些会各自走独立 spec → plan → 实现周期，不在本稿展开。
