# FamilyOS 产品与技术架构审核及实施方案

> 版本：v0.1  
> 日期：2026-06-18  
> 审核视角：产品经理 + 高级技术架构师  
> 结论：愿景成立，但第一阶段必须强力收敛为“每日记录 -> AI 总结 -> 明日行动 -> 记忆沉淀”的闭环。

---

## 1. 总体结论

FamilyOS 的产品方向有真实家庭场景、有长期价值，也具备 AI 原生产品的差异化潜力。当前方案最大的问题不是想得不够，而是想得太完整：孩子、老人、伴侣、家族传承、多 Agent、RAG、多媒体、移动端都很重要，但如果同时进入 MVP，会让项目在第一个可用闭环前消耗过多精力。

第一阶段的目标不应该是“做一个完整家庭操作系统”，而应该是验证一个更小的问题：

> 这个系统能否让家庭每天用 3 分钟记录真实生活，并在第二天给出一个真的愿意执行的建议？

只要这个闭环成立，后续的孩子成长、老人陪伴、亲密关系、家庭记忆和家族传承才有数据基础与产品生命力。

---

## 2. 产品方案审核

### 2.1 产品优势

1. **用户与场景真实**  
   初始家庭结构明确：爸爸、妈妈、2 岁孩子、奶奶。这个边界很好，因为它避免了早期面向泛用户做抽象产品。

2. **愿景有长期复利**  
   家庭日志、孩子成长、老人故事、亲密关系复盘、家族记忆，都是越记录越有价值的数据资产。

3. **AI 定位正确**  
   AI 被定义为教练和整理员，而不是家庭关系的替代者。这一点对于育儿、老人和亲密关系场景非常关键。

4. **已有 MVP 闭环雏形**  
   当前文档已经提出“记录 -> 总结 -> 建议 -> 执行 -> 继续记录 -> 形成记忆”的路径，这是正确主线。

### 2.2 产品风险

1. **P0 范围仍然过大**  
   当前 P0 同时包括家庭档案、每日日志、AI 总结、育儿建议、冲突复盘、记忆提取、周报。建议把“育儿建议、冲突复盘、周报”降级为日志总结的输出场景，不作为独立模块交付。

2. **核心用户动作还不够聚焦**  
   第一版只需要一个核心动作：记录今天。不要一开始就让用户在孩子、老人、伴侣、记忆、冲突多个入口之间选择。

3. **缺少建议有效性的反馈机制**  
   AI 建议是否有用，必须被记录。否则系统无法知道哪些建议被执行、哪些建议无效。

4. **家庭隐私与同意机制需要前置**  
   系统会记录妈妈、孩子、奶奶的状态和家庭冲突。即使是自用，也需要设置“敏感记录”“仅自己可见”“是否进入长期记忆”等机制。

5. **老人和伴侣模块不适合过早产品化**  
   这两个场景更敏感，早期应作为每日日志中的标签和 AI 分析视角存在，等记录稳定后再做独立模块。

### 2.3 修正后的 MVP 定义

第一版只做一个产品：

> 家庭每日记录与 AI 明日建议工作台。

P0 只包含 6 个能力：

1. 家庭档案：家庭成员、角色、孩子年龄、当前关注点。
2. 每日记录：一个统一表单，支持按成员和场景打标签。
3. AI 今日总结：总结家庭状态、重要事件、风险提醒。
4. AI 明日一个行动：只给一个最重要、最可执行的建议。
5. 记忆候选：AI 从日志中提取值得长期保存的内容，必须用户确认。
6. 执行反馈：第二天记录这个建议是否执行、是否有帮助。

P0 不做：

1. 独立老人端、孩子端、移动 App。
2. 多账号复杂权限。
3. 多 Agent 编排。
4. 图片、语音、视频处理。
5. 年鉴、月报、复杂家庭时间线。
6. 专门的伴侣关系模块和老人模块。

---

## 3. 技术架构审核

### 3.1 架构优势

1. **Java 后端作为业务中枢是正确选择**  
   家庭数据、权限、AI 编排、报告、文件、未来多端复用都应该在后端承载。Next.js 只做体验层，这个边界正确。

