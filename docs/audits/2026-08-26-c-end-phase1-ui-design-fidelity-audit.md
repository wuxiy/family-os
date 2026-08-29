# C 端小程序第一期 UI 还原度与技术质量审计

> 审计日期：2026-08-26
>
> 审计对象：`apps/miniapp`（`main` 分支，提交 `4463395`）
>
> 设计基线：`docs/design/c-end/v0.2/`（v0.2 已归档：11 屏高保真导出 +
> 无构建交互原型）。其中 `08-reminder-editor.png` 与
> `09-message-center.png` 属第二期范围，本轮仅比对第一期的其余 9 屏，
> 并覆盖实现中额外存在的设置下层页（`pages/settings`）。
>
> 审计方式：Impeccable `audit` 流程 —— 设计 token / 原型 CSS 逐类比对、
> 全部页面源码通读、机械检测器（`detect.mjs`）、WCAG 对比度量化、
> `tsc` / vitest（16 文件 80 用例）复核、微信目标产物逐文件语法检查。
> 未修改任何产品实现。本文只记录问题，整改另行排期。

## 0. 总体结论

- **还原度判定：高保真。** tokens 一比一移植、全局样式类名与原型逐一
  对位、九屏的信息结构与版式全部成立，反参照约束（卡片墙 / 紫蓝渐变 /
  玻璃拟态 / 卡通化 / 聊天中心）零违例。
- **技术质量：14/20（Good，14–17 区间下沿）**，短板集中在读屏语义与
  少量整改期自创样式。
- **可发布性：维持"不可签收"。** 除既有外部条件（CEND-AUD-008：
  合法域名 / AppID / 真实 `code2session` / 开发者工具 W/V 验收）外，
  本轮新增两个签收前必修项（CEND-UI-001、CEND-UI-002）和一个需要
  Owner 决策的兼容性验证项（CEND-UI-009）。
- **整改状态（2026-08-27 更新）：CEND-UI-001~008、010~013 已全部
  完成整改并通过验证；CEND-UI-009 经 Owner 决策关闭（家内无
  iOS ≤ 14 设备，支持底线 iOS ≥ 14.5 并纳入真机验收矩阵）。UI 侧
  代码项全部关闭，剩余签收阻塞仅为 CEND-AUD-008 外部条件；真机
  读屏抽测随开发者工具验收一并执行。**

## 1. 五维评分

| # | 维度 | 得分 | 关键发现 |
|---|---|---|---|
| 1 | Accessibility | 2/4 | 交互控件全部为 `Text onClick`，无 aria role/label/state |
| 2 | Performance | 3/4 | 包体小、骨架屏 CSS 动画、staleTime 30s；无长列表压力 |
| 3 | Responsive Design | 3/4 | 触控目标全线 ≥44px；字号 px 固定不随系统缩放 |
| 4 | Theming | 3/4 | token 纪律好；筛选控件自创墨色填充 + 2 处 `#ffffff` 硬编码 |
| 5 | Implementation Integrity | 3/4 | 单一连贯产品系统；少数装饰性 affordance；`build:h5` 产物损坏 |
| — | **合计** | **14/20** | Good（需处理薄弱维度后签收） |

## 2. 逐屏还原度对照

