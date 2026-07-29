# P1.8 家庭决策回放实施验证

> 日期：2026-07-24
> 状态：非数据库 Gate 已通过；真实 PostgreSQL 连接与迁移 Gate 已通过（Flyway 对 PostgreSQL 18 有兼容性警告）；P1.8 回放业务流程与 7 天自用待完成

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

## 真实 PostgreSQL 连接与迁移 Gate（2026-07-29）

- 在开发服务器 `8.137.125.213` 通过官方 PGDG RPM 部署 PostgreSQL 18.4，
  `postgresql-18` 已启用并处于运行状态；初次验证时服务监听本机 `5432`，
  后按测试环境要求改为监听 `0.0.0.0`/`::`。
- 本地 Spring Boot API 通过 SSH 隧道连接远程数据库，Flyway 成功校验并应用
  V1→V10 迁移，API 日志确认数据库版本为 PostgreSQL 18.4。
- API 健康检查返回 200；登录、`/families/me` 和清单查询返回 200。
- P1.8 的完整回放业务闭环（反馈写入、相似回放、重复确认）仍需单独在该
  数据基线运行；本次只确认数据库连接、迁移和 API 启动 Gate。
- Flyway 提示当前版本的已测试支持上限为 PostgreSQL 17；本次 V1→V10 迁移
  实际成功，后续应升级 Flyway 或在发布前评估 PostgreSQL 17 的严格兼容性。
- 服务器本机防火墙未拦截 5432；阿里云 ECS 安全组放行入站 TCP `5432` 后，
  本地直连公网地址成功。
- 本地 API 使用 `jdbc:postgresql://8.137.125.213:5432/familyos` 直连验证，
  健康检查、登录和 `/families/me` 均返回 200。

## 待完成

- P1.8 数据库可用性与迁移 Gate 已通过；仍需运行真实 API 业务闭环：
  1. 第一次生成并确认决策任务；
  2. 写入完成/跳过结构化反馈；
  3. 第二次相似查询回放行动与结果；
  4. 重复确认相同草稿只返回原任务和原会话。
- 7 天自用指标仍待采集。
