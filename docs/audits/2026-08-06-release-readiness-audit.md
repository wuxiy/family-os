# 发布就绪审计 — 2026-08-06

对照「发布级产品」标准对 FamilyOS 进行的全面审计。
范围：后端（`services/api`）、前端（`apps/web`）、基础设施/运维
（`infra`、根配置、脚本），以及产品/文档差距分析
（`docs/` 下的 Owner 文档、backlog、requirements、测试记录）。

方法：只读四轨评审（后端、前端、基础设施/运维、产品差距），
证据粒度精确到 文件:行号。审计期间验证过的构建：
`mvn -q -DskipTests compile` 通过；`pnpm typecheck` 和 `pnpm build` 通过。

> 2026-08-09 修复回填：本文保留 8 月 6 日的历史快照；高危前端依赖、时间线
> 复合游标、清单错误态以及 AI 调用的事务/可靠性问题已在
> `docs/logs/2026/2026-08-09.md` 中完成并重新验证。下文其余安全、运维和产品
> 差距仍然有效，不能因本次修复而视为全部发布 Gate 已通过。
>
> 2026-08-11 Gate 回填：Docker API/Web 健康、AI 网关运行时限流/用量记录与
> 真实 DeepSeek 冒烟均已通过；同时修复了生产 Spring 上下文可能选择测试用
> 直通构造器的问题。验证见 `docs/testing/2026/08-09-docker-deepseek-gates.md`。
> 本回填仍不改变下文其余发布阻断项的判断。

## 总体判断

当前形态：一个围绕「2 岁规则建立」主题深度构建的单用户育儿决策工作台。
工程纪律良好（35 个后端测试类、Testcontainers 集成测试、幂等设计、
人工确认的 AI 草稿回路）。但对照发布级标准，三个领域实际上仍是空白：
**安全基线、数据保护和运维能力**。此外，文档已宣称完成的四项 Gate 验证
仍然悬空。

发布叙事应是「育儿决策工作台 v1」，而不是「家庭操作系统 v1」——
六大愿景模块中有三个尚未实现。

---

## 1. 发布阻断项

### 1.1 安全基线

- **会话令牌是启动时生成的内存单例**
  （`services/api/.../auth/SessionToken.java:11-15`）。重启会让所有人登出；
  令牌泄露后无法吊销——登出只清除浏览器 cookie
  （`auth/AuthController.java:40-48`）。所有主体都被硬编码为
  `new User("owner", "", List.of())`（`shared/config/SecurityConfig.java:46-47`）；
  没有角色，也没有按成员的授权。
- **登录没有限流或锁定**（`auth/AuthController.java:29`），
  而默认密码是 `changeme`（`application.yml:21`、
  `infra/docker-compose.yml:30` 都回退到它）。缺少环境变量 =
  可被公开暴力破解的部署。
- **Cookie 缺少 `Secure`**（`AuthController.java:32-37`）；CSRF 被完全禁用
  （`SecurityConfig.java:30`），而认证是基于 cookie 的，仅依赖
  SameSite=Lax。
- **CORS 硬编码为 localhost**（`SecurityConfig.java:54`，且
  `allowCredentials=true`）——任何真实域名部署都会让前端失效。
- **前端 API base 在构建期内联**（`apps/web/lib/api-client.ts:3-4`；
  `apps/web/Dockerfile:20` 没有 ARG），因此在 compose 运行时注入的
  `NEXT_PUBLIC_API_BASE_URL`（`infra/docker-compose.yml:48`）无效。
  `api-client.ts:15-33` 中的 loopback 修复只覆盖本地开发。
- **HTTP 500 向客户端泄露内部异常信息**
  （`shared/web/GlobalExceptionHandler.java:44-48`）——SQL 错误和内部细节
  被暴露，且服务端没有任何日志记录。
- **AI 调用在数据库事务内执行，且无超时/重试**
  （`ai/FamilyCoachService.java:114-158`、`ChildService` 中多处；
  `ai/AiSummaryController.java:93` 甚至把注解打在 controller 上）。
  一个挂起的 DeepSeek 调用会占用池化连接数十秒，可能耗尽连接池。
  `application.yml` 中没有为 DeepSeek 客户端配置连接/读取超时或重试。

### 1.2 数据保护

- **零备份、零回滚**：`infra/postgres/` 里只有 `.gitkeep`——
  没有 pg_dump 脚本、计划、保留策略或恢复演练。Flyway V1–V12 是单向的。
  所有删除都是物理删除（例如
  `journal/JournalService.java:84-90`）；没有软删除或回收站。
  误删的儿童成长记录无法恢复。
