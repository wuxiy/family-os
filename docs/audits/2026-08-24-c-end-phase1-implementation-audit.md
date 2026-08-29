# C 端小程序第一期实施完成情况审计

> 审计日期：2026-08-24
>
> 审计对象：`docs/plans/2026-08-21-c-end-phase1-implementation-plan.md`
>
> 审计基线：`codex/release-gates-ai-reliability`，提交 `4b29db4`
>
> 对比基线：`origin/main`，提交 `ccf3196`
>
> 当前结论：**代码整改完成（2026-08-24 同日）；待微信开发者工具/正式域名
> 等外部条件后签收**。执行记录见 §7。

本文用于逐项修复和关闭 C 端小程序第一期的实施差距。审计只核对计划、
实现、测试和验收证据，没有修改产品实现或既有验收勾选状态。

## 0. 2026-08-24 整改执行摘要

同日按 §5 建议顺序完成 CEND-AUD-001~007、009 的代码与自动化整改，
并在 Docker 恢复可用后完成 Testcontainers、双开关实机走查与两组冒烟：

- miniapp vitest：43 → **80 用例**（16 个文件），含 8 个页面的页面级
  状态测试与 429 冷却倒计时；Asia/Shanghai、UTC、America/New_York
  三个时区全部通过。
- API：新增 `FeatureController`（/features）、任务终态 CAS 保护
  （`TASK_TERMINAL_STATE` 409）、`ClientIpResolver`（可信代理边界），
  `NoResourceFoundException` 归一化为 404；Java 单测 + Testcontainers
  集成（含新增回滚故障注入、混合 Cookie/header、任务终态并发用例）
  全部实际执行且通过。
- 实机：`FAMILYOS_C_END_ENABLED=false/true` 分别启动 API——关闭时
  `/features=false`、`/invite-codes` 404、Web 设置页无邀请码区块、
  Owner 基线冒烟通过；开启时（local + fake）区块可用（列表/生成/撤销
  实测）、Owner 冒烟与 C 端 API 冒烟在同一候选提交通过。
- Taro `build:weapp` 本轮编译成功（3.84s），审计快照中报告的
  `system-configuration` Rust 异常未复现，判定为本机工具链瞬时问题。
- 整改提交已合入主线（`main` 快进至 `e403df9`，2026-08-24）。仍待
  Owner 补充外部条件：微信后台合法域名、可验收 AppID、真实
  `code2session` 验证与微信开发者工具 W/V 验收（CEND-AUD-008）。

## 1. 总体结论

C 端第一期已经完成主要代码落地：后端身份与成员授权、邀请码、活动事件、
Taro 小程序骨架、10 个页面、Owner Web 邀请码区块和 C 端 API 冒烟脚本均已
存在。但当前实现仍不满足计划中的“实施完成并签收”标准：

1. 当前 miniapp 自动化测试为 **41/43 通过，2 个失败**，历史
   `GATE-01` 不能继续视为有效。
2. 默认关闭 C 端时，Web 设置页仍无条件访问并展示邀请码功能，与“既有
   Web/API 行为不变”冲突。
3. 任务完成/跳过缺少终态幂等或冲突保护；今日页、记录历史页未完整实现
   M4 约定的数据组合和筛选契约。
4. M5 要求的关键自动化证据不完整，微信开发者工具和视觉验收尚未执行。
5. 发布网关仍固定为 localhost，文档却已宣称 M1–M5 全部完成。

验收清单现有 **38 项已勾选、63 项未勾选**。因此当前更准确的状态是：
**M2/M3 主体完成，M1/M4 部分完成，M5 未完成。**

## 2. 里程碑完成度

| 里程碑 | 审计判断 | 主要依据 |
|---|---|---|
| M1 文档与决策 | 部分完成 | ADR、需求和上下文已新增；实施计划仍为“待实施”，backlog 仍为“进行中”，`docs/index.md` 未形成 C 端当前基线入口，架构文档仍有冲突的 Expo 残留 |
| M2 后端认证、身份与授权 | 主体完成，有阻断缺口 | V15、认证、邀请码、白名单、活动事件和导出/删除已落地；任务终态保护、混合会话和事务回滚证据不足 |
| M3 Taro 小程序骨架 | 主体完成，有发布缺口 | 10 页、平台适配、Storage、请求封装和 workspace 已落地；正式网关/AppID/合法域名未配置 |
| M4 核心闭环页面 | 部分完成 | 主流程页面均存在；今日页缺记忆候选组合，记录历史页未按计划使用 recent-days 与 from/to 筛选 |
| M5 验证与收尾 | 未完成 | 当前测试失败，页面级自动化、混合会话、事件回滚证据不足，GATE-05/06 尚未执行 |