| 设计图（v0.2） | 实现 | 判定 | 备注 |
|---|---|---|---|
| 01 登录与加入家庭 | `pages/entry` | ✅ 高保真 | brand / 回到家里 / 主按钮 / 邀请码降级次级入口 / 页脚隐私句全对位；多出调试链接（CEND-UI-010） |
| 02 今日 | `pages/today` | ⚠️ 结构对位、密度偏高 | 焦点块四要素齐整；但新增三个加粗分区标题，问候语缺失（CEND-UI-003/004） |
| 03 快速记录 | `pages/record-edit` | ⚠️ 要素齐全、渐进展开被放弃 | textarea / 草稿注记 / AI 同意行 / 宽主按钮对位；成员标签情绪常开（CEND-UI-005） |
| 04 记录历史 | `pages/record-history` | ⚠️ 列表高保真、筛选区偏离 | journal 分组行与设计一致；7 天分段与日条带为自创墨色样式（CEND-UI-001，内容项属 CEND-AUD-005 整改要求） |
| 05 记录详情 | `pages/record-detail` | ⚠️ 高保真 + 两处瑕疵 | ISO 日期眉线、"详情 ›" 死文本（CEND-UI-006/007） |
| 06 每日回顾 | `pages/daily-review` | ✅ 高保真 | reflection / 待确认行动块 / 记忆候选行 / DeepSeek 脚注全对位 |
| 07 家庭计划 | `pages/plan` | ✅ 高保真（合理裁剪） | 勾选行、时间副行、空态文案对位；"新建提醒"按二期范围正确省略；跳过链接见 CEND-UI-011 |
| 10 记忆候选 | `pages/memory` | ✅ 高保真 | 标题 / 正文 / 决策双钮 dock；敏感二次确认超出设计的加固 |
| 11 我的 | `pages/profile` | ✅ 高保真 | identity-head / settings rows 对位；消息与提醒行按二期范围正确省略 |
| （设计未单独出图） | `pages/settings` | ✅ 符合摘要行展开的方向 | 家庭 / 隐私与 AI / 数据与账户三段，均只读+Owner 指引文案 |

tabBar 为 text-only（无 PNG 图标）：沿袭 2026-08-24 已记录在案的偏差。

## 3. 问题清单

### P1（签收前应修）

- **CEND-UI-001 筛选与日条带样式脱离设计词汇**
  - 位置：`apps/miniapp/src/pages/record-history/index.scss`
    （`.segment-row__item--active`、`.day-strip__cell--on`）
  - 类别：Implementation Integrity / Theming
  - 影响：归档原型的 `.segment` 是"纸色轨道 + 白色 surface 滑块 +
    发丝阴影"的安静组件（`prototype/styles.css:545-563`）；实现改为
    墨黑填充 pill + 白字，并延伸到日条带选中态，视觉重量明显大于整套
    系统，违背"层级靠留白与字重而非色块"的设计结论 #3。
  - 建议：恢复白色滑块样式（`--color-surface` 底 + `--color-shadow`
    投影），日条带选中态改用 accent 描边或纸面对比；顺带消除 2 处
    `#ffffff` 硬编码（用 `$color-accent-ink`）。
  - 建议命令：`$impeccable polish`
  - **整改记录（2026-08-27 完成）**：分段控件回归原型 `.segment`
    （paper-2 轨道 + surface 白色滑块 + `0 1px 3px shadow` 滑块投影，
    单选项 `radius-sm`、字重 650、`min-height 44px`——顺带补齐了原先
    隐性低于触控标准的尺寸）；日条带有记录日改为 accent-soft 底 +
    accent-strong 字的状态标；两处 `#ffffff` 硬编码随重写消除。
    新状态对比度复核：accent-strong/accent-soft 7.81:1、muted/paper-2
    5.87:1，均 AA 通过。

