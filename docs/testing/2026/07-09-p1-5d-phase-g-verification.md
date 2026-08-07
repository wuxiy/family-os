# P1.5D Phase G 验证

日期：2026-07-09

范围：

- P1.5D 规则剧本的非 Docker 回归路径。
- 剧本服务约束与提示词上下文的后端单元覆盖。
- Phase F 之后的编译与前端类型验证。

运行的命令：

```bash
mvn -q -Dtest=ChildServiceUnitTest test
mvn -q -Dtest=TaskServiceUnitTest test
mvn -q test-compile
./node_modules/.bin/tsc -p packages/types/tsconfig.json --noEmit
./node_modules/.bin/tsc -p apps/web/tsconfig.lint.json --noEmit
```

结果：

- 以上命令全部通过。
- 未运行 Docker 验证。
- 未运行完整 `mvn test`，因为本阶段有意在非明确要求的情况下避免 Docker
  验证。

新增的后端单元覆盖：

- `ChildServiceUnitTest#createPlaybookSupersedesExistingActivePlaybookAndIncrementsVersion`
  验证服务边界上的单一进行中剧本行为。
- `ChildServiceUnitTest#updatePlaybookRejectsMissingOrForeignPlaybook` 验证
  剧本归属/id 缺失拒绝。
- `ChildServiceUnitTest#draftPlaybookRejectsOutOfRangeEvidenceWindow` 验证
  剧本草稿输入校验。
- `ChildServiceUnitTest#draftEveningReviewRejectsFutureDate` 验证晚间复盘
  日期校验。
- `ChildServiceUnitTest#playbookDraftPromptIncludesPlaybookExperimentFactsAndTaskFeedback`
  验证提示词上下文包含当前剧本、当前实验、事实、最近记录和任务反馈。

测试环境备注：

- 在
  `services/api/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`
  新增了仅供测试使用的 Mockito 配置，使单元测试能在当前 JDK 25 环境上
  运行。
- 基于 Mockito 的单元测试期间 Mockito 仍会打印 JDK 25 self-attach 警告；
  该警告未导致目标测试失败。若需要无警告的测试输出，未来清理时可将
  Mockito 改为显式的 Maven javaagent。

引用的浏览器 Gate：

- Phase B-E 浏览器/API Gate：
  `docs/testing/2026/07-09-p1-5d-phase-b-e-verification.md`
- Phase F 剧本记忆候选浏览器/API Gate：
  `docs/testing/2026/07-09-p1-5d-phase-f-verification.md`

已知剩余工作：

- 移动端视口视觉 QA 仍未覆盖。
- Docker 验证仍为手动进行。
