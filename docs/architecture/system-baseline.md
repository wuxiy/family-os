# FamilyOS 技术架构设计

> 版本：v0.1  
> 日期：2026-06-18  
> 项目阶段：个人家庭自用 MVP → 可扩展家庭 AI 平台  
> 项目定位：AI 原生的家庭第二大脑与家族传承系统  
> 架构关键词：monorepo、Java 核心后端、Next.js Web/PWA、多端可扩展、Spring AI、Spring AI Alibaba、RAG、私有化、本地优先、高审美 UI

---

## 0. 当前实现基线（与本文冲突时以此为准）

本文描述的是长期架构方向；与当前实现冲突时，以实际代码和
`docs/context/project-context.md` 为准：

- 当前版本基线：JDK 21、Spring Boot 3.5.3、Spring AI 1.0.0
  （DeepSeek starter）。本文中的 JDK 25 / Spring Boot 4.1.x /
  Spring AI 2.x 为长期升级方向，升级前需显式的需求或 ADR。
- Owner Web 可选接入现有 Work-OS authentik，固定 `(issuer, subject)` 绑定原
  `owner` 后签发独立 Sa-Token 会话；不迁移家庭数据或 C 端身份，不按邮箱开户。
  原密码恢复保留，正式运行接入以 [运行说明](../operations/workstation-sso.md) 与验收记录为准。
- Redis、MinIO、pgvector、多 Agent 编排（Spring AI Alibaba）与
  C 端 Taro 小程序（ADR 0002，微信首个平台）已立项，Expo / React Native 原生移动端仍为长期方向，当前未引入；
  引入前需要显式的需求更新，不得以附带变更方式加入。

---

## 1. 架构目标

FamilyOS 的技术架构需要同时满足 5 个目标：

1. **先快后稳**  
   第一阶段服务自己的家庭，快速跑通“记录家庭 → AI 理解 → 生成建议 → 沉淀记忆”的闭环。

2. **长期可扩展**  
   后续可以从 Web/PWA 扩展到 iOS、Android、管理后台、老人端、孩子端。

3. **保护隐私**  
   FamilyOS 保存的是高度私密的家庭数据，需要本地优先、私有部署、可导出、可删除、可迁移。

4. **AI 原生**  
   AI 不是简单聊天框，而是家庭上下文、长期记忆、RAG 检索、多 Agent 协作、报告生成和风险守护的核心能力。

5. **高审美 UI**  
   产品不是企业后台，也不是普通 AI SaaS，而是温暖、安静、可信、有时间感和传承感的家庭第二大脑。

---

## 2. 核心技术决策摘要

| 领域 | 决策 | 说明 |
|---|---|---|
| 仓库组织 | monorepo | 前端、后端、文档、prompt、共享类型、设计系统统一管理 |
| Web 端 | Next.js + React + TypeScript | 第一阶段主入口，承担 Web/PWA 家庭工作台 |
| 多端 App | C 端采用 Taro 4 + React（ADR 0002） | 首个平台为微信小程序；不把 Next.js 直接“迁移”为 App，而是通过共享 API、类型、设计规范实现平滑扩展 |
| 后端 | Java + Spring Boot | 你擅长 Java，核心业务、权限、家庭数据和 AI 编排都放在后端 |
| Java 构建与包管理 | Maven | 本地环境与开发习惯优先，`services/api/pom.xml` 是后端构建 module 的唯一外部 interface |
| Java 版本 | JDK 25 LTS | 当前最新 LTS，适合作为主线运行时 |
| Spring Boot | Spring Boot 4.1.x | 使用当前 Spring Boot 4 主线 |
| AI 基础框架 | Spring AI 2.x | 模型调用、RAG、Tool Calling、Chat Memory、结构化输出 |
| Agent 框架 | Spring AI Alibaba 优先 | Java/Spring 主线内完成 Agentic、Workflow、Multi-agent 能力 |
| AgentScope | 后期实验/可选 | 不作为第一阶段主框架，可作为复杂 Agent Runtime 或 AgentScope-Java 方向预研 |
| 数据库 | PostgreSQL | 家庭结构化数据主库 |
| 向量检索 | pgvector | 第一阶段与 PostgreSQL 共库存储向量，降低复杂度 |
| 文件存储 | MinIO / S3 | 照片、语音、视频、家庭年鉴导出 |
| 缓存/队列 | Redis | 异步 AI 任务、限流、缓存、任务状态 |
| 部署 | Docker Compose | 第一阶段适合 Mac mini、NAS、VPS、家用服务器 |
| UI 设计 | Tailwind CSS + shadcn/ui + Impeccable | shadcn/ui 做基础组件，Impeccable 做 AI 辅助审美校准 |

---

## 3. 总体架构