## 3. 当前复验快照

### 3.1 自动化

- `CI=true pnpm --filter @family-os/miniapp test`：失败；7 个测试文件中
  2 个失败，43 个用例中 41 个通过、2 个失败。
- 失败用例：
  - `src/lib/__tests__/date.test.ts`：`dayGroupLabel 今天/昨天/更早`；
  - `src/lib/__tests__/journal.test.ts`：`按日期倒序、组内按创建时间倒序`。
- 当前环境执行完整 `CI=true pnpm verify` 未得到绿色结果；除上述测试失败外，
  Taro `build:weapp` 在本机触发 `system-configuration` Rust 空对象异常并卡住。
  该构建异常需在修复后重新确认是本机工具链问题还是项目问题，不能用历史
  2026-08-22 记录代替当前 Gate。
- 当前环境 Java 测试无失败，但 Docker 不可用导致 Testcontainers 用例跳过；
  `CEndPhase1IntegrationTest` 的 6 个集成用例本轮未实际运行。

### 3.2 历史证据

- `docs/testing/2026/08-22-c-end-phase1-verification.md` 记录当日
  `CI=true pnpm verify`、Owner 冒烟和 C 端 API 冒烟均通过。
- 同一记录明确说明微信开发者工具 `GATE-05/GATE-06` 未执行、页面级组件
  渲染测试未纳入 vitest、真实微信登录未验证、请求网关仍为 localhost。
- 历史证据可保留，但任何实现修复后都必须按本文的关闭标准重新执行相关 Gate。

## 4. 整改清单

以下项目按建议修复顺序排列。每项只有在“完成标准”和“复验”全部满足后
才能勾选；仅修改代码、没有新增或更新证据，不算关闭。

### [x] CEND-AUD-001 修复日期分组的非确定性测试与实现

**优先级：P0（当前 GATE-01 阻断）**

证据：

- `apps/miniapp/src/lib/date.ts:36-44` 的 `dayGroupLabel(iso, today)` 虽接收
  `today`，但“昨天”仍使用 `Date.now()` 计算。
- `apps/miniapp/src/lib/__tests__/date.test.ts:28-31` 固定传入
  `2026-08-22`；系统日期不是 2026-08-22 时结果失败。
- 2026-08-24 复验中，`date.test.ts` 和 `journal.test.ts` 共 2 个用例失败。

完成标准：

- “昨天”必须从函数传入的 `today` 推导，不依赖当前系统时钟。
- 日期分组测试在任意执行日期和常用时区下结果一致。
- 验收清单 `GATE-01` 在当前提交重新验证后再恢复为通过。

复验：

```bash
CI=true pnpm --filter @family-os/miniapp test
TZ=UTC CI=true pnpm --filter @family-os/miniapp test
TZ=Asia/Shanghai CI=true pnpm --filter @family-os/miniapp test
CI=true pnpm verify
```

### [x] CEND-AUD-002 让默认关闭开关时的 Web 行为真正保持不变

**优先级：P1（功能开关/既有 Web 回归）**

证据：

- `InviteCodeController.java:23-25` 只在
  `familyos.c-end.enabled=true` 时注册 `/api/v1/invite-codes`。
- `apps/web/app/(app)/settings/page.tsx:35-38` 无条件查询邀请码接口，
  `:319-407` 无条件渲染“家庭邀请码”区块。
- 实施计划 `§5.2`、`§8.1`、`§10` 要求 C 端默认关闭时既有 Web/API
  启动和行为不变。

影响：默认配置下设置页会请求不存在的接口；失败又被默认空数组掩盖，界面
会错误显示“还没有签发过邀请码”，创建操作随后失败。

完成标准：

- C 端关闭时，Web 不发起邀请码请求，不展示可操作的 C 端加入区块，也不把
  404 伪装为空数据。