- **`application-dev.yml:5` 设置了 `flyway.clean-disabled: false`**——
  连接到真实数据库的 dev profile 可以把它清空。
- **与项目自身承诺相比存在的隐私合规差距**：
  - 儿童姓名以明文发送给 DeepSeek
    （`ai/ContextAssembler.java:33-38`、`ChildService.java:1333,1494`），
    没有任何假名化处理。
  - 云端 AI 是**默认开启的 opt-out**（`FAMILYOS_AI_CLOUD_ALLOWED` 在
    `application.yml:28`、compose 第 35 行、`.env.example:10` 中默认
    `true`），没有运行时开关，也没有首次使用的同意记录。
  - 导出仅覆盖日志的月度 Markdown + 已确认的记忆
    （`memory/ExportController.java:34-56`）。成员、任务、清单、儿童
    共调节/决策/规则数据以及出行都不可导出。
  - 没有「删除全部家庭数据」能力；在
    `docs/design/app-overview.md:264` 中被推迟，但从未交付。

### 1.3 工程门槛

- **完全没有 CI/CD**：没有 `.github/workflows` 或等价物。172 个 Maven 测试、
  前端构建和冒烟脚本都没有门槛；没有版本策略
  （`pom.xml:16` 仍是 `0.1.0`）；没有镜像构建/推送流水线。
- **查询失败被静默渲染为空态**（前端系统性问题）：
  除 `/summary` 外没有任何页面读取 `useQuery` 的 `error`。当 API 宕机时，
  列表会渲染「暂无数据」，用户可能据此采取行动。
  证据：`apps/web/app/(app)/page.tsx:46-57,67-78`、
  `tasks/page.tsx:88-117` + `components/tasks/TaskSection.tsx:30-52`（没有
  isLoading/error props）、`memory/page.tsx:14`、
  `components/trips/FamilyTripsPanel.tsx:60-75`、
  `child/page.tsx:115-158`。只有 `components/summary/AiSummaryPanel.tsx:28-57`
  实现了空/加载中/失败/过期的状态拆分。
- **没有路由级错误边界**：`apps/web/app/` 下没有 `error.tsx`、
  `global-error.tsx`、`not-found.tsx` 或 `loading.tsx`。
- **前端测试为零，ESLint/Prettier 为零**（`apps/web/package.json:8`
  的 "lint" 只是 `tsc --noEmit`；`turbo.json` 没有 `test` 任务）。
- **Docker 全栈从未验证过**，且 compose 存在确定性缺陷：
  运行时注入的 `NEXT_PUBLIC_API_BASE_URL` 无效（构建期内联）；
  提交了明文弱密码（`POSTGRES_PASSWORD: familyos`，
  owner 密码默认 `changeme`）；没有重启策略，api/web 没有
  healthcheck，没有资源限制，没有日志轮转；两个 Dockerfile 都以
  root 运行且基础镜像标签浮动；compose 固定 `postgres:17-alpine`，
  而真实数据库是 PostgreSQL 18.4——两条版本路径都未被验证。
- **任何地方都没有 TLS 终止或反向代理**；compose 直接暴露 8080/3000
  （以及 5432）。

---

## 2. 高优先级

- **没有可观测性**：没有日志配置，没有结构化日志，没有指标
  注册表（actuator 只有 health），没有告警，没有错误追踪。
  **没有 AI 成本/token 核算**——grep `usage|token|cost` 只能找到
  认证 token；prompt 会组装 8000–12000 字符的家庭上下文
  （`ContextAssembler.java:14-16`），一个重试 bug 可能在无形中烧钱。
- **没有审计日志**：登录、建议确认、记忆确认、删除、导出都不留痕迹。
  相反，`FamilyCoachService.java:224` 却把记忆候选标题（儿童隐私）
  写进了日志——记错了该记的东西。
- **没有 API 限流**，尤其是每次调用都花真钱的 `/api/v1/ai/**`。
- **Flyway ↔ PostgreSQL 18 支持矩阵风险仍未解除**：Spring Boot 3.5.3
  管理的 Flyway 只测试到 PG17；真实数据库是 18.4，每次迁移都有告警
  （`docs/logs/2026/2026-07-29.md:57-59`）。`pom.xml` 中没有版本覆盖。
  文档反复说「发布前解决」。
- **时区不一致**：前端 `lib/date.ts:1-9` 用浏览器时区计算「今天」，
  而家庭时区是可配置项
  （`settings/page.tsx:141-143`）——跨设备时今天/逾期边界会分叉，
  而这正是该产品现在要服务的旅行场景。