```text
┌─────────────────────────────────────────────────────────┐
│                      FamilyOS                           │
│        家庭第二大脑 + AI 家庭教练 + 家族传承系统          │
└─────────────────────────────────────────────────────────┘

                       ┌────────────────────┐
                       │ apps/web            │
                       │ Next.js / PWA       │
                       │ （Owner 端）         │
                       └─────────┬──────────┘
                                 │
                       ┌─────────▼──────────┐
                       │ apps/miniapp        │
                       │ Taro 4 微信小程序   │
                       │ （C 端，ADR 0002）   │
                       └─────────┬──────────┘
                                 │
                          Shared API Client
                                 │
                                 ▼
┌────────────────────────────────────────────────────────────────┐
│                    services/api                                │
│              Java + Spring Boot 核心后端                       │
│                                                                │
│  Family / Member / Journal / Child / Elder / Relationship      │
│  Memory / Report / File / Auth / Reminder                      │
│                                                                │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │                    AI Layer                              │  │
│  │  Spring AI                                                │  │
│  │  Spring AI Alibaba Agent Framework                        │  │
│  │  RAG / Tool Calling / Chat Memory / Agents / Reports      │  │
│  └──────────────────────────────────────────────────────────┘  │
└───────────────────────┬────────────────────────────────────────┘
                        │
        ┌───────────────┼────────────────┬────────────────┐
        ▼               ▼                ▼                ▼
   PostgreSQL        pgvector          Redis             MinIO
   家庭业务数据       家庭记忆检索       AI任务/缓存        图片/语音/视频
```

---

## 4. Monorepo 结构

建议仓库名：

```text
family-os
```

推荐目录结构：

```text
family-os
├── apps
│   ├── web
│   │   ├── app
│   │   ├── components
│   │   ├── lib
│   │   ├── styles
│   │   └── package.json
│   │
│   └── miniapp                     # C 端微信小程序（Taro 4 + React，ADR 0002）
│       ├── src/pages
│       ├── src/lib
│       ├── src/platform            # Taro 平台适配器（微信能力唯一入口）
│       └── package.json
│
├── services
│   └── api
│       ├── src/main/java/com/familyos
│       ├── src/main/resources
│       ├── pom.xml
│       └── Dockerfile
│
├── packages
│   ├── types                      # 前端/移动端共享 DTO 类型
│   ├── api-client                 # Web/App 共用 API SDK
│   ├── prompts                    # Prompt 模板
│   ├── schemas                    # 表单和接口校验 Schema
│   ├── ui                         # 可复用 UI 组件
│   ├── design-tokens              # 颜色、字体、间距、动效规范
│   └── config                     # eslint/tsconfig/prettier 等
│
├── docs
│   ├── index.md
│   ├── context
│   ├── input
│   ├── requirements
│   ├── design
│   ├── architecture
│   ├── plans
│   ├── testing
│   └── logs
│
├── prompts
│   ├── family-coach.md
│   ├── child-growth-coach.md
│   ├── elder-care-coach.md
│   ├── relationship-coach.md
│   ├── memory-curator.md
│   └── risk-guard.md
│
├── vault
│   ├── family-profile.md
│   ├── daily-journal.md
│   ├── child-growth.md
│   ├── elder-care.md
│   ├── relationship.md
│   └── family-memory.md
│
├── infra
│   ├── docker-compose.yml
│   ├── postgres
│   ├── minio
│   ├── redis
│   └── nginx
│
├── AGENTS.md                      # Agent 入口与文档路由
├── package.json
├── pnpm-workspace.yaml
├── turbo.json
└── README.md
```

---

## 5. 多端策略：Web Owner 端 + Taro C 端

> 2026-08-21 起本节方向由 `docs/adr/0002-c-end-taro-wechat-adapter.md`
> 替换：C 端不再采用 Expo / React Native，首个平台为微信小程序，
> 客户端使用 Taro 4 + React + TypeScript（`apps/miniapp`），微信服务端
> 能力仅通过 WxJava 接入 `com.familyos.wechat` 适配层。账号模型为平台
> 中立身份（`member_accounts` + `account_identities`），微信只是第一个
> 适配器。以下为更新后的策略原文。

### 5.1 结论

Next.js 适合作为 FamilyOS 第一阶段的 Web/PWA Owner 主入口，但不应该被理解为“以后可以直接迁移成原生 App”。

正确策略是：

```text
Next.js Web/PWA 先跑通（Owner 端）
        ↓
抽出共享类型、API Client、Schema、Prompt、设计规范
        ↓
新增 Taro C 端（微信小程序首个平台，可扩展 H5 等）
        ↓
Web 和 C 端共用后端、协议、类型、设计语言和 AI 能力
```

