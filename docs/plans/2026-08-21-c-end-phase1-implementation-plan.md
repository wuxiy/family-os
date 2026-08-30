# C 端小程序第一期（核心闭环）实施计划

> 日期：2026-08-21
>
> 状态：整改完成，待外部条件验收（2026-08-24 审计 `docs/audits/2026-08-24-c-end-phase1-implementation-audit.md` 后按 CEND-AUD-001~009 整改并于同日复验通过，见 `docs/testing/2026/08-24-c-end-phase1-remediation-verification.md`；2026-08-26 UI 审计 CEND-UI-001~013 已全部关闭；剩余签收阻塞为正式网关域名/合法域名/可验收 AppID、微信开发者工具 W/V 验收与真实 code2session）
>
> 输入：`docs/design/c-end/v0.2` 设计归档（功能设计 v0.1 + UI v0.2 已确认）
>
> 验收清单：`docs/plans/2026-08-21-c-end-phase1-acceptance-checklist.md`

## 1. 审核结论摘要

`docs/design/c-end/v0.2` 可作为实施输入。技术边界（Taro + React + TypeScript、WxJava、平台适配层、渠道无关通知方向）与“Java API 是业务中枢”原则一致。第一期只解决认证、身份和日常核心闭环，不提前实现提醒与消息投递。

实施前必须同时解决以下断层：

1. 认证与权限：现有系统只有单 Owner Cookie 会话，没有成员登录、接口分级授权和记录归属校验。
2. 平台身份：微信是首个平台，但账号模型不能与 `openid` 硬耦合。
3. 安全基线：公开登录/加入接口、邀请码和假模式必须 fail-closed，不能因配置错误形成认证绕过。
4. 操作归因：日常记录及共享操作需要保留操作者，并为第二期通知提供与渠道无关的事实来源。
5. 契约差距：无 `GET /journals/{id}`；任务完成/跳过强制反馈分；计划页需要分别查询 `today` 和 `overdue`。

## 2. 已确认决策（2026-08-21）

1. 两期切分：第一期交付 C 端认证和核心闭环；提醒 CRUD、消息中心、订阅授权和渠道投递归第二期独立需求。
2. 权限边界：普通成员可查看第一期核心闭环中的全部家庭内容并参与共享操作，但不能获得 Owner 管理权限；成员接口采用“默认拒绝 + 明确白名单”。
3. Owner 边界：邀请码管理、家庭资料与成员管理、全局 AI 许可、完整导出和全量删除仅限现有 Web Owner 会话。Owner 的微信身份在小程序中也按普通成员处理。
4. 记录归属：普通成员只能修改、删除自己创建的日常记录；Owner 可管理全部记录。
5. 邀请语义：Owner 只能为指定的现有家庭成员签发一次性邀请码；不通过昵称认领或自动创建成员，不支持 `owner` 邀请。
6. 平台中立身份：核心账号与平台身份拆分，一个成员账号可绑定多个 C 端身份提供者；微信只是第一个适配器。
7. 假模式：默认关闭且仅允许 `local/test` 环境显式启用；真实模式缺少必要配置时启动失败，绝不自动降级。
8. 记录标题：不增加 `daily_journals.title`；列表标题由正文首个非空句派生。
9. 操作事件：第一期新增只追加的 `family_activity_events`，事务内记录操作者与共享操作；第一期不做通知投递，第二期再消费事件。
10. 成员可见性不按 `sensitivity_level` 分割；该字段继续影响 AI 上下文与导出。接口权限与内容敏感级别是两个独立概念。
11. 本计划是 backlog 冲突的显式需求更新；以 ADR 替换 `docs/architecture/system-baseline.md` §5 的 Expo/React Native 方向并同步 Owner 文档。
12. 不引入 Redis、MinIO、pgvector、多智能体编排或原生移动端；P1/P1.5 既有验收基线保持不变。

## 3. 第一期范围与非目标

第一期包含：

- 微信小程序登录、邀请加入、会话恢复和退出。
- 今日、快速记录、记录历史、记录详情、今日回顾、家庭计划、记忆候选、我的及设置二级页。
- Owner Web 设置页的邀请码管理。
- 平台中立账号身份、成员权限、记录归属校验和操作事件。

第一期不包含：

- 提醒编辑、消息中心、未读角标、订阅消息授权、定时调度及任何渠道投递。
- 在 C 端创建或管理家庭成员、修改全局 AI 许可、导出或删除全部数据。
- 多家庭切换、通过邀请码新增 Owner、通过昵称认领成员。

## 4. 里程碑 M1：文档与决策落地