- **CEND-UI-002 读屏语义整体缺失**
  - 位置：全部页面（典型如 `today/index.tsx:80`、`plan/index.tsx:139`、
    `record-edit/index.tsx:245` 的 `Text onClick` 按钮）
  - 类别：Accessibility（违反 PRODUCT.md 的 WCAG AA 目标）
  - 影响：按钮/开关/勾选对微信读屏只是普通文本，无法播报角色与状态
    （按下可用 / 已勾选 / 已禁用）；设计源本身使用了
    `[aria-pressed]` / `[aria-selected]`，说明语义层在设计里有明确
    预期，是实现时丢失的系统性层而不是个别遗漏。
  - WCAG：4.1.2 Name, Role, Value
  - 建议：Taro 组件透传 `aria-role="button"`、`aria-label`、
    `aria-checked`、`aria-disabled`；至少覆盖主操作、chip、switch、
    check-control、segment、返回键。
  - 建议命令：`$impeccable harden`
  - **整改记录（2026-08-27 完成）**：全部页面与共享组件的可交互元素
    已补齐读屏语义——`aria-role="button"`（含行按钮、重试/返回链接）、
    主操作带 `aria-label` 动作对象（如「完成任务：{标题}」「确认行动：
    {标题}」），chips 与分段控件用 `aria-checked` 单选语义，
    `FeedbackSheet`/`ConfirmDialog` 容器为 `dialog` / `alertdialog` +
    `aria-modal`，禁用态统一透出 `aria-disabled`。设计源语义映射说明：
    原型 `[aria-pressed]` → 小程序基础库无此属性，改用 `aria-checked`；
    `[aria-selected]` → 分段单选同样以 `radio + aria-checked` 表达。
    微信目标产物编译后确认携带 aria 属性（16 个 JS 语法校验通过）；
    真机读屏播报效果待 CEND-AUD-008 开发者工具验收时抽测。
    vitest 80 → **81 用例**，7 个页面测试套件各补 aria 断言。

### P2（下一轮迭代应修）

- **CEND-UI-003 今日页信息密度高于设计**：设计为单一焦点任务 +
  两条 quiet row；实现增加"待确认的家庭记忆""接下来 · N 项"两组
  加粗 `section-title`。候与任务区块是 CEND-AUD-004 整改要求，功能
  正确，但形态上可用 muted 小标签（如 `journal-group h2`）替代 16px
  加粗标题，维持"留白分层"的语言。建议 `$impeccable layout`。
  **整改记录（2026-08-27 完成）**：今日页两个区块标题改用新的
  `.block-label`（muted / text-sm / 600，与 journal-group 标题同
  语言）；计划页保留带计数的 `section-title`（承载逾期/今日分组
  信息，与设计裁剪一致），未在本项范围内。
- **CEND-UI-004 个性化问候语丢失**：设计首页为"晚上好，爸爸"
  （时段问候 + 称呼）；实现退化为静态"今日"。对以"温暖、可信赖"为
  品牌个性的家庭产品是可直接感知的温差。建议 `$impeccable clarify`。
  **整改记录（2026-08-27 完成）**：新增 `lib/date.ts daypartGreeting`
  （早上好/下午好/晚上好），今日页大标题为「{时段问候}，{称呼}」；
  身份未就绪或失败时仅显示问候语，不回退到静态"今日"。
- **CEND-UI-005 记录编辑页放弃渐进展开 + 文案 bug**：设计把成员/标签
  收敛为一行摘要（"孩子、爸爸 · 孩子成长｜调整 >"）；实现将两排
  chips 常开，同时保留静态摘要行且值恒为"已选择"（包括未选任何内容
  时，`record-edit/index.tsx:197-199` 与 `summary-row`），首屏密度
  与文案双双偏离。建议恢复"摘要行点击展开 chips"，或至少让值反映
  当前选择（未选时"未选择"）。建议 `$impeccable distill`。
  **整改记录（2026-08-27 完成）**：恢复渐进展开——默认只有摘要行，
  值文案为实际选择状态（空时"未选择成员"），动作值「调整 › / 收起」
  可切换 chips 区；草稿已有选择时初始即展开。成员加载失败的局部
  错误提示移到折叠层之外，失败状态不再被隐藏。
- **CEND-UI-006 日期格式不一致**：详情页眉线直接输出
  `2026-08-21 · 19:42`（原始 ISO），其他页面均为中文格式
  （`8 月 21 日 · 星期五`，`lib/date.ts formatChineseDate`）。
  **整改记录（2026-08-27 完成）**：眉线改为
  `formatChineseDate(journalDate) · HH:mm`，与其他页面一致。
- **CEND-UI-007 装饰性行为暗示**：详情页 `summary-row__value`
  "详情 ›" 无任何点击行为，构成误导性 affordance。
  **整改记录（2026-08-27 完成）**：删除该死文本值；信息行保持纯展示。
