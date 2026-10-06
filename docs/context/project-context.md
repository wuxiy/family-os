# 项目上下文

## 产品

FamilyOS 是面向单个私人家庭的 AI 原生家庭操作系统。
第一个家庭由爸爸、妈妈、一个 2 岁的孩子和祖母组成。

长期产品方向：

- 家庭第二大脑。
- 家长成长教练。
- 儿童成长档案。
- 老人陪伴与故事采集。
- 关系修复助手。
- 家庭记忆与传承系统。

## 当前实现状态

2026-10-06 增加可选 Work-OS / authentik Owner 登录，已在 NAS 的 `https://dev-familyos.cywu.heiyu.space` 更新并完成真实 SSO 验证。
Homepage 一次登录、原密码、独立 Cookie、退出/重入和两视口验证通过；此结果不替代全量家庭业务验收。
保留原密码、家庭数据、权限与 C 端契约；详见 [运行说明](../operations/workstation-sso.md) 和 [验证记录](../testing/workstation-sso-2026-10-06.md)。

P1 已实现第一个私人使用闭环：

```text
record today -> manual AI summary -> one tomorrow action -> memory candidate confirmation -> family memory
```

当前技术栈：

- Web：Next.js 16、React 19、TypeScript、Tailwind 4。
- API：Maven、JDK 21、Spring Boot 3.5.3、Spring AI DeepSeek starter 1.0.0。
- 认证：Sa-Token（内存会话、可撤销、登录尝试锁定）。
- 数据：兼容 PostgreSQL 17 的 schema，使用 Flyway；远程开发数据库为
  PostgreSQL 18.4，当前带有 Flyway 支持警告。
- AI 提供商：默认 DeepSeek；支持 fake AI 用于本地冒烟验证。

P1 非 Docker 验证已通过。Docker Compose PostgreSQL、API/Web 镜像构建与健康 Gate
已于 2026-08-09 在 OrbStack 本地环境通过；2026-08-11 已完成 AI 网关运行时
限流/用量记录验证与真实 DeepSeek `deepseek-v4-flash` 冒烟。

## 活跃方向

P1.5A 是执行基础：

- 将 AI 建议转换为可编辑的任务草稿。
- 将草稿确认成可执行的家庭任务。
- 在首页和 `/tasks` 跟踪任务。
- 要求完成/跳过反馈，并将其同步回来源 AI 建议。
- AI 收件箱仅作为自然语言任务草稿入口加入。

P1.5B 确立了第一个小小少年垂直范围：

- 将小小少年作为第一个儿童成长垂直模块加入。
- 第一个切片只聚焦 2 岁规则建立。
- 在 `daily_journals` 的扩展中加入儿童规则主题与结构化的儿童成长条目。
- 支持晚间规则复盘与次日行动草稿。
- 已确认的行动复用 P1.5A 任务，成长记忆复用 P1 记忆候选。
- 允许安静的首页提示，但不加入通知或家庭协作。

P1.5B 的初始实现已进入代码库：

- Web 路由 `/child`。
- API 模块 `com.familyos.child`。
- Flyway 迁移 `V3__child_rule_building.sql`。
- 儿童规则复盘提示词 `prompts/child-rule-review/v1.st`。

P1.5C 现在已基于 P1.5B 实现：

- 当前规则实验，每个儿童规则主题同时只有一个进行中的实验。
- 自然语言快速记录，生成可编辑的儿童条目草稿。
- 关键事实 API 与 UI，覆盖近期条目、任务反馈、模式、有效回应与卡住的点。
- 规则复盘决策支持：继续 / 调整 / 暂停。
- 首页小小少年提示在存在当前实验时将其包含在内。

P1.5D 已实现核心的规则手册闭环：

- 将规则实验转化为可复用的规则手册。
- 展示一个今晚行动，附话术与备选方案。
- 加入晚间三问复盘，降低每晚记录的摩擦。
- 让 AI 基于近期条目、事实、复盘与任务反馈起草手册更新，但持久变更前
  必须由用户确认。
- 让稳定的有效回应通过现有的人工确认记忆流程成为记忆候选。
- 手册记忆候选在用户确认之前保持待确认状态。

P1.5E 已实现并通过其本地运行时 Gate：