- 新建 `docs/adr/0002-c-end-taro-wechat-adapter.md`：记录 Taro/WxJava、平台中立身份、显式假模式、成员授权和渠道无关事件决策。
- 新建 `docs/requirements/2026-08-21-c-end-phase1-core-loop.md`：记录第一期范围、权限矩阵、API 契约、事件目录和验收标准。
- 更新 Owner 文档：`docs/architecture/system-baseline.md` §5、`docs/design/app-overview.md` §17、`docs/backlog/README.md`、`docs/context/project-context.md`、`docs/context/codebase-map.md`、`docs/index.md`。
- 追加 `docs/logs/2026/2026-08-21.md` 决策记录。

M1 完成并确认后再进入数据库迁移和代码实现。

## 5. 里程碑 M2：后端认证、身份与授权（services/api）

### 5.1 Flyway V15

新增以下表，不修改既有业务表的语义：

- `member_accounts`
  - `id`、`member_id`（FK `family_members`）、`last_login_at`、`disabled_at`、`created_at`、`updated_at`；familyId 由目标成员派生，避免重复字段不一致。
  - `UNIQUE (member_id)`：一个家庭成员对应一个 C 端账号。
  - 不设置 `is_owner`；C 端账号始终是普通成员身份。
- `account_identities`
  - `id`、`account_id`（FK `member_accounts`）、`provider`、`provider_app_id`、`provider_subject`、`last_login_at`、`disabled_at`、`created_at`。
  - `provider`、`provider_app_id`、`provider_subject` 均非空；无 App 概念的平台也必须使用稳定的平台应用标识。
  - `UNIQUE (provider, provider_app_id, provider_subject)`，并限制同一账号在同一 provider/App 下只有一个身份。
  - 微信真实身份使用 `provider=wechat-miniapp`；假身份使用独立的 `provider=fake-wechat-miniapp`，两者不可互换。
- `family_invite_codes`
  - `id`、`family_id`、`target_member_id`（FK `family_members`）、`code_digest`、`code_hint`、`expires_at`、`used_at`、`redeemed_account_id`、`disabled_at`、`created_at`。
  - 不保存明文邀请码；明文只在创建成功响应中返回一次。
  - `code_digest` 唯一；生成发生碰撞时重新生成，不覆盖既有邀请码。
  - 不设置 `kind`、`max_uses` 或 `use_count`；第一期邀请码均为指定成员、一次性使用。
- `family_activity_events`
  - `id`、`family_id`、`actor_type`（`owner/member`）、`actor_account_id`、`actor_member_id`、`event_type`、`entity_type`、`entity_id`、`metadata jsonb`、`occurred_at`。
  - 只追加，不提供更新和删除业务接口；`metadata` 只保存通知或审计所需的最小引用，不复制日记正文等敏感内容。

所有表补齐必要的 FK、唯一约束、状态检查约束和查询索引。`family_id` 与目标成员/账号的家庭归属必须在服务层校验，避免交叉绑定。

### 5.2 平台身份适配

新增 `com.familyos.wechat`：

- 引入 WxJava `weixin-java-miniapp`。
- 定义 `WechatIdentityProvider`，将平台 code 解析为标准化的 `ProviderIdentity(provider, providerAppId, providerSubject)`。
- 提供 `FakeWechatIdentityProvider` 与 `WxMaWechatIdentityProvider`，认证服务只依赖接口。
- `FAMILYOS_C_END_ENABLED` 默认 `false`，关闭时不注册 C 端认证和邀请接口，也不要求微信或邀请码密钥配置，以保持既有 Web 部署可启动。
- C 端启用后，`FAMILYOS_WECHAT_FAKE_ENABLED` 默认 `false`；仅 `local/test` profile 可以显式设为 `true`。
- C 端启用后，假模式开启但运行环境不允许时启动失败；假模式关闭且 AppID/Secret 缺失时启动失败，不自动回退。
- 不持久化微信 `session_key`，不把平台异常和敏感字段直接返回客户端。

### 5.3 邀请码与加入流程

- 邀请码为 8 位易读大写字母数字码，排除 `0/O/1/I/L` 等易混淆字符，默认 24 小时有效。
- 使用由 `FAMILYOS_INVITE_CODE_PEPPER` 提供密钥的 HMAC 摘要查找邀请码；C 端启用后，配置缺失或为弱值时拒绝启动。
- `POST /api/v1/invite-codes` 请求必须包含 `memberId`；仅 Owner 可调用。响应返回一次明文码，列表接口只返回 `code_hint`、目标成员、过期和使用状态。
- `POST /api/v1/c/auth/join` 按来源 IP 与邀请码摘要限制失败尝试，默认 10 分钟内最多 5 次，超过后返回 `429` 和 `Retry-After`；实现保持单实例、无 Redis。
- 加入事务锁定邀请码行，依次校验目标成员、过期、撤销和使用状态，再创建/复用目标成员账号、绑定平台身份、写入 `used_at` 与 `redeemed_account_id`。事务失败不得消耗邀请码。
- 同一身份重复提交同一已成功请求时幂等签发会话；邀请码已被其他身份使用时拒绝。

