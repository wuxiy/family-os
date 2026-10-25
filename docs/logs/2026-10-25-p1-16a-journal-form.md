# P1.16A 记录表单易用性交付

P1.16 易用性程序的第一个切片 A（记录草稿保护与表单减负）于
2026-10-25 完成实现与验证：`DailyJournalForm` 现在自动保存未提交
草稿（按日期键控、恢复与放弃均为显式动作、提交/清空时清除、编辑
模式隔离），在未选择时一键套用上次使用的成员/标签/情绪，并把冲突、
值得保存的瞬间、明天注意折叠进原生 `details`"可选补充"区（有内容
时显示已填标记，编辑/恢复时自动展开）。纯客户端变更，新增
`apps/web/lib/journal-draft.ts`，无 API/数据库/AI 参与。

验证：Web vitest 49/49（新增 2 个测试文件共 18 例）、
`CI=true pnpm verify` 退出码 0、Playwright Chromium 合成 API 的
1440/375px 浏览器检查 24/24。实施中发现并修复了组件重写时丢失
`CharacterCount` 导致的既有测试回归。证据见
`docs/testing/p1-16a-journal-draft-2026-10-25.md`，实施记录见
`docs/plans/2026-10-25-p1-16a-journal-draft-protection.md`，
设计增量见 `docs/design/app-overview.md` §20。

程序内两个行为决策：仅套用建议默认值不产生空草稿（草稿必须含
正文/补充文本或非默认开关）；用户编辑任意字段后恢复提示条隐藏，
新内容覆盖旧草稿。下一片为 C（首页今日一览补全）。