- C 端开启时，Owner 邀请码区块保持可用。
- 功能可用性来源必须明确且可测试；不得通过吞掉接口错误猜测开关状态。

复验：

- 分别以 `FAMILYOS_C_END_ENABLED=false/true` 启动 API，走查 Web 设置页。
- 增加自动化覆盖：关闭时无请求/无区块，开启时列表、创建、撤销可用。
- 重新执行 Owner 基线冒烟和 `CI=true pnpm verify`。

### [x] CEND-AUD-003 为任务完成/跳过增加终态保护

**优先级：P1（共享写操作一致性）**

证据：

- `TaskService.java:285-324` 只拒绝 `archived`，已 `done` 或 `skipped` 的
  任务仍可再次完成、再次跳过，或在两个终态间切换。
- 每次调用都会更新反馈并追加 `task.completed`/`task.skipped` 事件。
- 验收清单 `FLOW-08` 和 `ERR-07` 要求重复点击只产生一次状态变更，服务端
  关键命令具备幂等或冲突保护；现有集成测试只覆盖缺反馈失败后首次成功，
  没有覆盖成功后的重复终态命令。

完成标准：

- 明确定义并实现终态语义：推荐仅 `pending` 可转为 `done/skipped`；同一终态
  重试可选择幂等返回，反向终态变更必须返回冲突。
- 同一个业务终态只追加一次活动事件，重试不得覆盖既有反馈。
- 覆盖重复 complete、重复 skip、complete→skip、skip→complete，以及并发
  终态请求。

复验：

```bash
cd services/api && mvn test
CI=true pnpm verify
```

### [ ] CEND-AUD-004（代码与自动化已完成，余项待外部条件，见 §7） 补齐今日页和记录历史页的 M4 契约

**优先级：P1（计划范围未完整实现）**

证据：

- 实施计划 `§7` 要求今日页客户端组合 tasks、journals、suggestions、
  memory-candidates；`apps/miniapp/src/pages/today/index.tsx:17-34` 只请求
  前三类数据。
- 实施计划要求记录历史使用 `GET /journals/recent-days` 和
  `GET /journals?from=&to=`，并在客户端实现筛选分段；
  `record-history/index.tsx:14-25` 仅请求 `/journals?days=30`，没有分段筛选。

完成标准：

- 今日页增加独立的待确认记忆候选区域；加载、失败、重试和空态只影响该区域。
- 记录历史按计划使用 recent-days 与 from/to 契约，并完成客户端筛选分段。
- 页面刷新时各数据区独立更新，不因单个接口失败隐藏其他成功内容。
- 为两页关键加载/空态/错误/成功和筛选行为增加页面级测试。

复验：

- miniapp 页面测试和全量 vitest 通过。
- 在微信开发者工具中检查今日页局部失败、候选区、历史筛选和返回导航。
- 对照验收清单 `STATE-02`、`STATE-04` 和相应 FLOW/VIS 条目更新证据。

### [ ] CEND-AUD-005（代码与自动化已完成，余项待外部条件，见 §7） 实现 429 客户端冷却倒计时

**优先级：P2（异常恢复契约）**

证据：

- `apps/miniapp/src/pages/entry/index.tsx:52-79` 仅把 `Retry-After` 显示为
  一次性错误文案，随后立即恢复 `joining=false`。
- 没有冷却截止时间、剩余秒数更新或倒计时期间禁用提交。
- 验收清单 `ERR-04` 明确要求“展示剩余等待语义；倒计时期间禁止重复提交”。

完成标准：

- 按服务端 `Retry-After` 建立冷却截止时间，展示可更新的剩余等待时间。
- 冷却期间加入按钮保持禁用，页面隐藏/恢复后仍按截止时间计算，不重复提交。
- 卸载页面时正确清理计时资源，并覆盖零值、缺失 header 和再次 429。

复验：miniapp 自动化覆盖倒计时和按钮禁用；开发者工具手动验证 `ERR-04`。

### [ ] CEND-AUD-006（代码与自动化已完成，余项待外部条件，见 §7） 收紧加入限流的来源 IP 信任边界

**优先级：P2（安全防绕过）**

证据：

- `ConsumerAuthController.java:69-75` 无条件信任客户端提供的
  `X-Forwarded-For` 首项。