Owner 邀请码管理接口：

- `POST /api/v1/invite-codes`
- `GET /api/v1/invite-codes`
- `DELETE /api/v1/invite-codes/{id}`（仅撤销未使用邀请码）

`apps/web` 设置页新增“家庭邀请码”区块，这是 Web 端唯一计划内可见变化。

### 5.4 认证端点与会话

新增 `com.familyos.auth.consumer`：

- `POST /api/v1/c/auth/wechat-login` `{code}`：已绑定身份签发 member 令牌；未绑定返回明确的 `JOIN_REQUIRED`。
- `POST /api/v1/c/auth/join` `{inviteCode, wechatCode}`：按指定成员邀请码绑定身份并签发令牌。
- `GET /api/v1/c/auth/me`：返回当前成员、家庭摘要和会话信息。
- `POST /api/v1/c/auth/logout`：注销当前服务端会话；客户端成功或 401 后均清理本地令牌。

Sa-Token 调整：

- 开启 `is-read-header: true`，小程序通过 `familyos_token` 请求头携带令牌；既有 Owner HttpOnly Cookie 流保持不变。
- member loginId 使用 `member:{accountId}`；新增 `CurrentSubject`，统一解析 `owner` 或 member 的 accountId、memberId、familyId。
- 只放行 `POST /api/v1/c/auth/wechat-login` 和 `POST /api/v1/c/auth/join`，不得放行 `/api/v1/c/auth/**`。
- `/me` 与 `/logout` 必须经过认证；未登录返回 401，已登录但无权限返回 403。
- 账号被禁用时立即踢出其既有会话，并在后续请求中拒绝已禁用账号。

### 5.5 成员授权与记录归属

在统一安全策略中区分 Owner 和 member：

- Owner：保持访问全部既有已认证 API。
- member：默认拒绝，仅开放需求文档权限矩阵中列明的 HTTP 方法和路径；未来新增接口默认不对 member 开放。
- member 第一阶段只允许读取成员列表，不允许创建、更新或删除成员，不允许修改家庭资料、邀请码、全局 AI 设置、导出和全量删除。
- 为 member 新增只读 `GET /api/v1/c/ai-status`，只返回 `cloudAllowed`、provider 展示名等 UI 必需状态，不暴露管理配置，也不提供 PUT。
- `POST /journals` 在 member 会话中强制使用当前 `memberId` 作为 `authorMemberId`，忽略或拒绝不一致的客户端值。
- `GET /journals/{id}`、`PUT /journals/{id}`、`DELETE /journals/{id}` 必须校验 familyId；member 的 PUT/DELETE 还必须校验作者归属，Owner 可管理全部记录。
- 任务完成/跳过、建议转任务、记忆候选确认/拒绝等共享操作允许 member 执行，并把当前操作者传入业务服务。

第一期 member 白名单至少覆盖核心页面实际使用的读取和命令；完整清单在 M1 需求文件中按“方法 + 路径 + 归属规则”列出，不使用模糊通配符授权。

### 5.6 操作事件

以下变更与业务数据在同一事务中写入 `family_activity_events`：

- 日常记录创建、更新、删除。
- 建议确认并创建任务、任务完成、任务跳过。
- 记忆候选确认、拒绝。
- 邀请码核销与平台身份绑定。

事件至少记录 actor、family、eventType、entityType、entityId 和时间；必要 metadata 仅保存 sourceId、状态等最小结构化信息。第一期不增加消费任务、投递状态或渠道 SDK 调用。

### 5.7 既有契约补齐

- 新增 `GET /api/v1/journals/{id}`，并把现有更新、删除补齐 family/actor 校验。
- 不给 `JournalRequest` 和 `DailyJournal` 增加 title；标题由 C 端展示层从正文首个非空句派生。
- `packages/types` 新增 InviteCode、MemberAccount、AccountIdentity、CSessionMe、CMemberAiStatus、FamilyActivityEvent 等 DTO。
- 将账号、身份、邀请码和操作事件纳入 Owner 全量 JSON 导出及全量数据删除顺序；导出不得包含邀请码明文、HMAC 密钥或微信 `session_key`。

## 6. 里程碑 M3：Taro 小程序骨架（apps/miniapp）

