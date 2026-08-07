# P1.14 家庭周报验证 — 2026-08-07

范围：`docs/requirements/2026-08-07-p1-14-family-weekly-report.md` ——
手动生成的家庭周报，包含本地统计与经云端许可的 AI 叙述。

## 自动化检查

- `mvn clean test -Dapi.version=1.44`（DOCKER_HOST 指向 OrbStack
  socket）：**190 个测试，0 失败，0 错误，0 跳过**。
- `CI=true pnpm verify`：tsc lint、Next.js 生产构建、`mvn test`、
  JAR 打包、冒烟语法 —— **全部通过**（verify 运行在未配置
  OrbSocket 覆盖时跳过 24 个依赖 Docker 的测试；上方的 clean 运行
  执行了它们，0 跳过）。
- 新增覆盖（`WeeklyReportServiceTest`，Testcontainers）：
  - 云端关闭 → 仅统计的报告，narrative/provider 字段为 null；
  - 云端开启 + Fake 模型 → 叙述已持久化（`deepseek`/`v1`），且
    对同一周重新生成会覆盖同一行（唯一约束生效）；
  - 周统计计入周窗口内插入的日记/任务；
  - 非周一及未来周的 `weekStart` 被拒绝并返回 `VALIDATION_ERROR`；
  - 历史记录按最新在前排序；删除可移除对应行；
  - `normalize` 拒绝空白摘要。
- P1.12 跟进：`family_weekly_reports` 现已加入
  `DataExportService.EXPORT_TABLES`、加入 `DataManagementController`
  的删除顺序，并在全部删除后断言为空。

## 环境说明

- OrbStack 夜间重启：`/var/run/docker.sock` 消失，导致
  Testcontainers 再次静默跳过 Docker 测试套件。可靠的本地调用方式为
  `DOCKER_HOST=unix:///Users/wuxi/.orbstack/run/docker.sock mvn test -Dapi.version=1.44`。
  建议将 OrbStack 的「docker.sock symlink」选项设为永久生效。

## 手动 / 暂缓项

- 使用 Fake AI 对 `/report`（周切换、生成、历史、删除、
  375px）进行浏览器走查：暂缓到下一次自用会话。
- 真实 DeepSeek 叙述质量：仍由待办中的真实模型冒烟覆盖。
