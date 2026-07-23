# FamilyOS P1.6A 情绪共调与规则冲突修复实施计划

> 日期：2026-07-22
> 状态：Implemented（Gate / 自用试验待执行）
> 需求：`docs/requirements/2026-07-22-p1-6a-child-emotion-co-regulation.md`
> 目标：在不扩大为泛育儿或医疗模块的前提下，交付一个可确认、可反馈的情绪共调行动闭环。

---

## 0. 实施原则

- 复用 journal、task、AI permission、family ownership 和 draft-confirmation 边界。
- 新增情绪领域 records/repositories，不让 `ChildGrowthEntry` 承担不匹配的字段语义。
- 保持 Maven、Spring Data JDBC、Flyway、PostgreSQL、Next.js 与共享 TypeScript DTO，不增加基础设施。
- DeepSeek 为默认 provider；Fake AI 必须提供确定、可断言的安全草稿。
- 禁止诊断性语言；prompt 与输出归一化必须把事实、可能解释与行动分开。

## 1. Phase A - 数据模型与共享契约

1. 新增 Flyway migration：`child_regulation_episodes`、`child_regulation_reviews`，并为 family/date、child/date、review task source 建索引与约束。
2. 扩展 task source type 和唯一来源任务约束，增加 `child_regulation_review`。
3. 新增 Java records、repository 和 TypeScript DTO：episode、review、draft、evidence coverage、request。
4. 更新 `docs/context/codebase-map.md`，标明 `com.familyos.child` 的 regulation 子域。已完成。

验收：空库迁移、Maven compile/test-compile、共享类型检查通过；跨家庭读取和同 review 双任务创建均被拒绝。

## 2. Phase B - 事件记录与证据装配

1. 在 `ChildService` 或一个窄的 regulation collaborator 中实现 episode 创建、读取与所有权校验。
2. 创建 episode 时复用 `JournalService`，将隐私、AI 许可和敏感等级留在 journal；结构化字段只保存观察。
3. 装配最近 14 天证据：允许分析的 episodes、关联 rule playbook 的轻量上下文、以及本域任务反馈。
4. 对不足证据、未来日期、错误 child member、无效 intensity 进行明确 validation。

验收：一次写入原子地创建 journal + episode；私有 journal 不出现在证据或 prompt 文本中。

## 3. Phase C - AI 草稿、确认复盘与任务反馈

1. 新增 `child-emotion-co-regulation/v1.st` prompt，强制 JSON 输出事实、可能触发、连接话术、边界话术、修复动作、观察点、置信度与缺失证据。
2. 提供 Fake AI 输出，低证据与高强度样本均可单测。
3. 实现草稿、确认 review、历史列表和 task draft API；服务端重新装配 sources。
4. 扩展 `TaskService`/repository，使本域任务完成或跳过后的反馈进入下一次 evidence，按反馈写入时间计算窗口。
5. 对高强度/反复困难仅返回中性关注提示；不存储或展示诊断标签。

验收：草稿不写库，保存 review 不创建任务，任务确认后可回流反馈，且 AI permission 和 source ownership 覆盖测试。

## 4. Phase D - `/child` 体验

1. 在现有 child header 添加稳定宽度的 `规则建立` / `情绪共调` segmented control；默认规则建立，保留当前 topic 状态。
2. 新增 EmotionRegulationSection：快速记录、近期事实、草稿编辑、确认后的任务动作和历史 review。
3. 复用 TaskDraftConfirmPanel、错误提示、云权限可见性和任务反馈文案；不新增 modal 或新侧栏页面。
4. 以 Impeccable craft 复核桌面/移动排版、长文本、空状态和高强度提示。

验收：用户能从事件到任务确认完成全流程；规则建立页面不回归；375px 无溢出、按钮不重叠。

## 5. Phase E - 验证与真实试用

1. 后端单测：权限过滤、source ownership、低证据、高强度措辞、task 一对一和跨周反馈时间。
2. TypeScript 检查、Maven 测试、diff check。
3. 本地 PostgreSQL/Fake AI API + 浏览器 Gate：创建 5 个跨日期事件，生成/编辑/保存 review，确认任务并写反馈，再生成第二次草稿。
4. 以真实 DeepSeek 做一次手动质量冒烟，不将内容或 key 写入 Git。
5. 完成 7 天匿名自用试验，再决定是否进入 P1.6B 情绪模式回顾或转向下一个唯一领域。

验收：所有 P1.6A requirement 验收项和测试记录完成；Docker 仍按项目约束手动验证。

## 6. 完成记录

- Phase A-D 已于 2026-07-23 实现：V8 migration、后端 API、AI 草稿、任务来源反馈与 `/child` 分段界面。
- 后端 `mvn compile` 和 `TaskServiceUnitTest` 已通过；完整 Maven 套件中的 Docker/Testcontainers 集成测试未执行通过，因为当前环境没有 Docker socket，符合人工 Docker 验证约束。
- 前端 typecheck 待本地 pnpm 依赖恢复后执行；当前环境无法访问 npm registry，未改动 lockfile。