- 如果 API 可被直接访问，攻击者可自行更换该 header 绕过按 IP 的失败限流。

完成标准：

- 仅在请求来自显式配置的可信反向代理时解析转发地址；否则使用
  `remoteAddr`。
- 规范化多级代理链、空值和非法值；部署文档说明代理边界。
- 自动化覆盖直连伪造 header、可信代理和多级代理三类场景。

复验：执行加入限流单测、C 端 API 冒烟，并在实际部署拓扑复核来源地址。

### [x] CEND-AUD-007 补齐 M5 自动化证据，纠正过度勾选

**优先级：P2（验收证据完整性）**

证据：

- 实施计划 `§8.1` 和 `§11` 要求 Owner Cookie、member header、匿名及
  混合请求共同锁定认证边界；现有测试覆盖两个通道分别使用，但未看到同一
  请求同时携带 Cookie 与 header 的优先级/拒绝规则用例。
- 实施计划要求活动事件与业务变更“同事务提交或回滚”；验收清单
  `ARC-09/GATE-04` 已宣称有回滚覆盖，但现有 C 端集成测试只断言成功后
  事件存在，没有故障注入证明业务或事件任一失败时整体回滚。
- 验证记录 `:114-116` 明确说明页面级组件渲染测试未纳入 vitest，而计划
  `§8.2` 要求登录、加入、快速记录、回顾确认、任务反馈和记忆确认的关键
  页面状态测试。
- 本轮 Docker 不可用，相关 Testcontainers 用例实际跳过。

完成标准：

- 增加混合 Cookie/header 请求测试并锁定主体解析规则。
- 通过故障注入分别证明业务写入失败和事件写入失败时不会留下半成品。
- 增加计划列出的关键页面状态测试；若确需调整原计划，先显式更新需求和
  验收标准，不能以实现困难代替验收证据。
- 在 Docker 可用环境执行 Testcontainers，禁止把 skipped 记为通过。
- 重新审阅 `ARC-09`、`GATE-04` 等已勾选项；证据未齐前先取消勾选。

复验：

```bash
cd services/api && mvn test
CI=true pnpm --filter @family-os/miniapp test
CI=true pnpm verify
```

### [ ] CEND-AUD-008（机制就绪，外部条件待 Owner 补充，见 §7） 完成发布配置和微信开发者工具验收

**优先级：P1（发布/签收阻断）**

证据：

- `apps/miniapp/src/lib/request.ts:4-5` 对非 H5 固定使用
  `http://localhost:8080/api/v1`；`apps/miniapp/config/prod.ts` 没有正式
  环境配置。
- `apps/miniapp/project.config.json:5-7` 仍是 `touristappid` 且
  `urlCheck=false`。
- 验证记录 `§微信开发者工具手动验收` 明确列出全流程、10 页截图、
  iOS/Android 安全区和控制台检查均待执行。
- 验收清单 `GATE-05/GATE-06` 仍未勾选。

完成标准：

- API 网关按环境配置；发布包使用 HTTPS 正式域名，且微信后台已配置合法域名。
- 使用可验收的开发/测试 AppID 完成微信开发者工具全流程；发布前完成真实
  `code2session` 路径验证，不以 H5 mock 或 fake provider 代替。
- 完成首次加入、再次登录、记录、回顾、任务反馈、记忆确认、退出；覆盖
  iOS/Android 常用尺寸、安全区、网络/401/403/429/5xx 和返回导航。
- 保存验收清单要求的每页独立截图、状态截图和控制台无错误证据。

复验：完成 `GATE-05/GATE-06`，并把环境、提交号、AppID 类型、截图位置和
结论回填到新的测试记录中。

### [ ] CEND-AUD-009（代码与自动化已完成，余项待外部条件，见 §7） 统一文档状态并完成主线交付

**优先级：P2（状态与交付一致性）**

证据：

- 实施计划 `:5` 仍写“已审核，待实施”。
- `docs/context/project-context.md:218-236` 宣称 2026-08-22 M1–M5 全部
  实施完毕，且写明 43 个 vitest 用例接入并通过。
- `docs/backlog/README.md:3-7` 仍把本计划列为“进行中”。
- M1 要求更新 `docs/index.md`，当前文档地图未形成 C 端现状的明确入口。
- `docs/architecture/system-baseline.md` 的 §5 已改为 Taro，但架构图、目录、
  Phase 5 和技术清单仍残留 `apps/mobile`、Expo/React Native 的冲突描述。