- 新建 `apps/miniapp`（Taro 4 + React + TypeScript，`@family-os/miniapp`），`project.config.json` 使用开发/测试 AppID 配置，不提交真实密钥。
- `app.config.ts`：tabBar 为今日、记录、计划、我的；页面为 entry、today、record-edit、record-history、record-detail、daily-review、plan、memory、profile，加设置二级页。
- 以 `docs/design/c-end/v0.2/prototype/tokens.css` 和视觉结果为设计源，将适用于 Taro 的 token 与样式落到 `src/styles/`；不直接复制浏览器专属 CSS。
- `src/platform/` 定义平台登录接口、Taro 微信实现和 H5 mock 实现；页面不直接依赖 `wx.*`。
- `src/lib/api-client.ts` 封装 `Taro.request`，令牌存 Storage 并带 `familyos_token` 头；统一映射 `ApiError`、401 重新登录和 403 无权限状态。
- 使用 TanStack Query、等价 `QueryState` 组件和 `Taro.showToast`；复用或移植现有日期工具。
- 登录页提供微信登录和邀请码加入；邀请码输入按 8 位易读码设计，不再提供昵称字段。
- 第一阶段隐藏铃铛、提醒段和消息中心入口，不保留可点击但无功能的占位元素；与 v0.2 完整设计的阶段差异写入需求验收说明。

## 7. 里程碑 M4：核心闭环页面

| 页面 | 数据来源 | 要点 |
|---|---|---|
| 今日 | `GET /tasks?scope=today`、`GET /journals?date=`、`GET /suggestions?for_date=`、`GET /memory-candidates?status=pending` 客户端组合 | 焦点块展示今日建议行动；第一期隐藏铃铛 |
| 快速记录 | `GET /members`、`POST /journals`、`GET /c/ai-status` | 作者由服务端会话决定；成员/标签/情绪映射既有字段；单条 AI 开关和云端状态可见；草稿仅本机保存；标题从正文派生 |
| 记录历史 | `GET /journals/recent-days`、`GET /journals?from=&to=` | 按日分组，筛选分段在客户端实现 |
| 记录详情 | `GET /journals/{id}` | 本人记录可编辑/删除；他人记录只读；删除二次确认；Owner Web 行为保持不变 |
| 今日回顾 | `GET /summaries?date=`、`POST /summaries` | 生成等待态提示 10–30 秒；确认行动调用 `POST /task-drafts/from-suggestion/{id}` 后再 `POST /tasks`；DeepSeek 标识可见 |
| 家庭计划 | 分别调用 `GET /tasks?scope=today` 与 `GET /tasks?scope=overdue`；`POST /tasks/{id}/complete`、`POST /tasks/{id}/skip` | 客户端合并分组；完成或跳过时收集既有契约要求的反馈；第一期隐藏提醒段 |
| 记忆候选 | `GET /memory-candidates?status=pending`、`POST /memory-candidates/{id}/confirm`、`PATCH /memory-candidates/{id}` | 敏感候选双重确认沿用既有规则，共享操作写 actor 事件 |
| 我的 | `GET /c/auth/me`、`GET /c/ai-status`、`GET /members` | 仅展示成员身份和只读 AI 状态；不提供邀请码、成员管理、全局 AI 修改、导出或删除入口；支持退出登录 |

页面布局继续以 v0.2 的简洁、高级、低认知成本为准，不因技术状态增加解释卡片、重复入口或无功能元素。

## 8. 里程碑 M5：验证与收尾

### 8.1 后端自动化测试

- 认证：公开路径精确匹配；匿名访问 `/me` 失败；Owner Cookie 与 member header 均可独立登录；401/403 语义正确。
- 权限：member 白名单正例；家庭资料、成员变更、邀请码、AI 全局修改、导出和全量删除反例；新增未授权路径默认拒绝。
- 记录归属：member 创建时强制当前作者；只能更新/删除本人记录；读取家庭内记录；Owner 回归不受影响。
- 邀请码：摘要存储、过期、撤销、失败限流、指定成员绑定、重复请求幂等、并发核销只有一个身份成功。
- 身份：同一账号绑定多个 provider；同一 provider/App/subject 不可绑定多个账号；真假微信命名空间隔离；禁用账号会话失效。
- 假模式：默认关闭；非 local/test 禁止开启；真实模式缺少配置时启动失败。
- 功能开关：C 端关闭时既有 Web/API 无需微信或邀请码密钥即可启动；C 端开启后严格执行所有配置校验。
- 事件：业务变更与 `family_activity_events` 同事务提交或回滚，actor 与实体引用正确，不写入敏感正文。
- 契约：`GET /journals/{id}`、任务反馈分和 `today`/`overdue` 查询分别覆盖单测与 Testcontainers 集成测试。

