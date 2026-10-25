# P1.16B 命令面板与跨对象搜索交付

P1.16 易用性程序第三片 B 于 2026-10-25 完成：Web 增加命令面板
（桌面 ⌘/Ctrl+K 与 `/` 快捷键、侧轨入口、移动"更多"菜单入口），
聚合固定快捷动作、页面跳转与跨对象搜索结果；后端新增只读
`GET /api/v1/search`（`com.familyos.search` 模块，应用层 ILIKE、
类型白名单、limit 默认 20/上限 50），归档对象与待确认记忆候选
不可搜，敏感日志命中只返回日期不返回正文。`/tasks` 新增
`create=task` 深链。面板不做自然语言理解，AI 收件箱语义不变。

验证：ControllerUnitTest 4/4；SearchServiceTest 在 Testcontainers
PostgreSQL 17 上 4/4——发现并记住一个环境事实：本机
`~/.testcontainers.properties` 指向不存在的 `/var/run/docker.sock`，
不带 `DOCKER_HOST=unix:///Users/wuxi/.orbstack/run/docker.sock` 时
Testcontainers 测试会整体静默跳过，后续含 SQL 的测试都应带此变量
复核。Web vitest 71/71、`CI=true pnpm verify` 退出码 0、
Playwright 18/18。证据见
`docs/testing/p1-16b-command-palette-2026-10-25.md`，实施记录见
`docs/plans/2026-10-25-p1-16b-command-palette-search.md`，设计
增量见 `docs/design/app-overview.md` §22。

遗留（非阻塞）：本切片无迁移，真实远程 PostgreSQL 未跑 API Gate
（SQL 已在容器 PostgreSQL 17 验证）；下次 NAS 发布随真实数据
冒烟。下一片为 D（手动清单模板，含 `family_list_templates` 迁移）。
