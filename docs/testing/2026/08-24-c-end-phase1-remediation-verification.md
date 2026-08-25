# C 端小程序第一期整改复验记录（2026-08-24）

> 对象：`docs/audits/2026-08-24-c-end-phase1-implementation-audit.md`
> 整改清单 CEND-AUD-001~009 的同日复验。
>
> 提交基线：`e403df9`（`codex/release-gates-ai-reliability`，同日已快进
> 合入 `origin/main`）。
>
> 环境：macOS（darwin 25.6.0 arm64）、OrbStack Docker（本轮已恢复）、
> Postgres 17（docker compose）、JDK 21、Node 24 + pnpm 11。

## 1. 自动化

| 命令 | 结果 |
|---|---|
| `CI=true pnpm verify` | **退出码 0**（lint + typecheck + web/miniapp/types 构建 + `mvn test` + `build:api` + miniapp 测试 + 冒烟脚本语法检查） |
| `mvn test`（含全部 Testcontainers） | 245 用例，0 失败，0 跳过 |
| `CI=true pnpm --filter @family-os/miniapp test` | 16 个文件 80 用例全部通过 |
| `TZ=Asia/Shanghai / UTC / America/New_York` 三时区 miniapp 测试 | 全部通过（CEND-AUD-001） |
| `CI=true pnpm --filter @family-os/web test` | 2 个文件 12 用例通过（含设置页功能开关组件测试） |

- Taro `build:weapp` 编译成功（约 3.8s）。2026-08-24 审计快照中报告的
  `system-configuration` Rust 空对象异常未复现，判定为本机工具链瞬时
  问题，非项目问题。
- 新增集成用例（Testcontainers，实际执行）：关闭态功能开关
  （`FeatureGateDisabledIntegrationTest`）、事件回滚故障注入与混合
  Cookie/header 优先级（`CEndEventRollbackAndMixedAuthIntegrationTest`）、
  任务终态保护与并发竞争（`CEndPhase1IntegrationTest
  .taskTerminalStateProtection`）。

## 2. 实机复验（双开关 + 冒烟）

以 `.env` + Postgres（docker compose）分别启动 API 与 Web（`next dev`），
用浏览器登录 Owner 走查设置页：

- `FAMILYOS_C_END_ENABLED=false`：
  - `GET /api/v1/features` → `{"cEndEnabled":false}`；
    `GET/POST /api/v1/invite-codes` 与未知路径 → 404。
  - 浏览器走查：设置页无“家庭邀请码”区块（无成员选择/生成入口）。
  - `pnpm acceptance:smoke` 通过。
- `FAMILYOS_C_END_ENABLED=true`（local profile + 假微信 + 假 AI +
  本地 pepper）：
  - `GET /api/v1/features` → `{"cEndEnabled":true}`；
    `/invite-codes` → 200。
  - 浏览器走查：区块可见且可用——为成员“妈妈”生成邀请码（明文
    `5ZYQBU8M` 仅生成时显示一次，列表仅 `5Z…` 提示），撤销后状态变
    “已撤销”、操作按钮消失。
  - `pnpm acceptance:smoke` 与 `pnpm c-end:smoke`（15 组断言，含 429 +
    Retry-After、邀请码一次性、登出失效）在同一候选提交通过。

## 3. 已知限制与待办（需 Owner 补充外部条件）

1. 微信小程序后台合法域名与可验收 AppID；发布包以
   `TARO_APP_API_BASE=https://…/api/v1 pnpm --filter @family-os/miniapp
   build:weapp` 注入正式网关。
2. 真实 `code2session` 路径验证（`FAMILYOS_WECHAT_APPID/SECRET` +
   `FAMILYOS_WECHAT_FAKE_ENABLED=false`）。
3. 微信开发者工具 W/V 全流程验收（GATE-05/06）与每页截图留存。
4. 反向代理部署后按 `FAMILYOS_TRUSTED_PROXIES` 复核加入限流来源地址。
5. 代码审查、CI 与主线合入，回填最终提交号后再签收。

## 4. 结论

整改清单 CEND-AUD-001/002/003/007 已按关闭标准全部满足并勾选；
004/005/006/009 代码与自动化完成、余外部条件子项；008 机制就绪、
待 Owner 补充域名/AppID 后执行。整体状态：**整改完成，待微信开发者
工具与发布配置验收后签收**。