### 8.2 小程序自动化测试

- vitest 覆盖 API 错误映射、会话 Storage、401 重登、403 展示、日期工具、标题派生、任务列表合并和记录归属 UI。
- Taro 页面覆盖登录、加入、快速记录、回顾确认、任务反馈、记忆确认的关键状态。
- `pnpm verify` 纳入 miniapp lint、typecheck 和 `build:weapp`；保持既有 API/Web 构建与测试命令不变。

### 8.3 分层验收

- 保留既有 `scripts/acceptance-smoke.sh` 作为 Owner Cookie/P1 基线验收，不把 UI 验收混入该脚本。
- 新增独立 C 端 API 冒烟：Owner 创建指定成员邀请码 → 假模式 join → member header 会话 → 快速记录 → 回顾 → 确认行动 → 完成任务并反馈 → 确认记忆候选，同时验证 Owner-only 端点返回 403。
- 微信开发者工具手动验收页面、Storage、返回导航、授权失败和真机尺寸；假后端不依赖真实 `code2session`，但小程序构建仍使用开发/测试 AppID。
- H5 mock 只用于快速开发，不替代微信开发者工具验收。
- 更新 `docs/context/project-context.md`、测试记录和当日日志，记录自动化结果及开发者工具验收证据。

## 9. 第二期概要（本期不做）

第二期独立立项：提醒 CRUD 与提醒编辑页、站内消息中心、`notification_deliveries`、Spring `@Scheduled` 到期调度器、微信订阅消息逐次授权、失败原因与重试策略、未读角标。

第二期从 `family_activity_events` 读取可通知事实，经渠道无关通知服务生成站内消息和 delivery，再由微信等渠道适配器投递；业务服务不得直接调用 WxJava 消息接口。

## 10. 第一期验收标准

1. C 端功能关闭时既有 Web/API 启动和行为不变；C 端启用后，假模式仅能在 local/test 显式开启，真实模式配置缺失时服务启动失败，不发生自动降级。
2. Owner 能为指定现有成员生成一次性邀请码；邀请码明文只返回一次，24 小时到期、可撤销、受限流保护，并发核销仅一个不同身份成功。
3. 微信登录、加入、会话恢复和退出可用；一个成员账号可绑定多个平台身份，真假微信身份严格隔离。
4. member 只能访问明确白名单；Owner-only 管理 API 均返回 403。Owner Cookie 既有流程和 P1/P1.5 回归保持通过。
5. 普通成员可查看第一期页面中的全部家庭记录，只能修改、删除本人记录；共享任务、回顾和记忆操作记录真实 actor。
6. 核心闭环可自用：快速记录 → 今日回顾 → 确认行动入计划 → 完成/跳过并反馈 → 确认记忆候选，全程在微信开发者工具完成。
7. AI 约束不回退：行动确认前保持草稿、单条记录可关闭 AI、云端许可可见但 member 不可修改、敏感候选继续双重确认。
8. `family_activity_events` 与核心业务变更同事务写入，第一期没有调度、站内消息或渠道投递逻辑。
9. 第一阶段除提醒编辑和消息中心外的 9 个页面可用；铃铛与提醒入口隐藏，不出现无功能占位；视觉与 v0.2 的阶段内页面保持一致。
10. Web 唯一新增可见功能是 Owner 设置页邀请码区块；`pnpm verify`、既有 Owner 冒烟、C 端 API 冒烟和开发者工具验收分别留有通过证据。

## 11. 关键风险与对策

- Sa-Token header 读取是全局配置：以 Owner Cookie、member header、匿名请求和混合请求集成测试锁定边界。
- 授权遗漏：member 采用方法与路径级默认拒绝白名单，业务服务另做 family/author 校验，避免只依赖 UI 隐藏。
- 邀请码攻击与并发：高熵易读码、HMAC 摘要、短有效期、失败限流和事务行锁共同防护。
- 假身份污染真实账号：环境启动校验和独立 provider 命名空间双重隔离。
- 既有部署被新配置阻断：以默认关闭的 `FAMILYOS_C_END_ENABLED` 隔离 C 端 bean 和端点，启用时再执行强配置校验。
- Taro 构建链与 Turborepo 集成：M3 先打通 lint、typecheck、`build:weapp` 和 CI，再批量铺页面。
- 操作事件范围膨胀：第一期只写最小审计事件，不实现消费者、投递状态或调度器。
- UI 阶段差异：需求和验收明确隐藏第二期入口，不以无功能占位追求截图表面一致。