- 针对同一个 2 岁规则建立主题的周度规则复盘。
- 将完整一周的被许可条目、任务反馈、每日复盘、当前实验与手册汇总为
  可编辑的周度决策。
- 持久化用户确认的周度快照，然后让用户分别独立确认下周任务、
  手册/实验变更与记忆候选。
- 周度证据使用反馈完成时间而非来源复盘日期；保留手册/实验快照，使
  历史草稿无法覆盖更新的工作方法。
- 只有稳定化结论可以创建周度记忆候选；暂停与稳定化操作仍是显式的
  用户指令。
- 范围内不包含通知、协作、新的儿童主题、后台任务与新基础设施。
- PostgreSQL Flyway V7、API/浏览器 Gate 以及桌面/移动端视觉 QA 已在
  本地 Fake AI 下通过。Docker Compose PostgreSQL、API/Web 镜像与健康 Gate
  已于 2026-08-09 通过；真实 DeepSeek 与 AI 网关保护链已于 2026-08-11 复验通过。

P1.6A 已实现并通过本地 Gate 验证；7 天自用试用仍在进行中：

- 为小小少年扩展一个相邻的 2 岁议题：规则冲突后的情绪共同调节与修复，
  但不扩展为诊断或通用育儿问答产品。交付的闭环为：事件 -> AI 草稿 ->
  已确认复盘 -> 已确认任务 -> 反馈证据。
- 复用日志、已确认任务草稿与任务反馈；不加入协作、通知、新基础设施
  或独立页面。

P1.7 与 P1.8 的实现现在已进入代码库：

- 让已有的儿童手册、复盘、任务反馈与已确认家庭记忆在类似育儿决策
  发生的时刻可用。
- 第一个切片中检索保持基于 PostgreSQL/应用层实现；不引入 pgvector 或
  新基础设施。
- 决策草稿展示来源，且在创建任务之前仍需用户确认。
- P1.8 将其扩展为可回放的决策会话：任务确认时存储由服务端重建的最小
  来源快照；下一次相似检索最多展示三条历史行动，含执行状态、儿童回应
  与家长判断。
- 决策会话仅在任务确认时持久化；未确认的 AI 草稿不会成为长期家庭数据。
- 继续与调整都会重新生成可编辑的任务草稿；调整要求填写结构化理由，并
  保留与上一次会话的关联。
- Maven 测试、TypeScript、生产构建以及桌面/375px Fake API 浏览器检查
  均已通过。2026-07-29 本地 API 通过 SSH 隧道连接远程 PostgreSQL 18.4，
  Flyway 成功应用 V1→V10；Flyway 的 PostgreSQL 17 支持警告已记录。
  完整的 P1.8 回放业务流程与 7 天自用试用仍在进行中。

更宽泛的 P1.5 家庭 AI Copilot 方向仍属于后续范围：

- 用于自然语言家庭指令的 AI 收件箱 / 命令栏。
- 家庭事件、更宽泛的清单分类与今日计划。
- 家庭偏好与轻量记忆上下文，用于更好的规划。

P1.9 已在非数据库范围内实现：

- 现有仅支持任务的 AI 收件箱现在恰好支持一种新对象：用户确认的家庭
  准备清单。
- 第一个行动草稿联合体为 `task | list | question`；一条输入最多生成
  一个草稿。
- 已确认清单支持手动创建、条目编辑与勾选、自动完成、重开与归档，位于
  兼容的 `/tasks` 路由，现在展示为家庭计划。
- AI 草稿确认对任务与清单均是幂等的。行动草稿上下文仅限当前输入、
  本地日期/时区以及成员显示名/角色。
- 事件、提醒、偏好、例行事项、膳食计划与多对象计划仍在范围之外。
- Maven 测试、TypeScript、生产构建以及桌面/375px Fake API 浏览器检查
  均已通过。真实 PostgreSQL V9 -> V10/API Gate 于 2026-07-29 通过远程
  PostgreSQL 18.4 验证，带有 Flyway 兼容性警告；7 天 P1.8/P1.9 自用
  证据仍在进行中。

当前活跃的实施与自用需求为
`docs/requirements/2026-07-24-p1-8-family-decision-replay.md` 和
`docs/requirements/2026-07-25-p1-9-ai-inbox-family-checklists.md`。