2. **模块化单体优于微服务**  
   第一阶段使用 modular monolith 很合理。业务边界可以清晰，但部署保持单服务。

3. **PostgreSQL + pgvector 适合作为初期数据底座**  
   家庭结构化数据和记忆向量共库存储，可以显著降低部署、备份和运维复杂度。

4. **Markdown 作为导入导出而非主存储是正确取舍**  
   PostgreSQL 做主数据，Markdown/Obsidian 做可读导出与长期备份，更适合长期维护。

5. **AI 框架先 Spring AI，后 Agent 框架**  
   第一阶段以 Spring AI 跑通模型调用、结构化输出、RAG 和工具调用，不急于引入复杂 Agent Runtime。

### 3.2 技术风险

1. **技术栈偏新，MVP 有兼容性风险**  
   Spring Boot 4.1、Spring Framework 7、Spring AI 2、Next.js 16 都是较新的主线。它们方向正确，但早期应该设置回退策略。

2. **MinIO 和 Redis 不应强制进入第一周**  
   P0 若不处理多媒体和复杂异步任务，可以先只用 PostgreSQL。Redis 可等 AI 任务异步化时引入，MinIO 等图片/语音进入时引入。

3. **RAG 不应第一天完整建设**  
   第一版可以先做“近期日志 + 家庭档案”的上下文拼装。等有 30 条以上真实日志，再引入 embedding 和 pgvector 检索。

4. **多 Agent 接口可以预留，但不要实现多个 Agent**  
   P0 只实现一个 `FamilyCoachService`。后续再拆 Child、Elder、Relationship、Memory、Risk。

5. **安全策略需要落到数据字段和流程**  
   不能只写原则。至少需要记录可见性、敏感等级、是否允许进入 AI 上下文、是否允许进入长期记忆。

### 3.3 推荐技术基线

P0 推荐基线：

```text
Monorepo:
- pnpm workspace
- Turborepo 可选，第一天可不引入复杂配置

Web:
- Next.js 16.x
- React 19.x
- TypeScript
- Tailwind CSS
- shadcn/ui

Backend:
- Java 25 LTS
- Spring Boot 4.1.x
- Spring AI 2.x
- Spring Web MVC
- Spring Security 最小配置
- Spring Data JDBC 或 jOOQ 二选一
- Flyway

Data:
- PostgreSQL 17+
- pgvector 从 Phase 1.5 开始启用

Infra:
- Docker Compose
- Redis Phase 2 引入
- MinIO Phase 3 引入
```

回退策略：

```text
如果 Spring Boot 4.1 关键依赖不兼容：
  回退到 Spring Boot 3.5.x + JDK 21/25

如果 Spring AI 2.x 与目标模型 Provider 不稳定：
  保留 ModelGateway 抽象，短期用官方 SDK 或 HTTP Client 直连

如果 Next.js 16 自托管或依赖有问题：
  回退到 Next.js 15 稳定线，但保留 App Router
```

---

## 4. 最小可执行信息架构

### 4.1 页面

P0 只做 5 个页面：

1. 今日家庭：展示今日重点、最近记录、明日行动、快速入口。
2. 记录今天：一个统一记录表单。
3. AI 总结：展示今日总结、明日行动、建议话术、风险提醒。
4. 记忆候选：确认哪些内容进入长期家庭记忆。
5. 设置：家庭档案、AI Provider、导出数据。

### 4.2 统一记录表单

每日记录字段：

```text
日期
记录者
今天发生了什么
涉及成员：爸爸 / 妈妈 / 孩子 / 奶奶
场景标签：育儿 / 伴侣 / 老人 / 冲突 / 记忆 / 健康 / 其他
情绪状态：轻松 / 疲惫 / 焦虑 / 开心 / 生气 / 难过
是否有冲突
值得保存的瞬间
明天需要注意什么
敏感等级：普通 / 私密 / 高敏感
是否允许 AI 分析
是否允许进入长期记忆候选
```

### 4.3 AI 输出结构

每日总结必须结构化：