### 5.2 可以复用的部分

```text
packages/types
packages/api-client（按端各有一层薄封装）
packages/schemas
packages/prompts
packages/design-tokens
部分无 DOM 依赖的业务 hooks
部分纯展示逻辑
```

### 5.3 不适合复用的部分

```text
Next.js App Router 页面
React Server Components
Next.js Server Actions
Web DOM 组件
依赖浏览器 API 的 UI
Next.js middleware
```

### 5.4 架构原则

核心原则：

> Next.js 与 Taro 都是体验层，不是业务中枢；Java API 才是 FamilyOS 的业务中枢。

因此：

- 家庭成员、日志、记忆、报告、权限、AI 编排全部由 Java 后端承载；
- Next.js 负责 Web Owner 端的体验；
- Taro 负责 C 端小程序体验，平台能力只出现在适配层（`src/platform/`、`com.familyos.wechat`）；
- Web 和 C 端共用 API 协议与数据模型；
- 避免把核心业务逻辑写在 Next.js Server Actions 中。

---

## 6. 前端架构

### 6.1 技术栈

```text
Next.js 16.x
React 19.x
TypeScript
Tailwind CSS 4.x
shadcn/ui
TanStack Query
Zod / Valibot
Framer Motion / Motion
Impeccable
```

说明：

- Next.js 用于 Web/PWA；
- React 作为 UI 基础；
- TypeScript 作为前端主语言；
- Tailwind CSS + shadcn/ui 用于快速构建可控组件；
- Impeccable 用作 AI 辅助 UI 审美校准；
- TanStack Query 负责前端服务端状态管理；
- Zod/Valibot 负责表单校验和类型边界；
- Motion 用于少量克制的动效。

### 6.2 Web 页面结构

```text
apps/web/app
├── page.tsx                    # 今日家庭
├── journal                     # 每日记录
├── child                       # 小小少年
├── elder                       # 暖暖长辈
├── relationship                # 伴侣关系
├── memory                      # 家庭记忆
├── coach                       # AI 家庭教练
├── reports                     # 周报/月报/年报
└── settings                    # 设置
```

### 6.3 前端设计原则

FamilyOS 的 UI 气质：

```text
温暖
安静
克制
可信
有家庭记忆感
有时间感
有传承感
```

反向约束：

```text
不要企业后台感
不要普通 AI SaaS 紫蓝渐变
不要满屏 dashboard 卡片
不要医疗软件冷感
不要儿童化卡通
不要玻璃拟态堆叠
不要为了炫技做过度动画
```

第一阶段优先打磨 5 个页面：

1. 今日家庭；
2. 每日记录；
3. 家庭记忆时间线；
4. AI 家庭教练；
5. 家庭周报。

---

## 7. 移动端架构

> 2026-08-24 更新：C 端移动入口已经由 Taro 微信小程序（`apps/miniapp`，
> ADR 0002）承担，不再走 Expo/React Native 路线。本节描述的
> Phase 5 独立原生 App 是**长期可选项，不是 C 端小程序的替代路线**；
> 是否立项需要新的显式需求与 ADR。

### 7.1 何时做移动端

第一阶段不建议直接做独立原生移动端。

建议顺序：

```text
Phase 1：Next.js Web/PWA
Phase 2：Web 适配移动端浏览器
Phase 3：PWA 安装体验
Phase 4：验证家庭成员持续使用（已由 Taro 微信小程序承接 C 端）
Phase 5（可选）：独立原生 App（Expo / React Native；非 C 端替代，见 ADR 0002）
```

### 7.2 独立原生端技术栈（长期可选，与 C 端小程序无关）

```text
Expo
React Native
TypeScript
Expo Router
NativeWind / Tamagui 二选一
packages/api-client
packages/types
packages/design-tokens
```

### 7.3 移动端优先场景

移动端不是简单复刻 Web，而是优先解决：

- 语音记录；
- 照片上传；
- 快速记录孩子瞬间；
- 老人故事采集；
- 家庭提醒；
- AI 对话；
- 睡前 3 分钟记录。

---

## 8. 后端架构

### 8.1 技术栈

```text
JDK 25 LTS
Maven
Spring Boot 4.1.x
Spring Framework 7.x
Spring AI 2.x
Spring AI Alibaba
Spring Security
Spring Data JDBC / jOOQ / JPA
Flyway
PostgreSQL
pgvector
Redis
MinIO
OpenAPI
```

### 8.2 为什么后端使用 Java + Spring Boot

FamilyOS 的核心能力不是页面，而是：

- 家庭数据建模；
- 长期隐私数据存储；
- 权限控制；
- 家庭记忆检索；
- AI Agent 编排；
- 报告生成；
- 文件管理；
- 本地部署；
- 后续多端复用。

