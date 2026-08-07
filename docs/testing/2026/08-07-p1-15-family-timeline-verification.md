# P1.15 家庭时间线验证 — 2026-08-07

范围：`docs/requirements/2026-08-07-p1-15-family-timeline.md` ——
只读的统一家庭时间线（日记 / 记忆 / 出行 / 周报 / child_review）、
游标分页、类型筛选。

## 自动化检查

- `TimelineServiceTest`（Testcontainers）：五种夹具类型按正确的
  日期降序合并（同日期时按类型名打破并列）；类型筛选正确限定结果；
  `before` 游标分页无缺口、无重复，且 `hasMore` 准确。夹具日期使用
  独立的 2020 年窗口，因为 jdbc:tc 容器数据库在每个 JVM 内共享。
- `TimelineControllerUnitTest`：未知类型 → 400；limit 截断至 100；
  默认值为明天游标 + 50。
- `pnpm --filter @family-os/web typecheck`：干净通过。
- `CI=true pnpm verify`：**全部通过**（tsc、Next.js 构建、`mvn test`、
  JAR 打包、冒烟语法）。
- 使用 Docker 的完整 clean 套件：`DOCKER_HOST=unix://~/.orbstack/run/docker.sock
  mvn clean test -Dapi.version=1.44` —— 夹具隔离修复后
  196 个测试全绿（见日志）。

## 说明

- 无新增表：时间线是 UNION ALL 投影，因此 P1.12 的
  导出/删除流程无需改动。
- 条目通过后端提供的 `href` 链接到所属界面
  （`/journal?date=`、`/memory`、`/tasks?view=trips`、`/report`、`/child`）。

## 手动 / 暂缓项

- 对 `/timeline`（筛选 chips、加载更多、375px）进行浏览器走查：
  下一次自用会话。
- 情绪片段条目、任务/清单事件：有意排除，待单独评估。
