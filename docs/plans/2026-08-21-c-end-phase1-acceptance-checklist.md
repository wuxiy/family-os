# C 端小程序第一期验收清单

> 日期：2026-08-21
>
> 状态：执行中（2026-08-22 自动化批次完成；2026-08-24 整改复验通过；微信开发者工具 W/V 类条目待执行）
>
> 实施依据：`docs/plans/2026-08-21-c-end-phase1-implementation-plan.md`
>
> 设计依据：`docs/design/c-end/v0.2`
>
> 验证记录：`docs/testing/2026/08-22-c-end-phase1-verification.md`；
> 整改复验：`docs/testing/2026/08-24-c-end-phase1-remediation-verification.md`

## 0. 使用规则

验证方式：

- **A**：自动化测试或构建。
- **S**：真实 API 冒烟。
- **W**：微信开发者工具手动验证。
- **V**：固定数据、固定视口视觉比对。
- **R**：代码、配置、数据库或文档审查。

勾选规则：

- 每项必须附可复查证据；“已实现”但无日志、测试、截图或审查定位，不得勾选。
- 除明确写为非目标的内容外，不使用“部分通过”或无理由的 N/A。
- 发布门槛：全部条目通过，`CI=true pnpm verify`、Owner 冒烟、C 端 API 冒烟和微信开发者工具验收均有记录。
- 含多种验证方式的条目只有在全部方式完成后才勾选；本批已完成的子项以
  “A/S/R 已过”批注记录位置，W/V 子项保留待勾选。

## 1. 范围与功能设计

