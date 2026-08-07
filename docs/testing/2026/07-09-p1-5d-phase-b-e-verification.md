# P1.5D Phase B-E 验证

日期：2026-07-09

范围：

- Phase B 当前规则剧本 API。
- Phase C 剧本草稿生成 API 与提示词。
- Phase D 晚间 3 问复盘草稿 API 与提示词。
- Phase E 最小化 `/child` 规则剧本工作台 UI。
- 首页小小少年提示现在优先使用进行中的剧本与今晚行动。
- 新 B-E 流程的 API smoke 与浏览器 Gate。

运行的命令：

```bash
mvn -q -DskipTests compile
mvn -q test-compile
./node_modules/.bin/tsc -p packages/types/tsconfig.json --noEmit
./node_modules/.bin/tsc -p apps/web/tsconfig.lint.json --noEmit
git diff --check
```

结果：

- 以上命令全部通过。
- 未运行 Docker 验证。
- 在 `18080` 上重启后端后 API smoke 通过。
- 浏览器 Gate 在内置 Browser 的 `http://localhost:3000/child` 上通过。

通过编译/类型检查验证的已实现行为：

- `GET /child/topics/{topicId}/playbooks/current`
- `POST /child/topics/{topicId}/playbooks`
- `PATCH /child/playbooks/{id}`
- `POST /child/playbooks/{id}/archive`
- `POST /child/topics/{topicId}/playbook-drafts/from-review`
- `POST /child/topics/{topicId}/evening-review-drafts`
- `/child` 通过类型化 API 调用渲染剧本、今晚行动、可编辑剧本草稿和
  晚间 3 问编写器。

API smoke：

- 使用已有的 Gate 主题 `Gate睡前规则-1783563744041`（`topicId=2`）。
- 从最新复盘/当前实验生成了一条剧本草稿。
- 将该草稿保存为进行中的剧本 `id=1`，`version=1`。
- 验证了 `GET /playbooks/current` 返回已保存的剧本。
- 生成了晚间复盘草稿，包含：
  - `decisionSuggestion=continue`
  - 存在记录草稿
  - 存在剧本更新草稿

浏览器 Gate：

- 登录后加载 `/child`，URL 为 `http://localhost:3000/child`，标题为
  `FamilyOS`。
- 页面非空并显示了：
  - 当前规则剧本
  - 今晚行动
  - 晚间 3 问
  - 已有的事实/复盘/记忆面板
- 未检测到框架错误遮罩。
- 控制台 `error`/`warn` 日志为空。
- 在晚间 3 问中输入文本并点击了 `生成复盘草稿`。
- 验证了：
  - `记录草稿已放入下方表单`
  - `剧本更新草稿`
  - `应用到剧本` 按钮可用
  - `保存记录` 按钮可见
- 未保存浏览器生成的记录，也未应用浏览器生成的剧本更新；随后刷新页面
  以清除未保存状态。

浏览器备注：

- 浏览器 `domSnapshot()` 在当前运行时仍然报错
  `TypeError: o.incrementalAriaSnapshot is not a function`，因此浏览器
  Gate 使用只读 DOM 求值加 locator 交互和截图证据。

已知剩余工作：

- Phase F 基于剧本的记忆候选。
- 针对剧本归属、单一进行中约束和提示词上下文的更深入后端单元测试。
- 移动端视口验证。
