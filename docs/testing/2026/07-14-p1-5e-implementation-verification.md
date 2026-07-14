# P1.5E Implementation Verification

> 日期：2026-07-14
> 范围：P1.5E 每周规则复盘与下周实验，包括本地 PostgreSQL、Fake AI、浏览器 Gate 与响应式视觉 QA。

## Implemented

- Flyway V7 创建 child_weekly_rule_reviews，并扩展 task 和 memory 的来源类型。
- 周度证据只汇总完整自然周中允许 AI 分析的 child entries；关联 journal 的 ai_allowed=false 内容会被排除。
- 周度 AI 草稿、确认保存、下周任务草稿和 pending 记忆候选 API 已实现。
- 周度 task feedback 按反馈实际写入周归集，覆盖日常和周度规则任务，不再按原始复盘日期遗漏跨周反馈。
- 保存周度结论时快照当前 playbook version 和 experiment updated_at；历史草稿不会覆盖当前已变化的方案。
- /child 支持最近完整周或历史完整周的草稿、编辑保存、历史快照展开，以及任务/剧本/实验/记忆候选的独立确认动作；pause/stabilize 有明确的后续动作，记忆候选仅来自 stabilize。
- 首页在多个 topic 待复盘时只展示一个安静入口，并说明其余待复盘数量。

## Passed

- services/api: mvn -q -DskipTests compile
- services/api: mvn -q -Dtest=ChildServiceUnitTest,TaskServiceUnitTest test
- services/api: mvn -q test
- services/api: mvn -q test-compile
- packages/types: ./node_modules/.bin/tsc -p packages/types/tsconfig.json --noEmit
- apps/web: ./node_modules/.bin/tsc -p apps/web/tsconfig.lint.json --noEmit
- git diff --check
- 本地 PostgreSQL 17：Flyway V1-V7 成功执行并验证 schema 为 V7。
- 本地 API（18080，Fake AI）：完成 3 条跨日期 child entry、日常反馈、周度草稿、用户编辑并保存 stabilize 结论、下周任务草稿和确认、pending 记忆候选创建的完整链路。
- 周度结论实际包含 2 条在该自然周写入的任务反馈；重复保存同一 topic/周返回明确 400 冲突。
- 前端登录、带凭据 CORS 预检、`/child` 周度历史展开均通过；Playwright 在桌面和 375px 宽度下无控制台错误、无横向溢出、底部导航不重叠。
- Fake AI 不设置 `DEEPSEEK_API_KEY` 也可启动；设置接口仍显示 `apiKeyConfigured=false`，不会把框架占位值误判为真实云模型配置。

## Unit Coverage

- 非周一起始日期被拒绝。
- ai_allowed=false 的关联 child entry 不会进入每周复盘 prompt。
- 任务来源可以跨周，但只有本周填写的反馈进入周度证据，且按家庭时区计算周边界。
- 非 stabilize 的周度结论被拒绝创建记忆候选。
- 多 topic 都待复盘时，首页返回一个聚焦主题和准确的待复盘数量。
- 既有 playbook、task 服务单测在新增 weekly source type 后继续通过。

## Environment Limitation

- Docker Compose PostgreSQL 已正常启动并承载本次真实迁移/API Gate。API 镜像构建尝试因 Docker Hub 匿名令牌请求超时失败（`auth.docker.io` 网络超时），因此未完成 API/Web 镜像的容器级启动验证；这不是代码或 Compose 配置失败。
- Browser 插件初始化在本地 Node REPL 中因 `Cannot redefine property: process` 失败，已按前端测试指引回退到本地 Playwright 完成浏览器 Gate。
