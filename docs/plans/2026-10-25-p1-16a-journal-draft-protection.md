# P1.16A 记录草稿保护与表单减负实施计划

> 日期：2026-10-25
> 状态：已完成
> 需求：`docs/requirements/2026-10-25-p1-16-web-usability-uplift.md` 切片 A

## 目标

让"记录今天"的最短路径变成一段文字加一次提交，且任何误操作
（刷新、跳转、提交失败）不丢失已写内容；同时降低重复选择的成本。

## 实现

纯客户端变更，无 API 与数据库影响。

1. 新增 `apps/web/lib/journal-draft.ts`：
   - 草稿按 `familyos:journal-draft:v1:<journal_date>` 键控存取，
     读取时校验 `journalDate` 与 `content` 形状，损坏数据返回 null。
   - 最近使用（成员、标签、情绪）存于
     `familyos:journal-last-used:v1`，读取时校验数组与元素类型。
   - `hasJournalDraftContent` 定义"值得落草稿"的实质内容：
     正文/补充文本非空，或冲突、记录人、敏感等级、AI 开关非默认。
     仅套用建议默认值不产生草稿，避免制造空草稿。
2. `DailyJournalForm`：
   - 新建模式下表单变化即自动保存草稿；编辑模式（`initialValue`）
     完全不读写草稿。
   - 存在当日草稿且表单为初始状态时，顶部显示"恢复草稿"提示条；
     恢复与放弃均为显式动作，放弃同时删除本地存储。用户一旦手动
     编辑任意字段，提示条隐藏，新内容随自动保存覆盖旧草稿。
   - 提交成功后清除当日草稿并写入最近使用；"清空"按钮一并清除
     草稿；提交失败时草稿与表单内容都保留。
   - 未选择成员/标签/情绪且存在最近使用时，表单上方显示
     "上次记录用了 …"建议行，一键套用；已有选择或草稿提示条
     存在时不显示，不自动改动用户已做的选择。
   - 冲突开关、"值得保存的瞬间"、"明天需要注意什么"折叠进原生
     `<details>` "可选补充"，主记录框保持首屏可见；折叠标题在
     有内容时显示"已填：…"标记；编辑含补充内容的记录或恢复含
     补充内容的草稿时自动展开，收起不丢失已填内容。
3. `apps/web/app/workbench.css`：新增 `.journal-draft-bar`、
   `.journal-last-used`、`.journal-optional-disclosure` 样式，
   复用既有 tokens 与 `section-enter` 入场动效（仅 opacity/transform），
   移动端降低折叠区边距。

## 行为决策

- localStorage 读取全部放在 effect/handler 中并判定
  `typeof window`，服务端渲染与 hydration 不受影响。
- 草稿随表单的日期字段移动：修改日期后，自动保存写入新日期的键。
- 存储不可用或写满时静默放弃，表单基础功能不受影响。

## 验证

1. `apps/web/lib/__tests__/journal-draft.test.ts`：存取、损坏
   数据、日期不匹配、实质内容判定（5 组）。
2. `apps/web/app/(app)/journal/__tests__/DailyJournalForm.test.tsx`：
   恢复/放弃/他日草稿不提示/自动保存与提交清理/编辑模式不落草稿/
   清空清除草稿/建议行套用与隐藏/无效成员过滤/折叠展开与标记。
3. `CI=true pnpm verify` 全绿（含 Web lint/typecheck/build、
   Java 单测与小程序测试）。
4. Playwright Chromium + 合成 API 的桌面 1440 与 375px 检查
   24/24，覆盖恢复、放弃、套用、自动保存刷新恢复、折叠展开/
   收起内容保留、两档视口无横向溢出、无页面/控制台错误。
   结果见 `docs/testing/p1-16a-journal-draft-2026-10-25.md`。

## 完成定义

- 所有自动化与浏览器检查通过；既有 `query-errors` 测试不受影响。
- 不引入新依赖、API、数据库变更或 AI 参与。
- P1 验收基线不变。