这些能力适合放在稳定后端。

你本身是 Java 后端程序员，因此 Java + Spring Boot 是 FamilyOS 最稳的主线。

### 8.3 模块化单体，而非微服务

第一阶段不要使用微服务。

推荐采用：

```text
Modular Monolith
```

内部模块清晰，部署上仍然是一个 Java API 服务。

```text
services/api/src/main/java/com/familyos
├── family              # 家庭空间
├── member              # 家庭成员
├── journal             # 每日日志
├── child               # 孩子成长
├── elder               # 老人陪伴
├── relationship        # 伴侣关系
├── memory              # 家庭记忆
├── report              # 周报/月报/年报
├── ai                  # AI 基础能力
├── agents              # 家庭 Agent
├── rag                 # 检索增强生成
├── file                # 文件、图片、语音、视频
├── auth                # 认证授权
├── reminder            # 提醒
└── shared              # 公共模块
```

### 8.4 分层结构

每个业务模块建议采用：

```text
module
├── interfaces          # Controller / Request / Response
├── application         # UseCase / Application Service
├── domain              # Entity / Value Object / Domain Service
├── infrastructure      # Repository / External Client / Persistence
└── config
```

示例：

```text
journal
├── interfaces
│   └── JournalController.java
├── application
│   └── CreateDailyJournalUseCase.java
├── domain
│   ├── DailyJournal.java
│   └── JournalType.java
└── infrastructure
    ├── JournalRepository.java
    └── JournalMapper.java
```

---

## 9. Java 与 Spring 版本策略

### 9.1 推荐主线

```text
Java：JDK 25 LTS
Spring Boot：4.1.x
Spring AI：2.x
```

原因：

- JDK 25 是当前最新 LTS，适合作为长期主线；
- Spring Boot 4.1.x 是当前 Spring Boot 4 主线；
- Spring AI 2.x 已进入 GA，可作为 FamilyOS 的 AI 应用基础；
- Spring Boot 4 与 Spring Framework 7 对未来几年的 Spring 生态更有代表性。

### 9.2 是否使用 JDK 26

JDK 26 已经 GA，但它不是 LTS。FamilyOS 是长期家庭系统，建议：

```text
主线：JDK 25 LTS
实验：JDK 26
```

除非某个依赖、性能或语言特性明确需要 JDK 26，否则不建议主线使用非 LTS。

### 9.3 风险点

Spring Boot 4.x 生态比 3.5.x 更新，以下依赖需要确认兼容：

```text
MyBatis Plus
OpenAPI/Swagger
Spring Security 配置
第三方 Starter
对象存储 SDK
国产模型 SDK
监控组件
```

如果某个关键依赖暂时不兼容 Spring Boot 4，可以选择：

```text
Plan A：坚持 Spring Boot 4，换兼容库
Plan B：MVP 暂时使用 Spring Boot 3.5.x，保留升级路线
```

但当前架构主线仍建议以 Spring Boot 4 为目标。

---

## 10. API 设计

### 10.1 API 风格

第一阶段使用 REST API。

不建议第一版使用 GraphQL，原因：

- 领域模型还在快速变化；
- REST 更简单；
- Java 后端开发更直接；
- 前端调用清晰；
- 易于生成 OpenAPI 文档。

### 10.2 API 规范

```text
/api/v1/families
/api/v1/members
/api/v1/journals
/api/v1/children
/api/v1/elders
/api/v1/relationships
/api/v1/memories
/api/v1/reports
/api/v1/ai/chat
/api/v1/ai/tasks
/api/v1/files
```

### 10.3 共享类型

前端不直接手写散乱类型。

建议：

```text
Java OpenAPI
      ↓
生成 OpenAPI JSON
      ↓
packages/api-client 生成 TypeScript Client
      ↓
apps/web / apps/miniapp 共用
```

---

## 11. 数据架构

### 11.1 核心数据库

第一阶段使用：

```text
PostgreSQL + pgvector
```

原因：

- 结构化家庭数据和向量数据先放在同一数据库中；
- 简化部署；
- 简化备份；
- 减少多系统同步；
- 便于家庭私有化部署；
- 后续可平滑引入 Qdrant。

### 11.2 核心表设计

```text
families
family_members
daily_journals
child_records
elder_records
relationship_records
family_memories
memory_chunks
memory_embeddings
ai_conversations
ai_messages
ai_tasks
ai_suggestions
reports
files
tags
reminders
```

### 11.3 数据关系