- 当前实施提交尚未进入 `origin/main`。

完成标准：

- 在前述整改和 Gate 全部通过前，统一写为“整改中/待验收”，不得继续宣称
  M1–M5 全部完成。
- 签收后同步实施计划、验收清单、验证记录、project-context、backlog、
  codebase-map、system-baseline、docs/index 和当日日志。
- 清理与 ADR 0002 冲突的 C 端 Expo 描述；如果仍保留独立的长期原生端，
  必须明确它不是 C 端小程序的替代路线。
- 完成代码审查和 CI 后合入主线，再记录最终提交号。

复验：执行文档交叉引用检查、全仓检索冲突状态，并在主线提交重新执行最终 Gate。

## 5. 建议关闭顺序

1. `CEND-AUD-001`：先恢复可重复的自动化基线。
2. `CEND-AUD-002`、`003`：关闭功能开关回归和共享写操作一致性风险。
3. `CEND-AUD-004`、`005`、`006`：补齐计划内功能和异常/安全契约。
4. `CEND-AUD-007`：补自动化证据并校准已有勾选项。
5. 重新执行完整 `pnpm verify`、Owner 冒烟和 C 端 API 冒烟。
6. `CEND-AUD-008`：完成正式配置与微信开发者工具 W/V 验收。
7. `CEND-AUD-009`：最后统一文档、签收并合入主线。

不要先关闭文档项再回头修代码；每次修复后只更新与该项直接相关的证据，
最终再做一次全量回归。

## 6. 最终签收标准

只有同时满足以下条件，C 端小程序第一期才能改为“实施完成”：

- [ ] 本文 `CEND-AUD-001` 至 `CEND-AUD-009` 全部关闭。（2026-08-24：001/002/003/007 已关闭；004/005/006/009 代码与自动化完成、余外部条件子项；008 待 Owner 补充外部条件）
- [x] `CI=true pnpm verify` 在当前主线提交退出码为 0。（2026-08-24 整改提交全量回归通过：Java 245 测试 0 失败 0 跳过 + miniapp 16 文件 80 用例 + web 12 用例 + lint/typecheck/双端构建）
- [x] Docker 可用环境中所有相关 Testcontainers 用例实际执行且无跳过。（2026-08-24 Docker 恢复后 `mvn test` 内全部实际执行，含新增回滚/混合凭证/终态并发用例）
- [x] Owner 基线冒烟和 C 端 API 冒烟在同一候选提交通过。（2026-08-24 双开关两种模式各跑一遍：关闭态 Owner 冒烟通过；开启态 Owner 冒烟 + `scripts/c-end-smoke.sh` 15 组断言通过）
- [ ] 微信开发者工具 `GATE-05` 和视觉 `GATE-06` 完成并留存证据。（待 Owner 补充可验收 AppID 后执行）
- [ ] 验收清单全部条目通过；没有以“代码就绪”代替 W/V 证据。（W/V 类条目待开发者工具走查）
- [ ] 正式网关、合法域名和真实微信登录路径验证完成。（机制已就绪：`TARO_APP_API_BASE` 注入发布网关，`FAMILYOS_TRUSTED_PROXIES` 划定代理边界；实际域名/AppID/Secret 待 Owner 提供）
- [ ] 文档状态、主线提交和验证记录相互一致。（文档已统一为“整改中，待验收”；整改提交已合入 `main`（快进至 `e403df9`）；完整一致性以签收时的最终核对为准）

签收人：__________

签收日期：__________

## 7. 2026-08-24 整改执行记录

按 §5 顺序逐项执行；“证据”均为可复查定位。勾选状态只反映当前轮次，
最终签收仍以 §6 为准。

### CEND-AUD-001 已关闭

- 实现：`apps/miniapp/src/lib/date.ts` 的 `dayGroupLabel` 改为从传入
  `today` 经 `addDaysIso(today, -1)` 推导“昨天”，不再读取系统时钟；
  补充跨月/跨年边界用例。
- 附带修复：`timeLabel` 用例原以 +08:00 写死本地渲染，改为按运行时区
  推导期望值，并断言同一时刻不同偏移写法渲染一致。
