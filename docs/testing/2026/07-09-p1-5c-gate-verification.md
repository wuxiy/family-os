# P1.5C Gate 验证

日期：2026-07-09

范围：

- 本地服务启动后的 P1.5C 儿童规则闭环。
- API 闭环：主题 -> 实验 -> 记录 -> 复盘 -> 任务反馈 -> 事实 -> 记忆候选。
- 浏览器闭环：`/child` 登录态渲染与自然语言记录输入状态。

环境：

- Web：`http://localhost:3000`
- API：`http://127.0.0.1:18080/api/v1`
- PostgreSQL：本地 OrbStack 数据库，端口 `5432`
- AI：本地验证使用假响应
- 浏览器：内置 Browser，默认桌面视口

API Gate 结果：

- 创建并验证了主题 `Gate睡前规则-1783563744041`（`topicId=2`）。
- 验证了存在进行中的实验（`experimentId=1`）。
- 验证了该主题下存在一条儿童规则记录。
- 验证了事实包含一条最近记录和一条任务反馈。
- 验证了最新复盘存在（`latestReviewId=2`，`decision=continue`）。
- 验证了存在待确认记忆候选：
  - `id=1`
  - `sourceType=child_rule_review`
  - `sourceId=2`
  - `title=规则建立进展：Gate睡前规则-1783563744041`

浏览器 Gate 结果：

- `/child` 先重定向到登录页，随后用本地 owner 密码完成登录。
- 页面身份通过：URL 变为 `http://localhost:3000/child`，标题为 `FamilyOS`。
- 非空渲染通过：页面显示了小小少年、Gate 主题、当前实验、最近事实、
  AI 复盘、任务草稿和记忆候选操作。
- 框架遮罩检查通过：未检测到 Next.js 或应用错误遮罩。
- 控制台健康检查通过：没有 `error` 或 `warn` 日志。
- 交互验证通过：
  - 点击了 `添加记录`。
  - 输入了一条临时自然语言儿童规则记录。
  - 验证了 `生成结构化草稿` 从禁用变为可用。
  - 未通过浏览器提交或创建新数据。
  - 检查完成后用键盘全选/删除清除了临时输入。

备注：

- `domSnapshot()` 在当前 Browser 运行时报错
  `TypeError: o.incrementalAriaSnapshot is not a function`，因此浏览器
  检查改用只读 DOM 求值加 locator 交互。
- 未运行 Docker 验证，遵循项目规则：除非明确要求，否则 Docker 验证为
  手动进行。
- 本次 Gate 未覆盖移动端视口。