```text
Family
├── Members
│   ├── Father
│   ├── Mother
│   ├── Child
│   └── Grandmother
│
├── Journals
│   ├── Daily Journal
│   ├── Child Record
│   ├── Elder Record
│   └── Relationship Record
│
├── Memories
│   ├── Text
│   ├── Photo
│   ├── Audio
│   └── Video
│
├── AI
│   ├── Conversations
│   ├── Suggestions
│   ├── Reports
│   └── Tasks
│
└── Knowledge Base
    ├── Documents
    ├── Chunks
    ├── Embeddings
    └── Tags
```

### 11.4 Markdown 与数据库关系

考虑到你使用 Obsidian，FamilyOS 应该兼容 Markdown，但不建议把 Markdown 作为唯一主存储。

推荐策略：

```text
PostgreSQL 作为主存储
Markdown 作为导入/导出格式
Obsidian Vault 作为可选同步目标
```

数据流：

```text
Web 记录
  ↓
保存到 PostgreSQL
  ↓
AI 分析和归档
  ↓
可导出 Markdown
  ↓
可同步到 Obsidian vault
```

---

## 12. AI 架构

### 12.1 总体原则

FamilyOS 的 AI 不应该只是聊天框，而应该是：

```text
家庭上下文理解
长期家庭记忆
每日建议
冲突复盘
育儿指导
老人陪伴
伴侣沟通
家族故事整理
风险守护
```

### 12.2 AI Layer 结构

```text
ai
├── ModelGateway
│   ├── OpenAI
│   ├── Claude
│   ├── Gemini
│   ├── DeepSeek
│   ├── GLM
│   ├── Qwen
│   └── Ollama / Local LLM
│
├── PromptManager
│   ├── daily-family-summary
│   ├── child-growth-advice
│   ├── conflict-review
│   ├── elder-care-advice
│   ├── relationship-repair
│   ├── memory-extract
│   └── risk-guard
│
├── RagService
│   ├── chunking
│   ├── embedding
│   ├── vector-search
│   ├── hybrid-search
│   └── context-compression
│
├── ToolRegistry
│   ├── getFamilyProfile
│   ├── searchMemories
│   ├── createReminder
│   ├── saveMemoryCandidate
│   ├── createJournalSummary
│   └── generateReport
│
├── MemoryService
│   ├── chat-memory
│   ├── family-memory
│   ├── agent-working-memory
│   └── long-term-memory
│
└── SafetyGuard
    ├── child-risk
    ├── elder-risk
    ├── relationship-risk
    ├── medical-disclaimer
    └── privacy-filter
```

### 12.3 AI 请求流程

```text
用户输入 / 每日记录
        ↓
识别场景
        ↓
读取家庭档案
        ↓
检索近期日志
        ↓
RAG 检索家庭记忆
        ↓
选择 Prompt 模板
        ↓
调用模型
        ↓
结构化输出
        ↓
保存建议 / 记忆候选 / 任务
        ↓
用户确认
```

当前 MVP 的模型调用由 `com.familyos.ai.AiModelGateway` 统一保护：远程调用
发生在写入边界之外，并设置 60 秒默认超时（可由环境变量覆盖）、进程级
并发/分钟限流和熔断；执行器不排队，超时但尚未真正结束的 Provider 调用仍占用
并发名额，避免连续超时突破实际并发上限。每次调用以
结构化日志记录操作、状态、耗时、估算输入/输出 token 与估算成本。真正的
后台异步队列仍属于后续阶段，不在本次 MVP 里引入 Redis。

---

## 13. Agent 框架选择

### 13.1 结论

第一阶段建议：

```text
MVP：Spring AI
Phase 2：Spring AI Alibaba Agent Framework
Experimental：AgentScope / AgentScope-Java
```

### 13.2 为什么第一阶段不用 AgentScope 主框架

AgentScope 是很强的 Agent 框架，但 FamilyOS 第一阶段最重要的不是复杂多 Agent 协作，而是：

- 保存家庭日志；
- 生成每日总结；
- 生成育儿建议；
- 复盘冲突；
- 提取家庭记忆；
- 生成周报；
- 做 RAG 检索。

这些能力用 Spring AI 就可以先跑通。

### 13.3 为什么选择 Spring AI 作为基础

Spring AI 更适合作为 Java/Spring 项目的 AI 基础层：

- 模型调用；
- Prompt 管理；
- 结构化输出；
- Tool Calling；
- Chat Memory；
- Vector Store；
- RAG；
- 多模型适配；
- 与 Spring Boot 应用天然集成。

### 13.4 为什么 Phase 2 引入 Spring AI Alibaba

Spring AI Alibaba 与 Java/Spring 主线更一致，适合后续做：

- Agentic Workflow；
- SequentialAgent；
- ParallelAgent；
- RoutingAgent；
- LoopAgent；
- Human-in-the-loop；
- 多 Agent 编排；
- 图式流程编排。

### 13.5 AgentScope 的定位