- 复验：`TZ=Asia/Shanghai / UTC / America/New_York` 三时区
  `CI=true pnpm --filter @family-os/miniapp test` 全部通过（80/80）；
  完整 `pnpm verify` 见 §6。

### CEND-AUD-002 已关闭

- 实现：新增常驻注册的 `GET /api/v1/features`
  （`FeatureController`）作为功能可用性唯一来源；Web 设置页先查
  `/features`，关闭时不发起 `/invite-codes` 请求、不渲染邀请码区块、
  不把 404 伪装为空数据；开启时区块完整可用且列表错误显式提示。
- 附带修复：`GlobalExceptionHandler` 将 `NoResourceFoundException`
  归一化为 404（原先未知路径会被兜底成 500）。
- 自动化：`FeatureControllerUnitTest`、
  `FeatureGateDisabledIntegrationTest`（关闭态 features=false +
  invite-codes 404）、Web 设置页组件测试（关闭态无请求无区块；开启态
  列表/创建/撤销）。
- 实机复验（2026-08-24，Docker/OrbStack + Postgres + 本机 API/Web）：
  - 关闭态：`/features` 返回 `{"cEndEnabled":false}`，`/invite-codes`
    GET/POST 与未知路径均 404；浏览器登录走查设置页无“家庭邀请码”
    区块；`pnpm acceptance:smoke` 通过。
  - 开启态（local + fake）：`/features=true`；浏览器走查区块可见，
    为成员“妈妈”生成邀请码（明文一次、列表仅 codeHint）并撤销成功；
    Owner 冒烟与 C 端 API 冒烟通过。

### CEND-AUD-003 已关闭

- 实现：`TaskService.finish` 终态语义——仅 `pending` 可转
  `done/skipped`；同终态重试幂等返回既有结果（不覆盖反馈、不重复记
  事件）；反向终态变更返回 409 `TASK_TERMINAL_STATE`（新增错误码并
  映射 CONFLICT）。并发保护：`TaskRepository.finishFromPending` 以
  `WHERE status='pending'` compare-and-set 落库，竞争失败按当前状态
  幂等/冲突裁决；来源建议校验前置、同步写入后移。
- 自动化：`TaskServiceUnitTest` 覆盖重复 complete/skip、complete→skip、
  skip→complete、CAS 未命中的两种裁决；`CEndPhase1IntegrationTest
  .taskTerminalStateProtection` 覆盖幂等重试只记一次事件、反向 409 与
  complete/skip 并发竞争恰好一个成功（Docker 环境实际执行通过）。
- 复验：`mvn test`（245 用例，含全部 Testcontainers）与完整
  `pnpm verify` 通过。

### CEND-AUD-004 代码与自动化完成；W 走查待外部条件

- 实现：今日页新增独立“待确认的家庭记忆”区块
  （`GET /memory-candidates?status=pending`，独立骨架/失败重试/空态，
  `useDidShow` 一并刷新）；记录历史页改为 `GET /journals/recent-days`
  日条 + `GET /journals?from=&to=` 列表契约，客户端 7/30/90 天分段
  筛选，日条与列表失败互不影响。
- 自动化：`pages/today/__tests__`（成功/候选局部失败/空态/骨架不遮挡）、
  `pages/record-history/__tests__`（from/to 契约、分段切换、日条独立
  失败、空态）。
- 待办：微信开发者工具中检查今日页局部失败、候选区、历史筛选和返回
  导航（归入 CEND-AUD-008 的外部条件）。

### CEND-AUD-005 代码与自动化完成；W 验证待外部条件

- 实现：新增 `useCooldown`（按 `Retry-After` 建立截止时间、剩余秒数
  持续更新、隐藏/恢复按截止时间重算、卸载清理计时器、零值/缺失
  header 不进入冷却）；entry 页加入按钮冷却期间禁用并以倒计时文案
  替代一次性错误。
- 自动化：`hooks/__tests__/useCooldown.test.tsx`（递减、零值/NaN、
  再次 429 重置、卸载清理）+ entry 页测试（倒计时展示、期间点击不再
  提交、倒计时结束恢复、再次 429 新时长、缺失 header 走普通错误）。
- 待办：开发者工具手动验证 ERR-04（归入 CEND-AUD-008）。

