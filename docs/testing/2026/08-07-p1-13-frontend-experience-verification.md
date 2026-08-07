# P1.13 前端体验加固验证 — 2026-08-07

范围：来自
`docs/audits/2026-08-06-release-readiness-audit.md` 前端发现的
纯体验修复：B1/B2、H1–H7、M2/M7。工具链（ESLint/CI/e2e）有意排除在外。

## 已交付

- **统一查询状态（B1）**：新增 `components/ui/query-state.tsx`
  （加载中 / 带重试的错误卡片 / 空态 / 内容）。已接入首页
  （今日+逾期任务、近期日记、记忆候选、7 天 chips）、任务页
  （`TaskSection` 新增 `isLoading`/`error`/`onRetry`，
  不再出现空态闪烁）、记忆页、出行面板（4 个查询）以及
  小小少年页（话题、记录时间线、事实、AI 回顾、每周回顾）。
- **路由兜底（B2）**：`app/(app)/error.tsx`（重试 + 回首页）、
  `app/not-found.tsx`（中文 404）、`app/(app)/loading.tsx`。
- **登录错误分类（H7）**：`NETWORK_ERROR` / `UNAUTHORIZED`
  （透传后端消息，含锁定提示文案）/ 通用 500 消息。
- **孩子成员引导卡片（H5）**：当不存在孩子成员时，`/child` 显示
  引导卡片并链接到 /settings（以查询成功为门槛，不闪烁）。
- **云端许可三态（H6）**：AI 收件箱与首页侧边栏在许可查询
  未决时显示「权限读取中/权限读取失败」并禁用提交；查询失败
  不再渲染为「已允许」。
- **动态孩子年龄（H4）**：`lib/date.ts` 中的 `formatAge()`；
  硬编码的「2 岁」已移除。
- **家庭时区的「今天」（H3）**：`todayIsoInZone()`；用于小小少年页的
  周计算与 playbook 任务日期。首页无需改动 ——
  服务端已按家庭时区计算今日/逾期。
- **键盘焦点（H1）**：为
  `.button/.chip/.task-tab/.icon-button/.select` 提供全局
  `:focus-visible` 轮廓。
- **aria-label（H2）**：日记编辑/删除图标按钮、小小少年 AI 回顾
  刷新按钮。
- **枚举文案（M2）**：敏感级别与任务状态在审计标记的所有位置
  通过 `sensitivityLabel()`/`taskStatusLabel()` 渲染。
- **确认模式（M7）**：日记与记忆删除中的 `window.confirm`
  已替换为 sonner 确认 toast。

## 检查

- `pnpm --filter @family-os/web typecheck`：干净通过（0 错误）。
- `CI=true pnpm verify`：tsc lint、Next.js 生产构建、`mvn test`（183
  个全绿，未传 `-Dapi.version` 时跳过 17 个依赖 Docker 的测试）、
  JAR 打包、冒烟语法 —— **全部通过**。
- 本切片无后端改动；Maven 测试套件未触碰。

## 手动 / 暂缓项

- 建议在下一次自用会话进行浏览器走查：首页/任务/记忆/出行/小小少年页
  在 API 不可用时的错误卡片；401/500/离线场景下的登录；/child 引导
  卡片；375px 下的确认 toast。
- 按计划暂缓：ESLint/CI/e2e、CSP 头、Docker 构建参数、
  深链闪烁（M6）、PWA PNG 图标。