AgentScope 暂时不作为主框架。

保留为后期预研方向：

```text
复杂多 Agent 运行时
AgentScope-Java 实验
Sandbox 工具执行
多租户 Agent 服务
Agent 评测和可视化
与 Spring AI Alibaba 生态联动
```

### 13.6 自定义 Agent 抽象

为了避免被任何框架锁死，FamilyOS 内部应该定义自己的 Agent 接口：

```java
public interface FamilyAgent {
    AgentResult run(AgentContext context);
}
```

示例 Agent：

```text
agents
├── FamilyCoachAgent
├── ChildGrowthAgent
├── ElderCareAgent
├── RelationshipAgent
├── MemoryCuratorAgent
└── RiskGuardAgent
```

底层实现可以切换：

```text
第一版：Spring AI 自封装
第二版：Spring AI Alibaba Agent Framework
实验版：AgentScope / AgentScope-Java
```

---

## 14. RAG 与家庭记忆架构

### 14.1 家庭记忆类型

```text
家庭日志
孩子成长记录
老人陪伴记录
伴侣关系记录
冲突复盘
照片描述
语音转写
家庭故事
家族故事
家庭年报
```

### 14.2 RAG 数据流

```text
原始记录
  ↓
清洗与结构化
  ↓
AI 提取记忆候选
  ↓
用户确认
  ↓
生成 memory
  ↓
切分 chunk
  ↓
生成 embedding
  ↓
保存到 pgvector
  ↓
问答/总结/报告时检索
```

### 14.3 记忆保存原则

AI 不应该自动永久保存所有内容。

建议：

```text
普通日志：自动保存
长期记忆：AI 提取候选，用户确认后保存
敏感记忆：用户明确确认后保存
风险事件：加密保存，并限制访问
```

---

## 15. 隐私与安全架构

### 15.1 原则

```text
本地优先
私有部署优先
数据可导出
数据可删除
模型供应商可切换
敏感信息最小化发送
默认不用于模型训练
家庭成员权限隔离
高风险内容谨慎处理
```

### 15.2 部署策略

第一阶段：

```text
Mac mini / NAS / VPS
        ↓
Docker Compose
        ↓
PostgreSQL + Redis + MinIO + Java API + Next.js Web
```

未来：

```text
家庭私有云
├── Web
├── API
├── DB
├── Object Storage
├── Vector DB
├── Local LLM
└── Backup
```

### 15.3 权限模型

第一阶段可以简单：

```text
Owner：你自己
Parent：妈妈
Elder：奶奶，后期
Child：孩子，未来
```

后续扩展：

```text
家庭空间权限
成员档案权限
日志权限
记忆权限
敏感记录权限
导出权限
删除权限
AI 使用权限
```

### 15.4 风险处理

FamilyOS 不做医疗诊断、心理诊断、法律判断。

风险守护只做：

- 风险提醒；
- 建议联系专业人士；
- 建议线下就医；
- 建议家庭成员关注；
- 记录风险事件；
- 限制 AI 不当建议。

---

## 16. 文件与多媒体架构

### 16.1 存储内容

```text
照片
语音
视频
家庭年鉴 PDF
孩子成长书
奶奶故事集
导出的 Markdown
```

### 16.2 技术方案

```text
MinIO / S3 API
        ↓
文件元数据保存 PostgreSQL
        ↓
文件内容保存 Object Storage
        ↓
AI 可对语音转写和图片描述生成文本记忆
```

### 16.3 后续能力

```text
语音转文字
图片描述
家庭相册聚合
年度家庭影集
奶奶故事音频集
孩子成长书导出
```

---

## 17. 异步任务架构

### 17.1 为什么需要异步任务

AI 总结、Embedding、报告生成、文件处理都不应该阻塞用户请求。

### 17.2 第一阶段方案

```text
Spring Scheduler + Redis
```

任务类型：

```text
AI_DAILY_SUMMARY
AI_MEMORY_EXTRACT
AI_WEEKLY_REPORT
EMBEDDING_GENERATE
FILE_PROCESSING
AUDIO_TRANSCRIBE
PHOTO_DESCRIBE
```

### 17.3 后续方案

如果任务复杂度上升，可引入：

```text
Spring Batch
Temporal
MQ
独立 worker 服务
```

但第一阶段不需要过早复杂化。

---

## 18. UI 与设计系统架构

### 18.1 UI 工具链

```text
Tailwind CSS
shadcn/ui
Radix UI
Lucide Icons
Motion
Impeccable
```

### 18.2 Impeccable 定位

Impeccable 不替代设计系统。

它的定位是：

```text
AI UI 审美教练
AI 生成前端的质量校准器
PR 前设计审查工具
页面 polish 工具
```

推荐项目文件：