### CEND-AUD-006 代码与自动化完成；部署拓扑复核待真实部署

- 实现：新增 `ClientIpResolver`——仅当直连地址命中
  `familyos.security.trusted-proxies`（精确 IP 或 IPv4 CIDR，环境变量
  `FAMILYOS_TRUSTED_PROXIES`）时解析 `X-Forwarded-For`，多级代理从右
  向左取第一个非可信地址，空值/非法值跳过并回退 `remoteAddr`；
  `ConsumerAuthController.join` 接入。默认空列表 = 不信任任何代理。
- 自动化：`ClientIpResolverTest` 覆盖直连伪造、可信代理、CIDR、多级
  链、非法值与 IPv6 精确匹配。
- 文档：需求 §7 增补配置项与部署边界说明。
- 复验：`JoinAttemptGuard` 既有单测随 `mvn test` 通过；C 端 API 冒烟
  （含 429 + Retry-After 实测）通过。待真实反向代理部署后复核来源地址。

### CEND-AUD-007 已关闭

- 混合凭证：`CEndEventRollbackAndMixedAuthIntegrationTest
  .mixedCookieAndHeaderResolvesHeaderFirst`——同一请求携带 Owner
  Cookie + member header 时按 member 主体解析（/me 返回成员、
  /invite-codes 403）；无效 header 不回退有效 Cookie（401）。
- 事务回滚故障注入：事件写入失败（spy `ActivityEventService.record`
  抛错）→ 业务行与事件都无残留；业务链第二步失败（spy
  `SuggestionRepository.save` 抛错）→ 任务终态回滚为 pending、无终态
  事件。以上用例在 Docker 环境实际执行通过。
- 关键页面状态测试：entry（登录/加入/429）、today（候选区独立状态）、
  record-edit（保存成功/失败/成员失败/AI 开关）、daily-review（生成
  中/模型标识/确认行动两段式/加载失败）、plan（双请求分组/complete/
  skip/单组失败）、memory（普通确认/敏感二次确认可取消/仍要保存/
  拒绝/空态/失败）。
- Docker 执行：本轮 `mvn test` 中全部 Testcontainers 用例实际执行、
  无跳过（245 用例全绿）。
- 勾选校准：`ARC-09`、`GATE-04` 恢复勾选（证据更新为 2026-08-24 实际
  执行）；`GATE-01` 以本轮全量 `pnpm verify` 通过为准更新日期与用例数。

### CEND-AUD-008 机制就绪；外部条件待 Owner 补充

已完成：发布网关改为构建期 `TARO_APP_API_BASE` 注入 HTTPS 正式域名
（`src/lib/request.ts` + `config/prod.ts` 说明 + 注入/回落/H5 三态
单测）；`project.config.json` 保持 touristappid 不入库凭证。
待 Owner 补充后执行：微信后台合法域名、可验收 AppID、真实
`code2session` 验证（`FAMILYOS_WECHAT_FAKE_ENABLED=false`）、开发者
工具全流程 W/V 验收（GATE-05/06）、截图与证据留存。
真机验收矩阵（2026-08-27 Owner 确认，CEND-UI-009 关闭条件）：家内
无 iOS ≤ 14 旧设备，支持底线 iOS ≥ 14.5（React Query v5 类私有字段
要求）；真机抽测至少覆盖一台 iOS ≥ 14.5 设备与一台 Android XWeb
设备，含读屏播报抽测（CEND-UI-002 整改项）。

### CEND-AUD-009 状态统一完成；主线合入待 Owner

已完成：实施计划状态改为“整改中，待验收”；project-context C 端章节
改为 2026-08-24 整改中状态（不再宣称 M1–M5 完成）；backlog 标注外部
条件；`docs/index.md` 新增 C 端当前基线入口；system-baseline 清理
Expo/`apps/mobile` 残留（架构图、目录、Phase 5、技术清单统一为
“长期可选独立原生端，非 C 端替代，需新 ADR”）；codebase-map 增补
C 端新模块（useCooldown、ClientIpResolver、FeatureController）。
主线合入：2026-08-24 `main` 快进至 `e403df9`（即通过全量
`pnpm verify` 的提交）。后续验证记录以 `main` 为基线；签收时的最终
提交号以届时 `main` HEAD 为准。
