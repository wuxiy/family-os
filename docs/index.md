# FamilyOS 文档索引

FamilyOS 采用 Attractor-Guided Engineering 风格的文档布局：稳定的 Owner 文档
定义方向，带日期的需求/计划记录执行情况，日志记录决策变更的原因。

## 从这里开始

1. `context/project-context.md` - 当前项目状态。
2. `context/source-of-truth-and-precedence.md` - 冲突解决与文档归属。
3. `context/codebase-map.md` - 仓库地图与活跃模块。
4. `backlog/README.md` - 当前待办的下一步工作。

## 稳定的 Owner 文档

- `design/product-plan.md` - 产品愿景、用户、模块、路线图。
- `design/app-overview.md` - UI 方向、交互规则、设计验收。
- `architecture/system-baseline.md` - 技术架构与长期目标。
- `architecture/locus-integration.md` - Locus 家庭待办只读接入与凭证运维。
- `adr/README.md` - 长期有效的架构决策。
- `context/ai-autonomy-policy.md` - AI 隐私、确认与安全规则。
- `context/conventions.md` - 仓库与文档约定。

## 执行类文档

- `requirements/README.md` - 功能规格与需求索引。
- `plans/README.md` - 实施计划。
- `testing/README.md` - 验收记录与已知良好的检查项。
- `audits/` - 带日期的发布就绪与质量审计。
- `input/README.md` - 外部参考与原始素材。
- `logs/README.md` - 带日期的决策与工作日志。
- `operations/workstation-sso.md` - Work-OS / authentik 统一登录配置、发布与恢复。

## 当前基线

- P1 MVP 的非 Docker 路径已实现并通过验收。
- P1.5A 可执行任务是当前的执行基础：AI 建议 -> 确认后的任务 ->
  今日跟进 -> 完成/跳过反馈同步回来源建议。
- P1.5D 小小少年已在非 Docker 范围内实现：2 岁规则实验成为可复用的规则
  手册，包含今晚行动、晚间三问复盘、手册更新、任务反馈上下文，以及
  需人工确认的手册记忆候选。
- P1.5E 小小少年已实现并通过本地运行时验证：将完整一周的规则证据汇总为
  用户确认的周度决策与下周行动。
- P1.5F 仍是针对已完成的 P1/P1.5 闭环的非阻塞性自用与发布质量活动。
- P1.6A 已实现并通过本地 Gate 验证；在扩展到更多儿童主题之前，还需进行
  7 天自用试用。
- P1.8 已在非数据库范围内实现：已确认的决策可以保留来源快照、回放任务
  结果，并生成继续/调整草稿。远程 PostgreSQL 连接/迁移 Gate 已通过；
  完整的 P1.8 回放业务流程与 7 天自用证据仍在进行中。
- P1.9 已在非数据库范围内实现：AI 收件箱现在可以将一条输入路由为任务、
  准备清单或澄清提问；已确认的清单位于兼容的家庭计划 `/tasks` 页面。
  自动化检查与桌面/375px Fake API 浏览器检查已通过。真实 PostgreSQL
  V9 -> V10/API Gate 已通过，但存在针对 PostgreSQL 18 的 Flyway 兼容性
  警告；7 天自用证据仍在进行中。
- P1.10 已实现并作为旅行优先的薄切片验证通过：家庭计划现在可以保存行程
  详情与带日期的日程记录，支持完成/重开/归档生命周期，并在云端 AI 禁用
  的情况下保持完全可用。自动化验证、真实 PostgreSQL V10 -> V11/API
  生命周期以及桌面/375px 浏览器检查均已通过。被取代的一次性事件提案
  保留为历史规划输入。
- P1.11 已实现并验证通过：行程可以关联已有准备清单或以事务方式新建清单，
  展示进度、在上下文中打开目标清单，且解除关联不会改变清单生命周期。
- P1.12 增加了发布就绪的数据管理：运行时云端 AI 许可开关、全表 JSON
  导出，以及需双重确认的全量数据删除。
- P1.14 交付了承诺已久的家庭周报：按周手动生成报告，结合本地统计与
  经云端许可的 AI 叙述，按周持久化并在 `/report` 提供历史记录。
- P1.15 增加了家庭时间线：只读的 `/timeline` 信息流，统一了日志、记忆、
  行程、周报与儿童规则复盘，支持游标分页与类型过滤。
  自动化验证、远程 PostgreSQL V11 -> V12/API 检查以及桌面/375px 浏览器
  检查均已通过。
- C 端小程序第一期（Taro 4 微信小程序，ADR 0002）处于**整改完成、
  待外部条件验收**：后端身份/授权/邀请码/事件与 10 页核心闭环已落地，
  代码侧整改完成（2026-08-24 实施审计整改同日复验通过，含
  Testcontainers 与双开关走查；2026-08-26 UI 还原度审计
  CEND-UI-001~013 已全部关闭）；等待正式网关域名/合法域名/可验收
  AppID、微信开发者工具 W/V 验收与真实 `code2session` 验证后签收。
  入口：`docs/context/project-context.md` C 端章节、审计
  `docs/audits/2026-08-24-c-end-phase1-implementation-audit.md`、
  验收清单 `docs/plans/2026-08-21-c-end-phase1-acceptance-checklist.md`。
- Docker Compose 的 PostgreSQL、API、Web 构建与健康 Gate 已于 2026-08-09
  通过；2026-08-11 复验确认 AI 网关运行时限流/用量记录和真实 DeepSeek
  `deepseek-v4-flash` 冒烟均通过。
- 更宽泛的 P1.5 家庭 AI Copilot 草稿仍是未来方向，涵盖事件、更丰富的
  清单、膳食规划、偏好以及多对象自然语言操作。
- Docker 全栈健康与真实云端 Provider Gate 已完成；发布审计中的其余安全、
  数据保护、运维和自用证据仍需继续收口。