```text
docs/design/product-plan.md
docs/design/app-overview.md
```

其中：

```text
docs/design/product-plan.md：产品上下文
docs/design/app-overview.md：设计上下文和反向参考
```

### 18.3 FamilyOS 自定义组件

```text
FamilyCard
DailyFamilyPanel
MemoryTimeline
MemoryCard
JournalEntry
GrowthMomentCard
LegacyStoryCard
RelationshipRepairCard
ElderCompanionCard
AIAdviceCard
WeeklyReportCard
```

---

## 19. DevOps 与部署

### 19.1 本地开发

```text
pnpm install
pnpm dev
cd services/api && mvn spring-boot:run
docker compose up -d postgres redis minio
```

### 19.2 Docker Compose 服务

```yaml
services:
  postgres:
    image: pgvector/pgvector:pg17

  redis:
    image: redis:latest

  minio:
    image: minio/minio:latest

  api:
    build: ./services/api

  web:
    build: ./apps/web
```

### 19.3 环境变量

```text
DATABASE_URL
REDIS_URL
MINIO_ENDPOINT
MINIO_ACCESS_KEY
MINIO_SECRET_KEY
OPENAI_API_KEY
DEEPSEEK_API_KEY
GLM_API_KEY
QWEN_API_KEY
AI_PROVIDER
EMBEDDING_PROVIDER
```

### 19.4 部署形态

第一阶段：

```text
本机开发
Mac mini 私有部署
VPS 私有部署
```

后续：

```text
NAS 部署
Docker Compose 生产部署
Kubernetes，可选
Cloudflare Tunnel，可选
```

---

## 20. 开发路线图

### Phase 0：架构与脚手架

目标：

- 初始化 monorepo；
- 初始化 Next.js；
- 初始化 Spring Boot；
- 初始化 Docker Compose；
- 建立 docs 入口与设计上下文；
- 整理 Prompt 模板。

交付：

```text
family-os monorepo
apps/web
services/api
infra/docker-compose.yml
docs/architecture/system-baseline.md
```

### Phase 1：家庭日志 MVP

目标：

跑通第一条真实闭环。

```text
记录今天
  ↓
保存 journal
  ↓
AI 总结
  ↓
提取 memory candidate
  ↓
首页展示明日建议
```

交付：

- 家庭成员档案；
- 每日家庭日志；
- AI 今日总结；
- AI 明日建议；
- 家庭记忆候选；
- PostgreSQL 存储。

### Phase 2：小小少年模块

目标：

解决 2 岁孩子育儿问题。

交付：

- 2 岁成长阶段卡；
- 育儿问题问答；
- 情绪/睡眠/饮食记录；
- 育儿冲突复盘；
- 父母话术生成；
- 成长瞬间归档。

### Phase 3：伴侣关系模块

目标：

解决爸爸妈妈协同和亲密关系。

交付：

- 育儿分工记录；
- 伴侣状态记录；
- 冲突复盘；
- 感谢提醒；
- 家庭会议；
- 关系修复话术。

### Phase 4：暖暖长辈模块

目标：

解决奶奶陪伴和家族故事记录。

交付：

- 陪伴记录；
- 健康关注；
- 代际育儿沟通；
- 奶奶故事采集；
- 家族记忆整理。

### Phase 5：独立原生端和语音输入（长期可选）

> C 端移动入口已由 Taro 微信小程序承接（ADR 0002）；本阶段不是
> C 端的替代路线，是否立项需新的显式需求。

目标：

降低家庭记录门槛。

交付：

- 独立原生 App（Expo / React Native，可选）；
- 语音输入；
- 照片上传；
- 自动转写；
- 家庭提醒；
- 移动端家庭时间线。

---

## 21. 第一阶段开发任务拆分

### 21.1 初始化

```text
[ ] 创建 family-os 仓库
[ ] 初始化 pnpm workspace
[ ] 初始化 Turborepo
[ ] 初始化 apps/web
[ ] 初始化 services/api
[ ] 初始化 Docker Compose
[ ] 初始化 PostgreSQL / Redis / MinIO
```

### 21.2 后端

```text
[ ] 创建 Family 模块
[ ] 创建 Member 模块
[ ] 创建 Journal 模块
[ ] 创建 Memory 模块
[ ] 创建 AI 模块
[ ] 接入 Spring AI
[ ] 接入第一个 LLM Provider
[ ] 创建 AI Daily Summary API
[ ] 创建 Memory Candidate API
```

### 21.3 前端

```text
[ ] 创建首页：今日家庭
[ ] 创建每日记录页
[ ] 创建 AI 总结页
[ ] 创建家庭记忆页
[ ] 接入 API Client
[ ] 接入基础设计系统
[ ] 使用 Impeccable 打磨第一批页面
```