- **CEND-UI-008 `pnpm build:h5` 产物语法损坏**：生产与 dev 构建的
  全部 chunk 中类私有字段声明被输出为非法的 `#"x";` 形式
  （Chrome 151 / Node 24 均 SyntaxError，白屏）；weapp 目标 16 个
  JS 文件 `node --check` 全部通过。说明 H5 快速开发路径损坏且从未被
  打开验证。定位到 Taro 4.2.1 H5 压缩链（疑似 SWC 1.3.96 输出），
  修复前应以 weapp 开发者工具为准。建议升级 Taro/SWC 后复验并在 CI
  增加 `node --check dist/**/*.js` 门槛。
  **整改记录（2026-08-27 完成，无需升级）**：根因定位为 Taro H5 专属
  默认压缩配置——`@tarojs/webpack5-runner` 的 `H5BaseConfig` 给 terser
  设了 `output.quote_keys: true`（weapp 的 MiniBaseConfig 无此项），把
  类私有字段名压成非法的 `#"x"`；esbuild 与 SWC 均经实验排除（esbuild
  es2015 降级输出 0 非法 token）。修复为项目配置覆盖
  `h5.terser.config.output.{quote_keys,keep_quoted_props}=false`
  （`apps/miniapp/config/index.ts`），重建后 H5 dist 13 个 JS 全部通过
  新增的语法门槛脚本 `scripts/dist-syntax-gate.sh`；weapp 回归构建
  16 个 JS 同样通过。后续 CI 接入点：构建后调用该 gate 脚本。
- **CEND-UI-009 老 iOS 白屏风险（需 Owner 决策）**：React Query v5
  未转译输出含 ES2022 类私有字段，iOS < 14.5 的 JavaScriptCore 无法
  解析 → 小程序启动即白屏；Android XWeb（Chromium ≥84）不受影响。
  `browserslist` 声明的 `ios >= 8` 与依赖现实不符。家庭含祖辈成员，
  若存在 iOS ≤ 14 设备需锁定版本（React Query v4 或 babel 转译私有
  字段）并将其列入真机验收矩阵。
  **关闭记录（2026-08-27 Owner 决策）**：确认家庭内无 iOS ≤ 14 的
  旧设备，支持底线定为 iOS ≥ 14.5；不降级 React Query、不加转译。
  `browserslist` 已同步改为 `ios >= 14.5`（其余不变）；iOS ≥ 14.5
  真机已作为验收设备加入 CEND-AUD-008 的真机验收矩阵（见
  `docs/audits/2026-08-24-c-end-phase1-implementation-audit.md` §CEND-AUD-008）。

### P3（择机处理）

- **CEND-UI-010** 入口页常驻"重置本地登录状态"文字链，属调试能力，
  设计中不存在，建议移入长按彩蛋或开发者开关。
  **整改记录（2026-08-27 完成）**：常驻链接移除；改为长按入口页页脚
  （隐私句）触发本地令牌清理，不再占据视觉动线。
- **CEND-UI-011** 计划页每行常驻"跳过"链接；设计中跳过发生在完成后
  反馈流之内。当前形态让行宽更拥挤，也变相鼓励轻易放弃行动。
  **整改记录（2026-08-27 完成）**：行内"跳过"移除；点击勾选打开的
  反馈 sheet 改为双动作——「完成任务」（主）与「跳过任务」（次），
  共用同一份必填帮助度评分（FLOW-08 两条路径都保留反馈证据）。
  `FeedbackSheet` 契约相应调整（`onSubmit(feedback, action)`，取消
  降为 sheet 内文字链），仅计划页消费该组件。
- **CEND-UI-012** 二级页自定义 NavBar 标题（"记录历史"等）与页内
  page-head 大标题重复；设计仅保留大标题。居中窄标题可用于滚动吸顶，
  当前静态态略显冗余。
  **整改记录（2026-08-27 完成）**：导航区不再渲染居中标题文字（样式
  同步清理），与大标题职责分离；`title` 参数保留，仅用于读屏返回
  名称「返回，当前页 {title}」。