P1.10 已实现并作为旅行优先的家庭计划扩展验证通过：

- 在兼容的 `/tasks` 界面中保存一次行程的标题、目的地、日期范围、
  家庭成员、备注与敏感度。
- 添加带日期的日程记录，时间、地点与备注可选，在行程内保持稳定排序。
- 支持进行中、已完成与已归档生命周期；已完成的行程可以重开，已归档
  行程保持只读。
- 该切片保持手动且不依赖云端。AI 规划、预订、费用、地图、提醒、
  日历同步与自动清单关联仍在范围之外。
- Maven/TypeScript/生产构建、真实 PostgreSQL V10 -> V11/API 生命周期
  以及桌面/375px 浏览器检查于 2026-07-30 通过。

已交付的需求为
`docs/requirements/2026-07-30-p1-10-family-travel-plans.md`。此前的
`docs/requirements/2026-07-29-p1-10-family-time-anchors.md` 提案已被取代。

P1.11 已实现并作为第一个旅行跟进验证通过：

- 一个行程可以显式关联多个已有的或新建的准备清单；一个清单最多属于
  一个行程。
- 在行程内创建手动清单并关联是一个事务。重复同一关联是幂等的，而
  跨行程的所有权冲突会被拒绝。
- 行程卡片展示轻量的清单进度，并可在家庭计划中打开完整清单，目标项
  优先置顶并高亮。
- 解除关联、完成或归档行程不会删除、归档或以其他方式改变清单生命周期。
  已完成与已归档行程保留只读摘要。
- 该切片保持手动且不依赖云端；未引入 AI 生成条目、模板、提醒、外部
  同步或新基础设施。
- Maven/TypeScript/生产构建、远程 PostgreSQL V11 -> V12/API 生命周期
  以及桌面/375px 浏览器检查于 2026-07-30 通过。Gate 数据与临时数据库
  角色在验证后已删除。

已交付的需求为
`docs/requirements/2026-07-30-p1-11-trip-preparation-lists.md`。

P1.12 已实现，作为 2026-08-06 审计之后的第一个发布就绪跟进：

- 云端 AI 许可按家庭存储在 `family_settings`（V13）中，可在设置页面
  运行时切换；环境变量仅作为初始默认值。全部六个 AI 服务实时读取该开关。
- `GET /api/v1/export/full` 将每张表导出为一份可移植的 JSON 文档；
  每月 Markdown 导出保持不变。
- `POST /api/v1/families/me/data-deletion` 在经过所有者密码与输入确认
  校验后，不可逆地清除全部家庭业务数据，保留一个空的家庭外壳。
- 已交付的需求为
  `docs/requirements/2026-08-06-p1-12-data-management-privacy.md`。

P1.14 交付了产品计划中的家庭周报：

- 新增 `/report` 页面与 `com.familyos.report` 模块：按周手动生成报告，
  结合本地统计（日志天数/条目数、已完成/已跳过任务、已确认记忆、儿童
  规则复盘）与仅在运行时云端许可允许时生成的 AI 叙述。
- 报告按 (family, week_start) 持久化，重新生成时覆盖；week_start 始终是
  按家庭时区计算的周一。无后台任务。
- V14 `family_weekly_reports`；该表已纳入全量导出与全量删除流程。
- 已交付的需求为
  `docs/requirements/2026-08-07-p1-14-family-weekly-report.md`。

P1.15 增加了家庭时间线：

- 新增 `/timeline` 页面与 `com.familyos.timeline` 模块：一个只读的
  UNION ALL 投影，将日志、已确认记忆、行程、周报与儿童规则复盘统一为
  一条倒序信息流。
- 复合不透明游标分页（每页 50 条，服务端上限 100）与服务端类型过滤；
  兼容旧日期参数，避免同日同类条目在翻页时丢失；每条条目链接回其所属
  界面。无新表，无 AI。
- 已交付的需求为
  `docs/requirements/2026-08-07-p1-15-family-timeline.md`。

## C 端小程序第一期（2026-08-21 立项；2026-08-24 审计后整改中）

