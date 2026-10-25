# 测试

验证记录与已知良好基线存放在这里。

当前记录：

- `p1-16-nas-release-2026-10-25.md` - P1.16 全程序 NAS 发布：72 文件
  逐文件发布、生产库 family-os V16 迁移、公网真实验收 21/21；含
  D 片 Gate 库指向的事实更正。

- `p1-16f-install-hint-2026-10-25.md` - P1.16F PWA 安装引导：
  vitest 92/92、Playwright 合成事件 11/11（语音子项悬置未实施）。

- `p1-16e-memory-review-2026-10-25.md` - P1.16E 记忆候选高效审阅：
  vitest 86/86、Playwright 14/14（键盘流与两步批量，纯前端）。

- `p1-16d-list-templates-2026-10-25.md` - P1.16D 手动清单模板：
  vitest 78/78、Playwright 11/11、Testcontainers 通过、真实远程
  PostgreSQL V15+V16 迁移 Gate 与 API 冒烟通过并完整清理。

- `p1-16b-command-palette-2026-10-25.md` - P1.16B 命令面板与跨对象
  搜索：Controller 4/4、ServiceTest 真实 PostgreSQL 4/4（需
  DOCKER_HOST 指向 OrbStack）、vitest 71/71、Playwright 18/18。

- `p1-16c-home-plan-2026-10-25.md` - P1.16C 首页今日一览补全：
  vitest 65/65、`pnpm verify` 与 Playwright 1440/375px 14/14 浏览器检查。

- `p1-16a-journal-draft-2026-10-25.md` - P1.16A 记录草稿保护与表单减负：
  vitest 49/49、`pnpm verify` 与 Playwright 1440/375px 24/24 浏览器检查。

- `web-redesign-nas-2026-10-24.md` - Web/PWA 全页改版、hydration 修复、
  NAS 定向发布与真实 HTTPS 23 项验收。

- `web-redesign-nas-2026-10-16.md` - Web/PWA 全页改版、NAS 定向发布与真实 HTTPS 页面验证。

- `2026/06-27-p1-mvp-acceptance-status.md` - P1 非 Docker 验收状态。
- `2026/07-02-maven-migration-verification.md` - Maven 迁移验证尝试。
- `2026/07-08-p1-5c-implementation-verification.md` - P1.5C 非 Docker 实现验证。
- `2026/07-09-p1-5c-gate-verification.md` - P1.5C API 与浏览器 Gate 验证。
- `2026/07-09-p1-5d-phase-a-verification.md` - P1.5D Phase A 非 Docker 实现验证。
- `2026/07-09-p1-5d-phase-b-e-verification.md` - P1.5D Phase B-E 非 Docker 编译/类型验证。
- `2026/07-09-p1-5d-phase-f-verification.md` - P1.5D Phase F 手册记忆候选验证。
- `2026/07-09-p1-5d-phase-g-verification.md` - P1.5D Phase G 后端单元测试与非 Docker 回归验证。
- `2026/07-14-p1-5e-implementation-verification.md` - P1.5E 周度规则复盘本地运行验证。
- `2026/07-23-p1-7-implementation-verification.md` - P1.7 家庭决策记忆实现与可视化验证。
- `2026/07-24-p1-8-implementation-verification.md` - P1.8 决策回放非数据库实现与浏览器验证。
- `2026/07-25-p1-9-implementation-verification.md` - P1.9 行动草稿与
  家庭准备清单非数据库实现与浏览器验证。
- `2026/07-30-p1-10-family-travel-plans-verification.md` - P1.10 出行与
  带日期行程实现、真实 PostgreSQL 及响应式浏览器 Gate。
- `2026/07-30-p1-11-trip-preparation-lists-verification.md` - P1.11 显式
  出行/清单关联、真实 PostgreSQL/API 生命周期及响应式
  浏览器 Gate。
- `2026/08-06-sa-token-security-hardening-verification.md` - 发布审计
  后端安全加固验证（Sa-Token 会话、登录锁定、CORS/cookie 外部化）。
- `2026/08-06-p1-12-data-management-privacy-verification.md` - P1.12
  运行时云端 AI 许可开关、全表 JSON 导出与全量数据删除验证。
- `2026/08-07-p1-13-frontend-experience-verification.md` - P1.13 发布
  审计前端体验修复验证（统一查询状态等）。
- `2026/08-07-p1-14-family-weekly-report-verification.md` - P1.14 家庭
  周报实现验证。
- `2026/08-07-p1-15-family-timeline-verification.md` - P1.15 家庭时间线
  实现验证。
- `2026/08-09-docker-deepseek-gates.md` - Docker API/Web 健康 Gate、
  AI 网关运行时限流/用量记录与真实 DeepSeek 冒烟结果。
- `2026/08-22-c-end-phase1-verification.md` - C 端小程序第一期实施
  验证（miniapp 构建与单测、Java 226 测试、Owner 基线与 C 端 API 冒烟；
  微信开发者工具走查待执行）。
- `2026/08-24-c-end-phase1-remediation-verification.md` - C 端第一期
  审计整改复验（CEND-AUD-001~009）：整体整改完成，待微信开发者
  工具与发布配置验收。

已知命令：

```bash
# 构建与单测（Web+小程序 lint/类型检查/构建 + Java 单测/打包 + 小程序单测 + 冒烟脚本语法检查）
CI=true pnpm verify

# 验收冒烟（要求运行中的 API）
pnpm acceptance:smoke

# C 端 API 冒烟（要求 API 以 local + FAMILYOS_C_END_ENABLED=true + 假微信模式启动）
pnpm c-end:smoke
```

除非明确要求，Docker 验证为手动执行。
