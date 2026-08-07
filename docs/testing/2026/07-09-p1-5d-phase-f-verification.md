# P1.5D Phase F 验证

日期：2026-07-09

范围：

- 基于剧本的成长记忆候选。
- `child_rule_playbook` 记忆候选来源类型。
- `/child` UI 中生成剧本记忆候选的操作。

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
- Flyway 在本地应用了 `V6__child_rule_playbook_memory_source.sql`，schema
  达到版本 6。
- 未运行 Docker 验证。

API smoke：

- 使用已有的 Gate 主题 `Gate睡前规则-1783563744041` 和当前剧本 `id=1`。
- 调用了 `POST /api/v1/child/playbooks/1/memory-candidates`。
- 验证了创建了一条待确认候选，包含：
  - `sourceType=child_rule_playbook`
  - `sourceId=1`
  - `status=pending`
  - `sensitivityLevel=normal`
  - 存在来源 journal id

浏览器 Gate：

- 登录后加载 `/child`，当前剧本可见。
- 点击了 `沉淀记忆候选`。
- 验证了成长记忆候选面板显示：
  - 标题以 `规则剧本沉淀：` 开头
  - 候选内容由剧本的行动/脚本/兜底方案生成
  - `确认记录` 和 `不记录` 操作
- 未检测到框架错误遮罩。
- 控制台 `error`/`warn` 日志为空。

备注：

- 生成的候选保持待确认状态，仍需人工确认后才会成为长期家庭记忆。
- 浏览器 `domSnapshot()` 在当前 Browser 运行时仍不可用，因此验证使用
  只读 DOM 求值加 locator 交互和截图证据。