- **首次使用旅程断裂**：未创建儿童成员时，`/child` 的核心按钮被静默禁用
  （`child/page.tsx:510`），没有任何引导。任何地方都没有 onboarding 流程。
- **登录页把服务端 500 报成「密码错误」**
  （`app/(auth)/login/page.tsx:69-74`）。
- **云端许可状态在查询失败时降级为「已允许」**
  （`components/ai-inbox/AiInbox.tsx:70` 在查询为 `undefined` 时渲染
  已允许状态），违背云端许可可见原则；
  `ChildDecisionSearchPanel.tsx:225` 才是正确的加载模式。
- **无障碍缺口**：按钮/标签页没有全局 `:focus-visible` 样式
  （`globals.css:152` 只处理了输入框）；图标按钮缺少 aria-label
  （`journal/page.tsx:153-163`、`child/page.tsx:1649-1651`）；儿童年龄
  硬编码为「2 岁」（`child/page.tsx:441`），而不是从
  `birthDate` 推导。

---

## 3. 中优先级

- 输入校验在 service 中手写（很彻底），但 Bean Validation
  只在 `auth/LoginRequest.java:5` 使用；controller 缺少 `@Valid`。
- 幂等是部分的：任务确认（`TaskService.java:126-131`
  的 sourceDraftKey）和 `ai_summaries` 唯一性做得好，但日志创建和
  记忆确认没有客户端幂等键。
- 前端表单校验：`dueTime` 在没有 `dueDate` 时可提交
  （`TaskEditor.tsx:125-146`）；家庭时区是自由文本，接受非法
  IANA 值（`settings/page.tsx:141-143`）；成员姓名没有长度上限。
- 中文 UI 中直接渲染英文枚举原文：敏感级别
  （`journal/page.tsx:173-175`、`FamilyMemoryList.tsx:135-136`、
  `AiSummaryPanel.tsx:366-368`）、任务状态（`child/page.tsx:1560`）——
  `components/tasks/task-copy.ts` 中已有标签辅助函数，但没有被复用。
- `next.config.ts` 中没有安全响应头 / CSP。
- Docker 镜像无法在运行时重新指向 API base（构建期内联）。
- 移动端「更多」菜单缺少 Esc/点击外部关闭和焦点管理
  （`components/shell/MobileTabBar.tsx:35-66`）。
- 深链（`?view=trips`、`?date=`）在 `useEffect` 中应用，导致首帧闪烁。
- `spring-boot-devtools` 是运行时依赖（`pom.xml:60-65`）。
- 单家庭假设被硬编码（`FamilyRepository.single()`）；
  对当前范围可接受，但 schema 没有防止出现第二行的约束。
- 文档漂移：`docs/architecture/system-baseline.md:1130-1191` 仍在描述
  被 ADR-0001 否决的 Redis/MinIO/pgvector DevOps 技术栈。

---

## 4. 产品差距

### 4.1 文档已宣称但悬空的验证债（最接近的工作）

1. P1.8 决策回放全业务流程在真实 PostgreSQL 基线上的验证
   （`docs/backlog/README.md:5-7`）。
2. 覆盖 P1.6A–P1.11 的 7 天自用证据（`docs/backlog/README.md:8-10`）。
3. Docker API/Web 镜像构建与容器健康 Gate
   （`docs/backlog/README.md:14-15`）。
4. **真实 DeepSeek 冒烟从未执行**——每次 Gate 都用 Fake AI 跑
   （`docs/plans/2026-07-22-p1-5f-product-completion-calibration.md:58-60`）。
   对一个 AI 原生产品来说，核心价值尚未被端到端确认。
5. P1.5F 14 天自校准从未运行；7 个 Testcontainers 用例因无 Docker 被跳过
   （`docs/logs/2026/2026-07-30.md:30-31`）。

### 4.2 愿景模块状态

| 愿景模块 | 状态 |
|---|---|
| 儿童成长档案（小小少年） | 最深；仅有 2 岁规则主题 + 情绪共调节 |
| 家庭第二大脑 | 核心回路可用 |
| 父母成长教练 | 部分；教练输出存在，但没有独立的父母成长界面 |
| 长辈陪伴（暖暖长辈） | 零实现 |
| 关系修复 | 零（仅日志上有一个冲突标签） |
| 家庭记忆与传承 | 最少：记忆列表 + 月度 Markdown 导出；没有时间线、周报/月报、年鉴、故事采集 |

### 4.3 承诺但未交付