- **CEND-UI-013** 字号全部固定 px，不随微信/系统字体缩放；与
  CEND-UI-002 同为适老性缺口，可一并规划。
  **整改记录（2026-08-27 完成第一阶段）**：新增 `lib/font-scale.ts`
  （读取微信 `fontSizeSetting`，比例上限 1.25，异常回退 1），
  `app.tsx` 在全局根节点注入 `--font-scale` CSS 变量，核心阅读类
  字号（page-title、焦点行动/明日行动大标题、长文阅读正文、记录
  输入框）按系数放大；其余字号维持设计 token 定值以保证版式稳定。
  全量 token 缩放如需扩展，仅需在 `_base.scss` 追加选择器。

## 4. 模式与系统性问题

1. **整改驱动的增量 UI 没有回流设计词汇表**：筛选分段（整改要求的
   功能）与今日页分组标题各自发明了形态，而原型词汇表本就有现成的
   `.segment` 安静组件与 muted 分组标签。功能整改需要同步补设计侧
   档案或在实现时优先复用既有组件类。
2. **无障碍语义是一个缺失的层次，不是散点缺陷**：所有可交互元素统一
   缺 aria 属性，需要在编码约定层面补一条规则（每个可点元素必须有
   角色+状态声明），并纳入页面测试断言。

## 5. 正面发现（保持并复制）

- **Token 移植严谨**：oklch → sRGB hex 换算带注释成套落档
  （`styles/_tokens.scss`），间距/字号/圆角/控件高度与原型一一对应。
- **结构映射近乎逐类对位**：`page-head` / `focus-block` /
  `action-draft` / `decision-dock` / `journal-row` 等类名与原型同名
  同构，维护者可以直接对照设计档案。
- **反参照纪律干净**：无卡片墙、无紫蓝渐变、无玻璃拟态、无卡通化、
  绿色克制地只用于主操作与少量状态——Impeccable 机械检测器
  `detect.mjs` 对 `apps/miniapp/src` 为 **0 发现**。
- **对比度优秀**：正文 13.97:1、次要文字 6.27:1、绿色标签 8.62:1、
  主按钮 5.71:1、危险按钮 5.63:1，全部超过 WCAG AA。
- **触控目标全线达标**：button / check-control / chip / switch /
  score-option 均 ≥44×44px。
- **工程可追溯性好**：STATE-xx / FLOW-xx / ERR-xx 注释直连需求编号；
  平台能力隔离干净（`wx.login` 仅存在于 `platform/wechat.ts`）；
  错误/空态/骨架三态完整，401 兜底与 429 冷却倒计时均已落地。
- **自动化绿灯（本轮复核）**：`tsc --noEmit` 通过；vitest 16 文件
  80 用例通过（2026-08-26 复跑）；weapp 产物语法校验通过。

## 6. 建议动作（按优先级）

1. **[P1] `$impeccable harden`**：为全部可交互元素补 aria 角色/状态
   （CEND-UI-002），并把断言写进现有页面测试。
2. **[P1] `$impeccable polish`**：筛选分段与日条带回归原型的安静样式，
   清理 `#ffffff`（CEND-UI-001），顺带收掉 C/D/E/F 四个 P2 视觉细节。
3. **[P2] `$impeccable clarify`**：修复"已选择"静态文案、"详情 ›"
   死文本、ISO 日期一致性（CEND-UI-004/005/006/007）。
4. **[P2] `$impeccable adapt`**：制定最小支持版本策略（iOS 版本矩阵、
   React Query 转译或锁版）与后续字号缩放方案（CEND-UI-009/013）。
5. 以上完成后以 `$impeccable polish` 收尾，并重跑 `$impeccable audit`
   观察分数变化；外部条件就绪后按 CEND-AUD-008 完成开发者工具 W/V
   验收再申请签收。