```json
{
  "summary": "今天家庭整体状态",
  "positiveSignals": ["值得肯定的地方"],
  "attentionPoints": ["需要注意的地方"],
  "tomorrowAction": {
    "title": "明天最重要的一件事",
    "reason": "为什么是这件事",
    "steps": ["具体做法 1", "具体做法 2"],
    "suggestedWords": "可直接使用的话术"
  },
  "memoryCandidates": [
    {
      "title": "记忆标题",
      "reason": "为什么值得保存",
      "sensitivity": "normal|private|sensitive"
    }
  ],
  "riskFlags": [
    {
      "level": "low|medium|high",
      "message": "风险提醒",
      "boundary": "不诊断，只建议关注或寻求专业帮助"
    }
  ]
}
```

---

## 5. 核心数据模型

P0 表结构建议：

```text
families
- id
- name
- timezone
- created_at
- updated_at

family_members
- id
- family_id
- display_name
- role
- birth_date
- notes
- created_at
- updated_at

daily_journals
- id
- family_id
- author_member_id
- journal_date
- content
- involved_member_ids
- tags
- mood
- has_conflict
- memorable_moment
- tomorrow_attention
- sensitivity_level
- ai_allowed
- memory_candidate_allowed
- created_at
- updated_at

ai_summaries
- id
- family_id
- journal_id
- summary_json
- model_provider
- model_name
- prompt_version
- created_at

ai_suggestions
- id
- family_id
- source_summary_id
- title
- reason
- steps
- suggested_words
- status
- feedback_score
- feedback_note
- created_at
- updated_at

memory_candidates
- id
- family_id
- source_journal_id
- title
- content
- reason
- sensitivity_level
- status
- created_at
- updated_at

family_memories
- id
- family_id
- source_candidate_id
- title
- content
- tags
- occurred_date
- sensitivity_level
- created_at
- updated_at
```

Phase 1.5 再加：

```text
memory_chunks
memory_embeddings
ai_conversations
ai_messages
```

---

## 6. 分阶段实施路线

### Phase 0：手动验证，3 天

目标：不用写完整系统，先验证记录模板和 AI 输出是否真的有价值。

交付：

1. `vault/family-profile.md`
2. `vault/daily-journal-template.md`
3. `prompts/daily-family-summary.md`
4. 连续 3 天真实记录
5. 3 份 AI 总结样例

验收：

1. 每天记录不超过 5 分钟。
2. AI 每天能给出一个明确行动。
3. 至少 1 条建议第二天真的被执行。

### Phase 1：Web + API MVP，2 周

目标：跑通真实产品闭环。

交付：

1. Monorepo 初始化。
2. Next.js Web 首页、记录页、总结页。
3. Spring Boot API。
4. PostgreSQL + Flyway。
5. 家庭档案、每日日志、AI 总结、明日建议、记忆候选。
6. 基础导出 Markdown。

验收：

1. 可以创建家庭档案。
2. 可以提交每日记录。
3. 可以生成结构化 AI 总结。
4. 可以确认或拒绝记忆候选。
5. 第二天可以对建议做反馈。

### Phase 1.5：家庭记忆检索，1 周

目标：让 AI 能引用历史家庭记忆。

交付：

1. pgvector 启用。
2. 记忆 chunk 与 embedding。
3. 基于家庭档案、最近 7 天日志、长期记忆的上下文组装。
4. 简单记忆搜索页。

验收：

1. AI 总结能引用过去记录。
2. 搜索能找到历史家庭记忆。
3. 用户可以删除记忆和向量数据。

### Phase 2：孩子成长增强，2 周

目标：围绕 2 岁孩子做第一个垂直模块。

交付：

1. 孩子成长阶段卡。
2. 育儿问题问答。
3. 情绪、睡眠、饮食轻记录。
4. 育儿冲突复盘。
5. 父母话术生成。

验收：

1. 每周至少 3 条孩子记录。
2. AI 建议不空泛，能结合孩子近期表现。
3. 父母至少执行 2 次建议。

### Phase 3：伴侣与老人作为独立模块，2-3 周