- 面向家庭成员的微信小程序 C 端（`apps/miniapp`，Taro 4 + React +
  TypeScript），后端新增平台中立账号身份、成员授权白名单、一次性
  邀请码与只追加操作事件；ADR 与需求见 `docs/adr/0002-c-end-taro-wechat-adapter.md`
  与 `docs/requirements/2026-08-21-c-end-phase1-core-loop.md`。
- 第一期只交付认证、身份与核心闭环（记录、回顾、计划、记忆候选、我的）；
  提醒编辑、消息中心、订阅授权与渠道投递归第二期。
- C 端功能由 `FAMILYOS_C_END_ENABLED`（默认 `false`）隔离，关闭时既有
  Web/API 部署行为不变；Web 通过常驻的 `GET /api/v1/features` 获取
  可用性，关闭时不请求、不渲染邀请码区块。
- Web 端唯一计划内可见变化是 Owner 设置页新增“家庭邀请码”区块。
- 2026-08-24 状态：**整改中，不可签收**。同日审计
  （`docs/audits/2026-08-24-c-end-phase1-implementation-audit.md`）
  判定 M2/M3 主体完成、M1/M4 部分完成、M5 未完成，并给出
  CEND-AUD-001~009 整改清单。代码侧整改（日期确定性、功能开关、
  任务终态保护、今日页候选区、历史筛选、429 冷却、转发头信任边界、
  网关配置机制与页面级测试）已完成；Docker 恢复后 Testcontainers、双开关
  实机走查与 Owner/C 端冒烟已于 2026-08-24 通过，整改提交已合入
  `main`（`e403df9`）。等待 Owner 补充外部条件后继续：正式网关域名/
  合法域名/可验收 AppID、微信开发者工具 W/V 验收与真实
  `code2session` 验证。
- miniapp 自动化现为 16 个测试文件 80 个 vitest 用例（含关键页面状态
  测试），接入 `CI=true pnpm verify`；`scripts/c-end-smoke.sh`（C 端
  API 冒烟，`pnpm c-end:smoke`）待同一候选提交重新执行。
- 阶段性实现差异（已记入验证记录）：tabBar 为 text-only（无 PNG 图标）；
  计划页仅显示待执行任务（member 白名单不含 completed 查询）；
  记录标签使用服务端枚举（育儿/伴侣/老人/冲突/记忆/健康/其他）。
- 2026-08-26 UI 还原度审计归档于
  `docs/audits/2026-08-26-c-end-phase1-ui-design-fidelity-audit.md`
  （CEND-UI-001~013）。同日 PRODUCT.md 升级为 impeccable 新版产品记录。
  整改于 2026-08-27 全部完成（除 CEND-UI-009 待 Owner 决策）：
  - P1：001 分段/日条带回归原型白色滑块；002 全量读屏语义
    （aria-role/label/checked/disabled、dialog/alertdialog 弹层）。
  - P2：003 今日页分组标签安静化；004 时段问候+称呼；
    005 记录页渐进展开摘要行（修复静态"已选择"文案）；
    006 详情页中文日期；007 移除死文本"详情›"。
  - P3 与工具链：008 H5 构建损坏根因为 Taro H5 默认
    terser `output.quote_keys=true`，经项目配置覆盖修复并新增
    `scripts/dist-syntax-gate.sh` 产物语法门槛（H5 13 / weapp 16 个 JS
    全部通过）；010 重置登录态改长按页脚彩蛋；011 跳过并入反馈 sheet
    双动作（行内常驻跳过移除，`FeedbackSheet` 契约改为
    `onSubmit(feedback, action)`）；012 NavBar 不再渲染重复居中标题
    （title 仅保留给读屏返回名）；013 新增 `--font-scale` 字号缩放
    （微信 fontSizeSetting，上限 1.25），覆盖标题与长文阅读字号。
  - vitest 80 → **83 用例**；lint/typecheck/test、双目标构建与
    Impeccable 检测全部通过。CEND-UI-009 已于 2026-08-27 经 Owner
    决策关闭：家内无 iOS ≤ 14 旧设备，支持底线 iOS ≥ 14.5
    （browserslist 同步更新），真机验收矩阵见 CEND-AUD-008（至少一台
    iOS ≥ 14.5 与一台 Android XWeb 真机，含读屏播报抽测）。UI 侧
    审计项全部关闭，签收阻塞仅剩 CEND-AUD-008 外部条件。
