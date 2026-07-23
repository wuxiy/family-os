# P1.7 家庭决策记忆实施验证

> 日期：2026-07-23
> 状态：已通过

## 已通过

- `mvn -q -DskipTests compile`。
- `mvn -q -Dtest=ChildDecisionServiceUnitTest,ChildRegulationServiceUnitTest test`。
- `mvn -q test`，退出码 `0`。
- `pnpm --filter @family-os/web exec tsc --noEmit`。
- `git diff --check`。
- 浏览器桌面检查：`/child` 显示“遇到类似情况？查找过去的方法”、输入框与查找按钮。
- 浏览器 375px 检查：搜索入口完整显示，无横向溢出；修复了工作台沿用桌面侧栏宽度导致的窄列问题。
- OrbStack PostgreSQL 连接成功，API 启动成功，Flyway schema version 为 `8`。
- 真实 API Gate 通过：输入“转换时又哭了”检索到情绪共调复盘，来源敏感等级保持 `private`，生成 `ai_inbox` 任务草稿；草稿阶段未自动创建任务；人工确认后创建任务、完成任务并写入 `feedbackScore=4` 与反馈备注。

## 实现覆盖

- 服务端增加家庭/孩子范围的规则剧本、规则复盘、情绪共调复盘、已确认家庭记忆和育儿任务反馈检索。
- 检索结果返回来源类型、来源 ID、摘要、日期、敏感等级和匹配原因。
- 新增 DeepSeek/Fake AI 决策草稿 prompt；草稿包含事实、可能原因、下一步行动、话术和观察点。
- 决策草稿复用现有任务确认面板，使用 `ai_inbox` 草稿来源，不自动创建任务。
- 服务端重新装配来源，不信任客户端来源列表，并保留家庭/孩子所有权校验。

## 说明

本次真实 Gate 使用 Fake AI 验证闭环、权限和任务确认边界；Maven 全套测试中的 Testcontainers 仍输出 Docker provider 诊断，但测试退出码为 `0`。