- **家庭周报和家庭时间线**在 Phase 1 交付清单中
  （`docs/design/product-plan.md:964-971`，P0/P1 清单 `:694-713`）——
  没有实现，也没有路由。
- 六大 AI Agent 愿景 vs 现实中一个 `FamilyCoachService`（多 agent 是
  按 backlog 有意推迟的；可接受，但叙事必须一致）。
- P1.5 家庭 AI Copilot 的广度（事件、更丰富的清单、膳食计划、
  偏好、多对象自然语言操作）仍是未来方向。
- **提醒/通知在 product-plan 中被承诺，却在 backlog 中被明确排除**——
  这是一个发布前必须裁决的文档级冲突，而不仅仅是差距。

### 4.4 缺失的发布级能力

- 数据删除（仅单条记录；没有全量清除）和备份/恢复 UX。
- 带同意记录的运行时云端许可开关（当前由环境变量驱动，只读）。
- 全量数据导出（儿童数据、任务、清单、出行、成员）。
- Onboarding（首次运行的家庭/成员/AI key 设置）。
- 离线策略（PWA manifest 存在；没有 service worker，也没有文档决策）。
- 独立成员账号——仅当发布时预期妈妈/祖母使用时才是阻断项；
  如果发布仅限爸爸单用户使用则可接受。

### 4.5 有意推迟（依据 ADR-0001 / backlog —— 不是缺陷）

多 agent 编排、Redis、MinIO、pgvector/embeddings、原生移动端、
多家庭租户、协作与通知、外部消息接入、真实世界执行、
媒体采集（照片/语音/视频属于 P2）。

---

## 5. 建议的发布路径

先决定定位：私用单家庭 v1 vs 公开发布——差距大不相同。

1. **安全加固**：可吊销的服务端会话、登录限流、移除 `changeme`
   回退（使用默认值时启动失败）、环境变量驱动的 CORS 和 API base、
   500 信息净化、Secure cookie、从 dev profile 移除
   `flyway.clean-disabled: false`。
2. **数据保护**：计划任务 pg_dump + 恢复演练、软删除或回收站、
   全量导出/删除、带同意记录的云端 AI opt-in。
3. **可靠性**：把 AI 调用移出数据库事务，增加超时/重试/熔断、
   AI 成本核算；统一前端查询状态（推广 `AiSummaryPanel` 的
   deriveState 模式），增加路由级错误边界。
4. **关闭已宣称的 Gate**：Docker 全栈、真实 DeepSeek 冒烟、P1.8
   回放流程、7 天自用证据。
5. **工程门槛**：最小 CI（lint + Maven test + web build + 针对隔离
   数据库的冒烟）、ESLint、一个覆盖主回路的前端 e2e 冒烟、
   非 root 且固定 digest 并带 healthcheck 的 Dockerfile。

---

## 附录 — 做得好的地方（不要返工）

- AI 草稿一律要求人工确认，包括敏感记忆候选的二次确认
  （`components/memory/MemoryCandidateItem.tsx:110-122`）。
- 带回滚的乐观更新是正确的（`memory/page.tsx:26-40`、
  `page.tsx:86-106`）。
- 日志级 `ai_allowed` / `memory_candidate_allowed` 双重授权，
  并在验收冒烟脚本中有断言。
- `.env.example` 与 `application.yml` 占位符完全对齐；
  任何地方都没有硬编码密钥。
- 35 个后端测试类，基于 Testcontainers 的真实 PostgreSQL 集成；
  关键流程（建议确认、任务反馈、周回顾、决策回放、安全链路）均有覆盖。
- `scripts/acceptance-smoke.sh` 是高质量的手工 E2E 脚本（但会污染
  数据库，且不在任何门槛中运行）。
- 移动端 44px 触控目标、safe-area-inset、`prefers-reduced-motion`、
  无障碍的标签键盘逻辑；typecheck 和生产构建干净。

## 2026-08-09 追踪验证

- Docker Compose API/Web 镜像已成功构建；PostgreSQL、API、Web 容器均通过健康
  Gate，API `/actuator/health` 为 `UP`，Web 返回 HTTP 200。
- 本地浏览器已完成登录、`/journal` 入口和 `/settings` AI 状态检查，控制台无
  error/warn。
- 真实 DeepSeek 冒烟在 2026-08-11 已使用 `deepseek-v4-flash` 通过；隔离数据已
  自动清理，密钥未写入输出或仓库。
- AI 网关在容器运行时完成分钟限流复验，第一次调用成功、第二次调用被拒绝；
  `ai_usage` 日志同时覆盖 `success`、`rate_limited` 和真实调用的 token/成本估算。
