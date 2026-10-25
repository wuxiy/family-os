# P1.16B 命令面板与跨对象搜索验证 — 2026-10-25

范围：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md`
切片 B。后端新增只读 `com.familyos.search` 模块（无迁移、无新表、
无 AI）；Web 新增命令面板与全局快捷键；`packages/types` 增加
搜索 DTO；`api.get` 支持可选 `AbortSignal`。

## Java

- `SearchControllerUnitTest`：4/4（空 q 400、limit 默认 20/上限 50/
  下限 1、未知类型 400、types 去重）。
- `SearchServiceTest`（Testcontainers PostgreSQL 17）：4/4，覆盖
  跨类型命中与日期倒序、清单条目命中摘要、敏感日志 title/snippet
  置 null 仅留日期、`_` 通配符字面匹配（ESCAPE 转义）、归档任务
  排除。**注意**：本机默认 `mvn test` 会因
  `~/.testcontainers.properties` 指向不存在的 `/var/run/docker.sock`
  而静默跳过全部 4 例；本次以
  `DOCKER_HOST=unix:///Users/wuxi/.orbstack/run/docker.sock` 显式
  运行通过（OrbStack socket）。后续含 SQL 的服务测试都应带此变量
  复核。
- `CI=true pnpm verify` 退出码 0（该路径下 Testcontainers 用例按
  `disabledWithoutDocker` 设计跳过，与既有模块一致）。

## Web

- vitest：`71/71`，新增 `command-palette.test.tsx` 6 例。过程中为
  jsdom 适配了两处：dialog `showModal` 能力检测回退（浏览器仍走
  原生模态）、`scrollIntoView` 可选调用。
- ESLint、`tsc -p tsconfig.lint.json`、Next.js 生产构建通过。

## 浏览器检查（Playwright Chromium + 合成 API）

伪造会话 cookie，合成首页与 `/api/v1/search` 数据；桌面 1440 与
375px 共 `18/18` 通过：

- 快捷键与入口：⌘K 打开、`/`（非输入态）打开、Escape 关闭、
  侧轨"搜索 ⌘K"入口、移动"更多"菜单顶部"搜索家庭内容"入口。
- 搜索行为：空查询零搜索请求；输入后结果渲染（任务标题/摘要/
  类型与日期元信息）；敏感日志行显示"内容已隐藏"且不带正文。
- 键盘流：↑↓ 移动选中（含搜索结果项）、Enter 导航到敏感记录的
  `/journal?date=…` 并关闭面板。
- 快捷动作：`新建任务` 深链 `/tasks?create=task` 打开行内新建表单。
- 布局：1440/375px 无横向溢出；无页面错误与非预期控制台错误。

截图与脚本保存在仓库外 `/tmp/familyos-p1-16b/`。

## 未覆盖

- 真实远程 PostgreSQL 的 API Gate：本切片无迁移，且 SQL 已在
  Testcontainers PostgreSQL 17 上验证；下次 NAS 发布时随真实数据
  冒烟一次即可。
- Safari 与实体手机未复测。