- [x] **SCP-01 [R]** 客户端为 Taro 4 + React + TypeScript；微信服务端能力仅由 WxJava 接入。（R：`apps/miniapp/package.json` 锁定 @tarojs/* 4.2.1 + React 18；`services/api/pom.xml` 仅经 weixin-java-miniapp 访问微信）
- [ ] **SCP-02 [R/W]** 一级导航只有“今日 / 记录 / 计划 / 我的”，页面各自只有一个明确主任务。（R 已过：`src/app.config.ts` tabBar 恰为 4 项；W 待开发者工具走查）
- [ ] **SCP-03 [R/W]** 第一期交付 entry、today、record-edit、record-history、record-detail、daily-review、plan、memory、profile，以及设置二级页。（R 已过：`src/app.config.ts` pages 10 项与构建产物 `dist/pages/` 一致；W 待走查）
- [ ] **SCP-04 [R/W]** 提醒编辑、消息中心、铃铛、未读角标、订阅授权和渠道投递均不存在于第一期可操作界面。（R 已过：全仓无 08-reminder/09-message 页面与铃铛入口，grep 无 subscribeMessage/notification；W 待走查）
- [ ] **SCP-05 [R/W]** C 端没有家庭成员管理、邀请码管理、全局 AI 许可修改、完整导出或全量删除入口。（R 已过：profile/settings 页面无上述入口，代码审查 `src/pages/profile|settings`；W 待走查）
- [ ] **SCP-06 [W]** 单条记录可关闭 AI；相关页面始终展示只读云端 AI 状态。（代码就绪：record-edit 单条开关 + `GET /c/ai-status` 只读展示；W 待走查）
- [ ] **SCP-07 [S/W]** AI 生成的行动在用户确认前不进入任务；记忆候选在人工确认前不进入长期记忆。（S 已过：冒烟第 10/12 步——草稿→确认才建任务、confirm 后才有 memory；后端集成测试同覆盖；W 待走查确认交互）
- [x] **SCP-08 [R]** 第一期没有通知消费者、调度器、`notification_deliveries` 或业务服务直调微信消息接口。（R：`grep -r "@Scheduled|notification_deliveries|WxMaSubscribe|subscribeMessage" services/api/src/main/java` 为 0 命中）

## 2. 架构与数据边界

- [x] **ARC-01 [R/A]** `apps/miniapp` 是 pnpm workspace；lint、typecheck、`build:weapp` 已接入 `pnpm verify`。（A：`CI=true pnpm verify` 退出码 0，含 miniapp eslint/tsc/taro build；根 `package.json` verify 链与 `turbo.json`）
- [x] **ARC-02 [R]** 页面和业务 hooks 不直接调用 `wx.*`；微信能力只出现在 `src/platform/` 的 Taro 适配器中。（R：grep `src/pages|components|lib` 无 wx./Taro.login 调用；平台调用仅 `src/platform/wechat.ts`）
- [x] **ARC-03 [A]** H5 mock 与微信适配器实现同一平台接口；替换适配器不需要修改页面或业务模型。（A：`src/platform/__tests__/platform.test.ts`；`CI=true pnpm build:h5` 编译通过）
- [x] **ARC-04 [R/A]** `member_accounts` 不含 `openid` 或 Owner 权限；`member_id` 唯一并引用既有家庭成员。（R/A：V15 迁移 + `CEndPhase1IntegrationTest`）
- [x] **ARC-05 [R/A]** `account_identities` 使用非空 `provider/provider_app_id/provider_subject`，复合唯一约束阻止同一平台身份绑定多个账号。（R/A：V15 迁移 + 集成测试）
- [x] **ARC-06 [A]** 一个成员账号可绑定多个 provider；真实微信与假微信使用不同 provider 命名空间且不可混用。（A：`ConsumerAuthService`/`FakeWechatIdentityProvider` 单测与集成测试）
- [x] **ARC-07 [R/A]** 邀请表只保存 HMAC 摘要与提示，不保存明文；邀请码绑定指定 `target_member_id`，没有 `kind=owner`、昵称认领或自动建成员。（R/A：V15 迁移 + `InviteCodeService` 测试；S 冒烟验证列表仅 codeHint）
- [x] **ARC-08 [R/A]** `family_activity_events` 只追加，保存最小 actor/实体引用，不复制日记正文或微信敏感字段。（R/A：迁移与服务代码审查 + 集成测试）
- [x] **ARC-09 [A]** 业务变更与活动事件同事务提交或回滚，覆盖记录、建议转任务、任务完成/跳过、记忆确认/拒绝和邀请核销。（2026-08-24 恢复勾选：`CEndEventRollbackAndMixedAuthIntegrationTest` 故障注入用例在 Docker 环境实际执行通过——事件写入失败→业务回滚、业务链第二步失败→任务终态与事件都回滚；成功路径事件断言见 `CEndPhase1IntegrationTest`）
- [x] **ARC-10 [A]** 没有新增 `daily_journals.title`；标题由正文首个非空句稳定派生。（A：V15 无 title 列；`src/lib/__tests__/journal.test.ts` deriveJournalTitle）
- [x] **ARC-11 [A/S]** 新增账号、身份、邀请和活动事件纳入 Owner 全量导出及全量删除顺序；导出不含邀请码明文、摘要密钥或微信 `session_key`。（A：`DataExportService`/`DataManagementController` 单测；S：member 访问导出 403）
- [x] **ARC-12 [A]** `FAMILYOS_C_END_ENABLED=false` 时既有 Web/API 无需微信和邀请码配置即可启动，C 端接口不可用且既有行为不变。（A：`CEndConfiguration` 条件装配测试 + 既有测试回归；2026-08-24 新增 `FeatureGateDisabledIntegrationTest` 与 Web 设置页组件测试：关闭时 `/features` 如实返回 false、`/invite-codes` 404、Web 不发邀请码请求不渲染区块——集成用例待 Docker 环境实际执行）


## 3. 认证、邀请与权限

- [x] **AUTH-01 [A]** 只有 `POST /api/v1/c/auth/wechat-login` 和 `POST /api/v1/c/auth/join` 可匿名访问；匿名访问 `/me` 或 `/logout` 返回 401。（A：`CEndPhase1IntegrationTest` 匿名路径精确匹配；S：冒烟匿名 /me 401）
- [x] **AUTH-02 [A/S]** member 令牌通过 `familyos_token` 请求头生效；Owner HttpOnly Cookie 会话保持原行为。（A：集成测试双通道；S：C 端冒烟全程 header + Owner 冒烟全程 Cookie 均通过）
- [x] **AUTH-03 [A]** 未绑定身份登录返回 `JOIN_REQUIRED`；客户端进入邀请码流程，不出现循环重试。（A：服务端集成测试；客户端 entry 页 JOIN_REQUIRED 分支展开邀请码输入、一次错误提示不自动重试，待 W 复核 UI）
- [ ] **AUTH-04 [S/W]** Owner 可为指定现有成员生成 8 位易读码；明文只显示一次，列表只显示提示、成员和状态。（S 已过：冒烟第 1 步 8 位码 + codeHint-only 断言；Web 设置页区块已实现，W 浏览器/开发者工具复核待做）
- [x] **AUTH-05 [A/S]** 邀请码默认 24 小时、一次性、可撤销；无效、过期、撤销或已被他人使用均不能绑定账号。（A：`InviteCodeService` 单测/集成；S：冒烟复用被拒 400 INVITE_UNAVAILABLE）
- [x] **AUTH-06 [A]** 同一邀请码并发核销时仅一个不同身份成功；事务失败不消耗邀请码；原成功身份重试可幂等恢复会话。（A：集成测试并发核销与幂等重试用例）
- [x] **AUTH-07 [A/S]** join 按来源 IP 与邀请码摘要限制失败次数；10 分钟内第 6 次失败返回 429 并带 `Retry-After`。（S：冒烟第 14 步实测 429 + Retry-After 头；A：`JoinAttemptGuard` 单测）
- [x] **AUTH-08 [A]** C 端启用后：假模式只允许 local/test；真实模式缺 AppID/Secret、邀请码 HMAC 密钥缺失或为弱值时启动失败，不自动降级。（A：`CEndConfigValidator` 单测覆盖四类失败）
- [x] **AUTH-09 [A]** member 权限默认拒绝；白名单按 HTTP 方法和精确路径配置，未知或未来新增接口默认返回 403。（A：`MemberAccessInterceptorUnitTest` 正反例；S：冒烟 `GET /timeline` 403）
- [x] **AUTH-10 [A/S]** member 可读取核心闭环中的家庭内容，但不能修改家庭资料/成员/全局 AI 设置，也不能访问邀请码管理、导出和全量删除。（S：冒烟 7 项 Owner-only 接口 403 矩阵）
- [x] **AUTH-11 [A/S]** member 创建记录时服务端强制当前 `memberId` 为作者；只能更新或删除本人记录，读取他人记录时为只读。（S：冒烟伪造作者被强制 + 他人记录 PUT/DELETE 403；客户端 `canModifyJournal` 决定只读态）
- [x] **AUTH-12 [A]** member 可执行任务完成/跳过、建议转任务和记忆候选确认/拒绝；每次操作记录真实 actor。（A：集成测试断言 `family_activity_events` actor）
- [x] **AUTH-13 [A/S]** Owner 的微信身份在小程序中按普通 member 授权；Owner 管理能力只来自既有 Web Owner 会话。（A：CurrentSubject 解析测试；S：冒烟 member 会话对全部 Owner-only 接口 403）
- [ ] **AUTH-14 [A/W]** 账号禁用后既有 member 会话立即失效；客户端清除本地令牌并回到登录页。（A 已过：集成测试禁用踢出；W 待开发者工具走查）

member 最小白名单必须覆盖且仅覆盖：

| 方法 | 路径 | 额外约束 |
|---|---|---|
| GET | `/api/v1/c/auth/me` | 已认证 |
| POST | `/api/v1/c/auth/logout` | 已认证 |
| GET | `/api/v1/c/ai-status`、`/api/v1/members` | 只读 |
| GET/POST | `/api/v1/journals` | POST 作者由会话决定 |
| GET | `/api/v1/journals/recent-days`、`/api/v1/journals/{id}` | 同家庭 |
| PUT/DELETE | `/api/v1/journals/{id}` | 仅本人 |
| GET/POST | `/api/v1/summaries` | 保持既有 AI/隐私约束 |
| GET | `/api/v1/suggestions` | 同家庭 |
| POST | `/api/v1/task-drafts/from-suggestion/{id}`、`/api/v1/tasks` | 建议仍先形成草稿 |
| GET | `/api/v1/tasks?scope=today`、`/api/v1/tasks?scope=overdue` | 两次独立请求 |
| POST | `/api/v1/tasks/{id}/complete`、`/api/v1/tasks/{id}/skip` | 必须带既有反馈 |
| GET | `/api/v1/memory-candidates?status=pending` | 同家庭 |
| PATCH | `/api/v1/memory-candidates/{id}` | 编辑或拒绝 |
| POST | `/api/v1/memory-candidates/{id}/confirm` | 保持敏感候选双重确认 |

关键错误契约：

| 场景 | HTTP | 业务码/响应要求 |
|---|---:|---|
| 微信 code 解析成功但平台身份未绑定 | 409 | `JOIN_REQUIRED`，不自动重试 |
| 邀请无效、过期、撤销或已由他人使用 | 400 | 统一 `INVITE_UNAVAILABLE`，不泄露具体状态 |
| 平台身份已绑定其他账号 | 409 | `IDENTITY_ALREADY_BOUND` |
| join 失败次数超限 | 429 | 带 `Retry-After` |
| 未登录或会话失效 | 401 | 清除本地令牌 |
| member 访问 Owner-only 或白名单外接口 | 403 | 不改写为 404 或 200 |
| 微信服务失败或响应不可解析 | 502 | `retryable=true`，不创建身份 |

## 4. 核心业务闭环

- [ ] **FLOW-01 [S/W]** 首次微信登录未绑定 → 输入有效邀请码 → 绑定指定成员 → 签发会话 → 进入今日页，全程不要求昵称。（S 已过：冒烟 409 JOIN_REQUIRED → join 成功且无昵称字段；W 待开发者工具走查完整 UI 流程）
- [ ] **FLOW-02 [S/W]** 再次登录已绑定身份直接恢复同一成员账号，不重复消耗邀请码。（S 已过：冒烟断言同 accountId + joinedNow=false；W 走查归入 GATE-05）
- [ ] **FLOW-03 [S/W]** 快速记录可选择关联成员、标签和情绪，可单条关闭 AI；保存成功后草稿清除并可在历史中找到。（S 已过：冒烟带成员/标签/情绪/aiAllowed 创建成功且按日期可查；W 草稿清除与本机草稿行为待走查）
- [x] **FLOW-04 [A/S]** 服务端忽略或拒绝伪造作者；`aiAllowed=false` 内容不进入 AI 上下文，既有记忆候选许可规则不回退。（A：JournalService 单测 + 既有 AI 隐私测试；S：冒烟伪造作者被强制）
- [ ] **FLOW-05 [W]** 历史按日期分组；详情标题从正文派生；本人记录可编辑/删除且删除前必须二次确认；取消确认不修改数据；他人记录没有可写操作。（A 已过：分组/标题/只读判定单测；删除二次确认与编辑 UI 待 W 走查）
- [ ] **FLOW-06 [S/W]** 每日回顾读取指定日期；生成过程可见；失败不落 summary/suggestion/candidate，成功展示模型标识和一条待确认行动。（S 已过：冒烟 POST /summaries 返回完整结果 + 重复建议 400；生成等待态 UI 与模型标识展示待 W）
- [ ] **FLOW-07 [A/S/W]** 点击确认行动先创建任务草稿，再由用户确认创建任务；任何前置失败都不会产生半成品任务。（A/S 已过：冒烟草稿→确认建任务 + 重复 400 拒绝；W 待走查确认按钮状态）
- [ ] **FLOW-08 [S/W]** 计划页分别加载 today 与 overdue 并正确分组；轻量反馈 sheet 提交 `feedbackScore=1..5`，`feedbackNote` 可选，符合既有 `TaskFeedbackRequest`；重复点击只产生一次状态变更。（S 已过：冒烟两次独立请求 + complete feedbackScore=5；A 侧 2026-08-24 补齐：计划页页面测试覆盖双请求分组与反馈 sheet 提交，服务端终态幂等/冲突保护见 `TaskServiceUnitTest` + `CEndPhase1IntegrationTest.taskTerminalStateProtection`；W 走查待开发者工具）
- [ ] **FLOW-09 [S/W]** 记忆候选可确认或拒绝；敏感候选必须二次确认，取消二次确认不修改数据。（S 已过：非敏感候选确认入长期记忆；敏感二次确认弹层已实现，交互待 W）
- [x] **FLOW-10 [A/S]** 上述写操作均产生正确 `family_activity_events`；事件只做审计，第一期不生成消息或外部投递。（A：集成测试同事务断言；S：冒烟全部写操作经真实链路）
- [ ] **FLOW-11 [W]** 退出后服务端会话失效、本地令牌清除，返回登录页后不能通过返回手势进入受保护页面。（S 已过：冒烟 logout 后旧令牌 401；W 返回手势待开发者工具）

## 5. 页面与状态矩阵

首次请求未完成时使用结构匹配的低对比度骨架；不得先显示空态、旧账号数据或整页空白。后台刷新保留现有内容，只显示克制的局部刷新状态，不重新闪烁整页骨架。

> 2026-08-22 批次说明：STATE-01~12 全部为 W/V 类，需微信开发者工具
> 走查后勾选。实现侧已具备对应结构：每页分区骨架（`Skeleton` +
> `QueryState`，加载中不显示空态/错误叠加）、按钮提交态禁用防重复、
> 生成态提示 10–30 秒文案、敏感二次确认可取消、AI 状态失败显示
> 未知态而非“已关闭”。骨架动画为单次呼吸渐变并在
> `prefers-reduced-motion` 下关闭（STATE-11 的代码侧依据）。

| 验收项 | 页面 | 首次加载 | 操作加载 | 空态与局部失败 |
|---|---|---|---|---|
| [ ] **STATE-01 [W]** | 登录/加入 | 不使用内容骨架；登录或加入按钮进入禁用加载态 | 防重复提交；平台取消/失败后恢复按钮 | 错误靠近当前操作，可重试且不暴露 provider 原始错误 |
| [ ] **STATE-02 [W]** | 今日 | 焦点行动、今日记录、候选区分别显示定高骨架 | 单区刷新不遮挡其他成功区域 | 无行动/无记录有安静空态；单接口失败只影响对应区域并可重试（2026-08-24：候选区已实现独立骨架/错误/空态，`pages/today/__tests__` 覆盖成功/局部失败/空态；W 视觉走查待开发者工具） |
| [ ] **STATE-03 [W]** | 快速记录 | 编辑器立即可输入；成员 chips 与 AI 状态局部骨架 | 保存按钮禁用并显示“保存中”；失败保留全部输入和本机草稿 | 成员或 AI 状态失败不清空正文，允许局部重试 |
| [ ] **STATE-04 [W]** | 记录历史 | 使用日期标题和记录行骨架 | 筛选/刷新保留已显示列表 | 请求成功且无记录才显示空态；失败显示重试（2026-08-24：已改为 recent-days 日条 + from/to 分段筛选契约，`pages/record-history/__tests__` 覆盖分段切换与日条独立失败；W 视觉走查待开发者工具） |
| [ ] **STATE-05 [W]** | 记录详情 | 标题、元信息、正文的稳定骨架 | 保存/删除各自局部加载且不可重复 | 404 返回历史页并提示；403 保持只读；失败不丢编辑内容 |
| [ ] **STATE-06 [W]** | 每日回顾 | 已有回顾加载使用分区骨架 | 生成态可持续 10–30 秒并明确“生成中”；确认行动有独立提交态 | 无回顾显示单一生成入口；可重试错误不覆盖已有回顾 |
| [ ] **STATE-07 [W]** | 家庭计划 | today/overdue 两组独立任务行骨架 | 当前任务行锁定并显示提交态，其他任务仍可读 | 两组分别处理空态和错误；一个请求失败不隐藏另一组 |
| [ ] **STATE-08 [W]** | 记忆候选 | 候选标题、正文和操作区骨架 | 确认/拒绝只锁定当前候选；敏感二次确认可取消 | 无候选显示完成态；请求失败保留候选和用户编辑 |
| [ ] **STATE-09 [W]** | 我的/设置 | 身份和设置摘要行骨架 | 退出只锁定退出操作 | AI 状态失败显示只读未知态和重试，不误显示为“已关闭” |

- [ ] **STATE-10 [W]** 骨架尺寸与最终内容结构一致，切换时无明显布局跳动；不人为延长骨架显示时间。
- [ ] **STATE-11 [W/V]** 骨架动画克制，并尊重系统“减少动态效果”；禁止大面积闪烁、渐变扫光或旋转器堆叠。
- [ ] **STATE-12 [W]** 首次加载、后台刷新、用户提交、成功、空数据和错误是互斥状态，不出现“加载中 + 空态”或“成功 + 全页错误”叠加。

## 6. 异常与恢复

> 2026-08-22 批次说明：A 类子项已有自动化证据——ERR-01/02/04 的
> 客户端行为在 `apps/miniapp/src/lib/__tests__/api-client.test.ts`
> （401 清令牌+回登录页、403 语义保持、429 Retry-After 解析）；ERR-06
> 后端半成品防护与 ERR-08 的 400/404/403 契约在 Java 测试与冒烟中覆盖；
> ERR-09 的非法数据归一化有 date/journal 单测。W 类交互复核待开发者
> 工具。

| 验收项 | 场景 | 通过标准 |
|---|---|---|
| [ ] **ERR-01 [A/W]** | 401 | 清除失效令牌并进入登录页；不无限重试，不丢失快速记录本机草稿 |
| [ ] **ERR-02 [A/W]** | 403 | 保持当前页面上下文，显示无权限说明；不得伪装为 404 或成功 |
| [ ] **ERR-03 [A/S/W]** | 邀请无效/过期/撤销/已使用 | 不创建账号或身份；界面给出可行动的统一提示，不泄露邀请码内部状态 |
| [ ] **ERR-04 [A/W]** | 429 | 展示稍后重试和剩余等待语义；倒计时期间禁止重复提交（A 已过 2026-08-24：`useCooldown` + entry 页测试覆盖倒计时、按钮禁用、零值/缺失 header 与再次 429；W 待开发者工具） |
| [ ] **ERR-05 [A/W]** | 网络断开/超时/5xx | 保留已输入内容和已成功区域；提供明确重试，禁止显示“保存成功” |
| [ ] **ERR-06 [A/W]** | AI 502 或解析失败 | 标记可重试；数据库无半成品 summary/suggestion/candidate；旧回顾仍可读 |
| [ ] **ERR-07 [A/W]** | 重复点击/慢请求 | 登录、保存、删除、生成、确认、完成和跳过均防重复；服务端关键命令具备幂等或冲突保护（A 侧 2026-08-24：任务 complete/skip 终态幂等与 409 `TASK_TERMINAL_STATE`、并发 CAS 单测与集成用例；W 待开发者工具） |
| [ ] **ERR-08 [A/W]** | 非法日期、越权 ID、已删除实体 | 分别返回可识别的 400/404/403；客户端安全回退且不崩溃 |
| [ ] **ERR-09 [A/W]** | 部分/旧数据缺少可选数组或字段 | 在客户端归一化为空值；单条异常数据不拖垮整页 |
| [ ] **ERR-10 [W]** | 页面离开/返回/应用切后台 | 未保存记录可恢复；已提交命令不会因恢复页面再次发送 |

所有用户错误文案使用简体中文、说明下一步，不展示堆栈、SQL、openid、session_key、AppID/Secret 或内部异常类名。

## 7. 端适配与兼容

- [ ] **ADP-01 [A/W]** 微信端登录、Storage、请求头、导航、Toast 和生命周期均由 Taro 适配器实现；无浏览器 API 假设。（A 已过：微信能力只在 `src/platform/wechat.ts`（Taro.login）与 `src/lib/request.ts`（Taro.request）/session（Taro Storage）/页面 Taro.reLaunch-navigateTo-switchTab-showToast；代码无 window/document/localStorage；W 实机复核待做）
- [x] **ADP-02 [A]** H5 mock 能跑通登录和核心页面开发，但真实验收不以 H5 mock 代替微信开发者工具。（A：`platformLogin` 按 TARO_ENV 装配 h5 适配器；`CI=true pnpm build:h5` 编译通过，仅 webpack 体积提示）
- [x] **ADP-03 [R]** `project.config.json` 只含开发/测试配置；AppID/Secret、邀请码密钥和真实 token 不进入仓库或前端包。（R：`project.config.json` appid=touristappid、urlCheck=false；密钥只经服务端环境变量，前端源码 grep 无 AppID/Secret/pepper）
- [ ] **ADP-04 [W]** iOS/Android 微信开发者工具下请求域名、HTTPS、Storage、返回导航和 Tab 状态一致。（待开发者工具）
- [ ] **ADP-05 [W/V]** 顶部安全区、底部 Home Indicator 和 tabBar 不遮挡内容；键盘弹出时编辑器、按钮和滚动位置可用。（代码已按 statusBarHeight + env(safe-area-inset-*) 适配；待 W/V 实测）
- [ ] **ADP-06 [W/V]** 320/375/390/414/768px 均无横向滚动、文本遮挡、按钮越界或底栏错位。（待 W/V 实测）
- [x] **ADP-07 [A]** 新增第二个测试 provider 只需实现平台接口和配置，不修改页面、账号表或核心业务接口。（A：`src/platform/__tests__/platform.test.ts` 断言双实现同接口；服务端 provider 抽象对称）
- [x] **ADP-08 [R/A]** 所有请求共用统一 API client、错误模型和认证头；页面不自行拼接 host、token 或 provider 参数。（R：grep `src/pages|components` 无 API_BASE/host/token 拼接，唯一出口 `src/lib/api-client.ts` + `src/lib/request.ts`；A：api-client 单测）

## 8. 设计图还原

固定使用设计归档同款 fixture。390px 内容视口逐页截图；除每日回顾为 390×896 外，其余基准图为 390×844。微信原生状态栏和 Home Indicator 可统一裁切，但应用内容区域必须对齐。

允许的阶段差异只有：

1. 今日页隐藏铃铛。
2. 计划页隐藏提醒区域。
3. 我的页不显示消息、Owner 管理、导出和删除入口，Owner 微信身份显示为普通成员。
4. 邀请码改为 8 位且没有昵称字段。
5. 他人记录详情为只读。

| 验收项 | 页面与基准图 | 必须保持的视觉主次 |
|---|---|---|
| [ ] **VIS-01 [V]** | 登录与加入：[01-entry-family.png](../design/c-end/v0.2/screens/01-entry-family.png) | 微信登录为唯一主按钮，邀请码为次级入口 |
| [ ] **VIS-02 [V]** | 今日：[02-today.png](../design/c-end/v0.2/screens/02-today.png) | 今晚最重要行动是首要焦点，其他信息不得形成卡片墙 |
| [ ] **VIS-03 [V]** | 快速记录：[03-quick-record.png](../design/c-end/v0.2/screens/03-quick-record.png) | 编辑区优先，成员/标签/AI 为渐进式辅助信息 |
| [ ] **VIS-04 [V]** | 记录历史：[04-record-history.png](../design/c-end/v0.2/screens/04-record-history.png) | 日期分组和文本行建立层级，不增加统计仪表盘 |
| [ ] **VIS-05 [V]** | 记录详情：[05-record-detail.png](../design/c-end/v0.2/screens/05-record-detail.png) | 正文阅读优先，编辑/删除不与回顾入口争夺主视觉 |
| [ ] **VIS-06 [V]** | 每日回顾：[06-daily-review.png](../design/c-end/v0.2/screens/06-daily-review.png) | 一条待确认行动为焦点，DeepSeek 和证据信息克制展示 |
| [ ] **VIS-07 [V]** | 家庭计划：[07-family-plan.png](../design/c-end/v0.2/screens/07-family-plan.png) | 今日与逾期清单清晰，任务反馈 sheet 轻量且不新增常驻元素 |
| [ ] **VIS-08 [V]** | 记忆候选：[10-memory-candidate.png](../design/c-end/v0.2/screens/10-memory-candidate.png) | 一次只聚焦一个候选，确认/忽略层级明确 |
| [ ] **VIS-09 [V]** | 我的：[11-profile.png](../design/c-end/v0.2/screens/11-profile.png) | 身份摘要优先，设置使用安静的摘要行渐进展开 |
| [ ] **VIS-10 [V]** | 设置二级页：复用 v0.2 tokens/components | 不新增独立视觉语言、卡片墙或技术配置面板 |

- [ ] **VIS-11 [V]** 同 fixture 下，关键容器位置/间距与基准图偏差不超过 4px；字号、圆角和图标尺寸偏差不超过 2px。动态文本长度差异单独人工复核。
- [ ] **VIS-12 [V]** 普通信息主要使用留白、字重和细分隔线；绿色只用于主操作和少量状态。
- [ ] **VIS-13 [V]** 不出现紫蓝渐变、玻璃拟态、装饰光斑、儿童化视觉、假设备框、聊天框中心结构或密集卡片墙。
- [ ] **VIS-14 [W/V]** 每页竞争性主/次操作通常不超过两个；所有有效触控区至少 44×44px。
- [ ] **VIS-15 [W/V]** 正文对比度、禁用态和焦点/按压反馈可辨；系统字体放大后不截断关键文案或隐藏主操作。
- [ ] **VIS-16 [W]** 页面切换、弹层和状态变化无突兀跳动；减少动态效果开启时仍能完成全部操作。
- [ ] **VIS-17 [W]** 微信开发者工具控制台无错误、未处理 Promise rejection、无效属性或重复 key 警告。
- [ ] **VIS-18 [V]** 为 9 个主流程页面分别保存一张最终高保真截图；设置二级页另存截图，不以拼图代替单页证据。

## 9. 最终 Gate 与证据

- [x] **GATE-01 [A]** `CI=true pnpm verify` 通过，包含 miniapp lint、typecheck、`build:weapp`、API 单测和打包。（2026-08-24 整改提交全量回归退出码 0：Java 245 测试 0 失败 0 跳过 + miniapp 16 文件 80 用例 + web 12 用例 + 双端构建；`build:weapp` 编译成功，此前本机 Rust 异常未复现。2026-08-22 历史记录见验证记录）
- [x] **GATE-02 [S]** 既有 `pnpm acceptance:smoke` 通过，P1/P1.5 Owner Cookie 基线无用例修改。（2026-08-22 通过；`git diff scripts/acceptance-smoke.sh` 为空）
- [x] **GATE-03 [S]** 独立 C 端 API 冒烟通过完整主闭环及 Owner-only 403 反例。（`scripts/c-end-smoke.sh` 15 组断言全部通过）
- [x] **GATE-04 [A]** Testcontainers 覆盖 V15、邀请并发、身份唯一约束、记录归属、活动事件事务和全量删除。（2026-08-24 Docker 恢复后随 `mvn test` 全部实际执行、无跳过：245 用例全绿，含新增回滚故障注入、混合凭证、任务终态并发与关闭态功能开关集成用例）
- [ ] **GATE-05 [W]** 微信开发者工具完成首次加入、再次登录、记录、回顾、任务、记忆和退出全流程。（待执行：导入 `apps/miniapp`，后端保持 fake 模式）
- [ ] **GATE-06 [V]** 9 张主流程图、设置页、骨架屏、空态、错误态和长时生成态均有独立截图证据。（待开发者工具）
- [x] **GATE-07 [R]** 实际权限矩阵、API 契约、事件目录、配置项及环境变量与需求/ADR/Owner 文档一致。（R：本批复核 `docs/requirements/2026-08-21-c-end-phase1-core-loop.md` §2/§3/§7 与 `MemberAccessInterceptor.RULES`、`CEndProperties`、V15 一致；`packages/types` C 端 DTO 与控制器响应字段一致）
- [x] **GATE-08 [R]** 验证记录写入 `docs/testing/YYYY/MM-DD-c-end-phase1-verification.md`，包含命令、环境、提交号、日志/截图位置、已知限制和签收结论。（`docs/testing/2026/08-22-c-end-phase1-verification.md`；截图位待 GATE-06 补充）

## 10. 签收

| 项目 | 结果 |
|---|---|
| 自动化与构建 | 通过（2026-08-24 复验 `CI=true pnpm verify`：web+miniapp lint/typecheck/build、`build:weapp`、Java 245 测试、miniapp 80 用例；2026-08-27 UI 整改后 miniapp 83 用例，见 project-context） |
| Owner 基线冒烟 | 通过（2026-08-22，无用例修改） |
| C 端 API 冒烟 | 通过（`scripts/c-end-smoke.sh` 15 组断言） |
| 微信开发者工具 | 待执行（W/V 类条目：STATE/ERR/ADP-04~06/FLOW-01/03/05/06/07/08/09/11、AUTH-14、VIS-01~18、GATE-05/06） |
| 设计图还原 | 待开发者工具截图比对（实现以 v0.2 原型 HTML/CSS 为设计源移植，oklch token 已换算 hex） |
| 阻断问题 | 无阻断；已知限制见验证记录（text-only tabBar、计划页不显示已完成任务、冒烟独立成员、localhost 网关待发布替换） |
| 最终结论 | 自动化批次完成，暂缓签收；待微信开发者工具手动验收后补签 |

签收人：__________

签收日期：__________