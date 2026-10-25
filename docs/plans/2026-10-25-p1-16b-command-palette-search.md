# P1.16B 命令面板与跨对象搜索实施计划

> 日期：2026-10-25
> 状态：已完成
> 需求：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md` 切片 B

## 目标

从任意页面三次交互内到达任一家庭对象（任务/清单/旅行/记忆/记录）
或高频动作，同时保持 AI 收件箱作为唯一的自然语言入口。

## 实现

### API（`com.familyos.search`，无迁移、无新表）

1. `GET /api/v1/search?q=&types=&limit=`：只读；`q` 空白返回 400；
   `types` 白名单（task/list/trip/memory/journal，逗号分隔，去重），
   未知类型 400；`limit` 默认 20、钳制 1–50。
2. `SearchService`：JdbcTemplate 动态 UNION ALL + 应用层
   `ILIKE … ESCAPE '\'`（延续 P1.7 的 PostgreSQL/应用层检索模式）：
   - 任务：标题与描述；清单：标题与条目内容（LATERAL 取首个命中
     条目作摘要，EXISTS 语义避免一单多行）；旅行：标题/目的地/备注；
     记忆：标题与内容；记录：正文。
   - 归档对象（`status='archived'`）不进入搜索；待确认记忆候选本来
     就不在 `family_memories`，天然排除。
   - `sensitivity_level='sensitive'` 的日志命中只返回日期与
     sensitivity，title/snippet 置 null。
   - 用户输入中的 `%`/`_`/`\` 按字面匹配（escapeLike）。
   - 排序：日期倒序（NULLS LAST）、id 倒序，整体 LIMIT。
   - 家庭作用域沿用 `families.single().id()`。

### Web

3. `packages/types`：`SearchItemType`、`SearchItem`、`SearchResponse`；
   `api.get` 增加可选 `AbortSignal`（向后兼容）。
4. `lib/search.ts`：请求封装 + 客户端 href/类型标签映射（任务/清单
   /旅行 → `/tasks` 系深链，记忆 → `/memory`，记录 → `/journal?date=`）。
5. `components/shell/CommandPalette.tsx`：原生 `dialog.showModal`，
   复用"更多"菜单的焦点约束/Escape/背景点击关闭/焦点恢复模式；
   输入防抖 250ms，空查询不发请求；列表 = 快捷动作（记录今天、
   新建任务、新建清单、生成周报）+ 页面（按输入过滤）+ 搜索结果；
   ↑↓ 循环移动、Enter 导航并关闭；listbox/combobox/activedescendant
   读屏语义；敏感日志行显示"内容已隐藏"文案；搜索失败显示重试。
6. `AppShell` 挂全局快捷键：`⌘/Ctrl+K` 切换、`/`（非输入态）打开；
   桌面侧轨新增安静"搜索 ⌘K"入口；移动"更多"菜单顶部新增
   "搜索家庭内容"入口；`/tasks` 支持 `create=task` 深链打开新建
   任务表单（与既有 `create=1` 清单/旅行深链同模式）。
7. 面板不做任何自然语言理解；页脚常驻说明自然语言整理仍走首页
   AI 收件箱。无 AI 参与，云端许可关闭时功能完整。

## 验证

1. `SearchControllerUnitTest` 4 例：空 q 400、limit 默认/钳制、未知
   类型 400、types 去重解析。
2. `SearchServiceTest`（Testcontainers + 真实 PostgreSQL 17）4 例：
   跨类型命中与日期排序、敏感日志遮蔽、`_` 通配符字面匹配、
   归档对象排除。本机以
   `DOCKER_HOST=unix:///Users/wuxi/.orbstack/run/docker.sock` 运行
   （见验证记录），无 Docker 的常规 verify 按设计跳过。
3. `command-palette.test.tsx` 6 例（jsdom）：空查询零请求、结果
   与敏感遮蔽、前缀过滤、键盘导航 + Enter、失败重试、未打开不
   showModal。
4. `CI=true pnpm verify` 退出码 0。
5. Playwright Chromium + 合成 API 18/18（1440/375px）：⌘K、`/`、
   Escape、空查询零请求、结果渲染、敏感遮蔽、键盘选中、Enter
   导航关闭、`create=task` 深链打开表单、侧轨与更多菜单入口、
   无横向溢出、无页面/控制台错误。
   结果见 `docs/testing/p1-16b-command-palette-2026-10-25.md`。

## 完成定义

- 搜索纯只读，不写任何数据；待确认候选与归档对象不可搜。
- 敏感日志正文在任何搜索响应中不出现。
- P1 验收基线与 AI 收件箱语义不变。
