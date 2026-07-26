# P1.8 家庭决策回放实施验证

> 日期：2026-07-24
> 状态：非数据库 Gate 已通过；真实 PostgreSQL API Gate 待完成

## 已通过

- `mvn -q -Dtest=ChildDecisionServiceUnitTest,TaskServiceUnitTest test`。
- `mvn -q test`，退出码 `0`；Testcontainers 因 Docker socket 不可见按既有配置跳过。
- `pnpm --filter @family-os/web exec tsc --noEmit`。
- `pnpm --filter @family-os/web build`。
- `CI=true pnpm verify`，退出码 `0`；Maven 汇总为 148 tests、0 failures、0 errors、7 个 Docker 相关跳过项。
- `git diff --check`。
- 应用内浏览器桌面 Gate：
  - `/child` 查找相似问题后显示最接近来源和两条历史行动。
  - 已执行行动区分孩子反应与家长判断；跳过行动显示“上次未执行”。
  - “继续使用”重新生成可编辑草稿。
  - “基于新情况调整”要求结构化原因，可补充观察，并显示“基于上次行动调整”。
  - 确认任务后显示成功提示，草稿在确认前不会调用任务保存。
- 应用内浏览器 1280px / 375px Gate：
  - 页面身份与内容正确，无 Next.js 错误覆盖层。
  - 控制台无相关 warning/error。
  - 两个视口均为 `scrollWidth === clientWidth`。
  - 375px 可进入任务草稿并看到负责人、敏感等级与确认路径。

## 实现覆盖

- Flyway V9 创建 `child_decision_sessions`，通过 JSONB 保存最小来源快照，并为家庭/孩子、父决策、确认键和任务关联建立约束。
- 决策草稿只在内存中保留两小时确认上下文；任务确认时服务端重新检索来源，不接受客户端来源快照。
- 任务与决策会话在同一事务中关联；确认键和任务约束提供幂等保护。
- 回放按匹配度、结果证据和时间排序，最多返回三条。
- 结构化任务反馈覆盖帮助程度、孩子反应、家长可持续性判断、调整原因与观察，同时兼容旧的 1–5 分反馈。
- 来源摘要和敏感等级可见，原始支撑片段默认折叠。

## 待完成

- 本次运行时 `127.0.0.1:5432` 无 PostgreSQL 监听；按仓库规则没有自动启动 Docker/OrbStack。
- 数据库可用后需要运行真实 API Gate：
  1. V9 migration 成功；
  2. 第一次生成并确认决策任务；
  3. 写入完成/跳过结构化反馈；
  4. 第二次相似查询回放行动与结果；
  5. 重复确认相同草稿只返回原任务和原会话。
- 7 天自用指标仍待采集。