前置条件：连续 4 周记录稳定。

交付：

1. 伴侣沟通复盘。
2. 老人陪伴记录。
3. 奶奶故事采集。
4. 家庭周报/月报。

验收：

1. 至少沉淀 5 条奶奶故事。
2. 每周至少 1 条关系或陪伴复盘。
3. 家庭报告能自然引用真实记录。

### Phase 4：移动端与多媒体，后置

前置条件：Web 端连续使用 6-8 周。

交付：

1. PWA 优化或 Expo App。
2. 语音输入。
3. 图片上传。
4. 语音转写和图片描述。
5. 家庭时间线增强。

---

## 7. 第一阶段开发任务清单

### 第 1-2 天：项目骨架

1. 初始化 pnpm workspace。
2. 初始化 `apps/web`。
3. 初始化 `services/api`。
4. 初始化 `infra/docker-compose.yml`，只包含 PostgreSQL。
5. 建立 `docs`、`prompts`、`vault` 目录。

### 第 3-4 天：后端核心

1. Family、Member、Journal 模块。
2. Flyway migration。
3. REST API。
4. 基础鉴权：单用户 owner token 或本地登录。
5. OpenAPI 输出。

### 第 5-6 天：前端核心

1. 今日家庭页。
2. 记录今天页。
3. AI 总结页。
4. 记忆候选页。
5. 设置页。
6. 使用 Impeccable 对 P0 页面做设计决策和审美验收。

### 第 7-8 天：AI 闭环

1. `ModelGateway` 抽象。
2. 第一个 AI Provider。
3. `daily-family-summary` prompt。
4. 结构化输出解析。
5. 总结、建议、记忆候选入库。

### 第 9-10 天：反馈与导出

1. 建议执行反馈。
2. 记忆候选确认/拒绝。
3. Markdown 导出。
4. 错误处理和空状态。
5. 本地部署说明。

---

## 8. AI 安全边界

必须写入系统提示词和产品文案：

1. 不做医疗诊断。
2. 不做心理诊断。
3. 不判断家庭成员“对错”。
4. 不鼓励控制、监视或操纵家庭成员。
5. 涉及儿童安全、老人健康、亲密关系高压冲突时，只做风险提醒和专业求助建议。
6. 高敏感记录默认不进入长期记忆，除非用户确认。

---

## 9. 成功指标

P0 成功指标：

1. 连续 14 天中至少记录 10 天。
2. 单次记录平均耗时小于 5 分钟。
3. AI 明日行动建议执行率大于 40%。
4. AI 建议有用评分平均不低于 3.5/5。
5. 每周至少确认 1 条长期家庭记忆。
6. 至少有 1 次真实冲突被复盘并降低后续摩擦。

失败信号：

1. 记录超过 5 分钟，用户开始抗拒。
2. AI 建议连续 3 天空泛。
3. 只记录孩子，不记录家庭整体状态。
4. 只做功能开发，没有真实家庭数据进入。
5. 因为多端、多 Agent、多媒体分散精力，迟迟没有日用闭环。

---

## 10. 待确认问题

已确认：

1. 第一版只给自己使用。
2. AI Provider 优先使用 DeepSeek。
3. 家庭数据允许发送到云模型。
4. UI 设计可以使用 Impeccable 做设计决策。

仍需确认：

5. 是否已有 Obsidian vault，希望 FamilyOS 与它双向同步，还是只做导出？
6. 第一阶段你更想优先解决育儿问题，还是先建立完整家庭日志习惯？
7. 前端设计是否采用 `DESIGN.md` 中的 5 页面工作台方案？

---

## 11. 推荐立即执行决策

1. 产品上：P0 只做“每日记录与明日建议”，其他全部降级为标签和 AI 输出视角。
2. 技术上：先 PostgreSQL，不引入 Redis 和 MinIO。
3. AI 上：先一个 Family Coach，不实现多 Agent。
4. 数据上：日志入库，长期记忆必须用户确认。
5. 安全上：每条记录都带敏感等级和 AI 使用许可。
6. 节奏上：先 3 天手动验证，再写系统。