### 21.4 AI

```text
[ ] 编写 daily-family-summary prompt
[ ] 编写 memory-extract prompt
[ ] 编写 child-growth-advice prompt
[ ] 编写 conflict-review prompt
[ ] 实现结构化输出
[ ] 实现 prompt 版本管理
```

### 21.5 数据

```text
[ ] 设计 families 表
[ ] 设计 family_members 表
[ ] 设计 daily_journals 表
[ ] 设计 family_memories 表
[ ] 设计 memory_chunks 表
[ ] 设计 ai_tasks 表
[ ] 编写 Flyway migration
```

---

## 22. 关键风险与应对

### 22.1 技术栈过新

风险：

- Spring Boot 4 与部分第三方库兼容性不足；
- Spring AI 2.x 生态仍在快速演进。

应对：

- 依赖尽量选择官方或活跃项目；
- 减少第三方 Starter；
- 封装 AI Provider 接口；
- 保留降级到 Spring Boot 3.5.x 的可能性。

### 22.2 AI 建议不稳定

风险：

- AI 给出空泛建议；
- AI 过度自信；
- AI 误判家庭关系；
- AI 给出不适合儿童、老人、亲密关系的建议。

应对：

- 强制结构化输出；
- Prompt 中加入边界；
- 风险场景只提醒，不诊断；
- 关键记忆和建议需要用户确认；
- 建立 Prompt Eval。

### 22.3 家庭成员不愿记录

风险：

- 系统太重；
- 记录入口太复杂；
- 建议没有实际帮助。

应对：

- 每日记录控制在 3 分钟；
- 支持语音输入；
- 首页只给一个最重要行动；
- 先服务你自己，再邀请家人使用。

### 22.4 隐私风险

风险：

- 家庭数据过于敏感；
- AI 供应商处理隐私数据；
- 多家庭扩展后存在数据隔离风险。

应对：

- 私有部署优先；
- 数据可导出；
- 敏感内容过滤；
- 家庭空间隔离；
- 后续支持本地模型；
- 不将家庭数据用于模型训练。

---

## 23. 最终架构建议

FamilyOS 第一阶段最推荐的技术栈：

```text
Monorepo:
- pnpm workspace
- Turborepo

Web:
- Next.js 16.x
- React 19.x
- TypeScript
- Tailwind CSS 4.x
- shadcn/ui
- Impeccable

C 端小程序:
- Taro 4 + React + TypeScript（apps/miniapp，ADR 0002 已交付路线）

独立原生端（长期可选，非 C 端替代）:
- Expo / React Native，需新 ADR 立项

Backend:
- JDK 25 LTS
- Maven
- Spring Boot 4.1.x
- Spring AI 2.x
- Spring AI Alibaba，Phase 2 引入
- Spring Security
- Flyway

Database:
- PostgreSQL
- pgvector

Storage:
- MinIO

Cache / Task:
- Redis

Deployment:
- Docker Compose
```

核心架构口号：

> FamilyOS = 家庭知识库 + AI 家庭教练 + 家族记忆系统。

第一阶段核心闭环：

```text
记录家庭
  ↓
理解家庭
  ↓
给出建议
  ↓
沉淀记忆
  ↓
形成传承
```

---

## 24. 参考资料

以下资料用于本架构文档中的技术选型判断。具体版本在项目初始化时仍建议用官方命令再次确认。

- Spring Boot 官方项目页：https://spring.io/projects/spring-boot
- Spring Boot System Requirements：https://docs.spring.io/spring-boot/system-requirements.html
- Spring AI 官方项目页：https://spring.io/projects/spring-ai
- Spring AI 2.0.0 GA 公告：https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now
- Spring AI Alibaba GitHub：https://github.com/alibaba/spring-ai-alibaba
- AgentScope Java GitHub：https://github.com/agentscope-ai/agentscope-java
- AgentScope FAQ：https://docs.agentscope.io/others/faq
- Next.js 文档：https://nextjs.org/docs
- Next.js npm 包：https://www.npmjs.com/package/next
- React 文档：https://react.dev
- Expo 文档：https://docs.expo.dev
- Expo Router 文档：https://docs.expo.dev/router/introduction/
- JDK 25 OpenJDK：https://openjdk.org/projects/jdk/25/
- Oracle Java Downloads：https://www.oracle.com/asean/java/technologies/downloads/
- pnpm 文档：https://pnpm.io
- Turborepo 文档：https://turborepo.dev/docs
- pgvector GitHub：https://github.com/pgvector/pgvector
- Docker Compose 文档：https://docs.docker.com/compose/
- shadcn/ui 文档：https://ui.shadcn.com
- Impeccable：https://impeccable.style/
