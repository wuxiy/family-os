# P1.16A 记录草稿保护与表单减负验证 — 2026-10-25

范围：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md`
切片 A；纯客户端变更，未动 API、数据库与小程序。

## 自动化

- Web vitest：`49/49` 通过，其中新增
  `lib/__tests__/journal-draft.test.ts`（存储与实质内容判定）与
  `app/(app)/journal/__tests__/DailyJournalForm.test.tsx`
  （恢复/放弃/自动保存/提交清理/编辑模式隔离/建议套用/折叠 13 例）。
  期间发现重写组件时丢失 `CharacterCount` 导致既有
  `query-errors` 2 例失败，补回定义后复绿。
- Web ESLint、`tsc -p tsconfig.lint.json`、Next.js 生产构建通过。
- `CI=true pnpm verify` 退出码 0：Web 与小程序 lint/typecheck/build、
  Java 单测与打包、冒烟脚本语法检查全部通过（日志中的
  Testcontainers/JSON 解析 ERROR 为既有异常场景测试的预期输出）。

## 浏览器检查（Playwright Chromium + 合成 API）

生产构建 `next start`，伪造 `familyos_token` cookie 通过会话中间件，
`page.route` 合成 `/members`、`/journals` 数据，未使用真实家庭数据。
桌面 1440 与 375px 共 `24/24` 通过：

- 草稿：恢复条出现与消失、恢复后正文/成员/标签/情绪还原、补充
  内容自动展开折叠区并显示"已填"标记；放弃后存储删除、建议行出现。
- 自动保存：输入后刷新页面出现恢复提示且内容一致。
- 建议行：一键套用选中上次成员/标签/情绪，套用后隐藏；已手动
  选择时不显示；草稿提示条存在时不显示。
- 折叠区：新建默认收起，点击展开，填写后标题显示已填标记，
  再次收起后已填内容保留。
- 布局：1440 与 375px（折叠态与展开态）均无横向溢出；无页面
  错误、控制台错误与意外 API 请求。

截图与脚本保存在仓库外 `/tmp/familyos-p1-16a/`。

## 未覆盖

- Safari 与实体手机未复测（沿用既有边界）。
- 存储写满（QuotaExceeded）只做了代码路径处理，未在浏览器模拟。
- 未执行 NAS 发布；本切片随下一次发布流程上线。
