# 代码库地图

## 顶层结构

```text
apps/web        Next.js Web/PWA 体验
services/api    Maven 构建的 Spring Boot API 与 AI 编排
packages/types  共享 TypeScript DTO
infra           Docker Compose 与本地基础设施
docs            产品、架构、需求、计划与日志
scripts         验收与工具脚本
```

## Web 应用

当前应用路由：

```text
/              今日家庭
/tasks         家庭计划（任务 / 清单 / 旅行）
/child         小小少年
/journal       记录今天
/summary       AI 总结
/memory        记忆
/report        家庭周报
/timeline      家庭时间线
/settings      设置
/login         登录
```

重要目录：

```text
apps/web/app
apps/web/components/home
apps/web/components/journal
apps/web/components/child
apps/web/components/summary
apps/web/components/memory
apps/web/components/tasks
apps/web/components/lists
apps/web/components/trips
apps/web/components/shell
apps/web/lib
```

## API

当前模块：

```text
com.familyos.auth      最小化的家庭拥有者会话
com.familyos.family    家庭与成员
com.familyos.journal   记录与建议
com.familyos.ai        总结生成与提示词加载
com.familyos.memory    候选、记忆、导出
com.familyos.task      家庭任务、任务草稿、任务反馈同步
com.familyos.list      家庭准备清单与清单项
com.familyos.trip      家庭旅行、成员、带日期的行程记录与准备清单关联
com.familyos.copilot   任务/清单/问答行动草稿
com.familyos.child     儿童成长主题、条目、规则实验、规则手册、事实、复盘、情绪协同调节与决策记忆
com.familyos.report    家庭周报（统计 + AI 叙事）
com.familyos.timeline  家庭时间线（只读联合投影）
com.familyos.shared    配置与 Web 错误
```

后端构建接口：

```text
services/api/pom.xml
mvn spring-boot:run
mvn test
mvn package -DskipTests
```

P1.5 后续规划的模块：

```text
com.familyos.action      未来的事件与例行事项
com.familyos.preference  家庭偏好
```

## C 端小程序（2026-08-21 第一期；整改完成，待外部条件验收）

```text
apps/miniapp                 Taro 4 + React + TypeScript 微信小程序（@family-os/miniapp）
  src/platform               平台登录适配（微信与 H5 mock 实现同一接口）
  src/lib                    API client（familyos_token 头/401/403/429 映射）、会话、草稿、邀请码、日期/标题/任务工具与字号缩放（font-scale）
  src/hooks                  useCooldown（429 冷却倒计时）、useAuth
  src/components             NavBar、Skeleton、QueryState、FeedbackSheet、ConfirmDialog
  src/pages                  entry、today、record-edit、record-history、record-detail、
                             daily-review、plan、memory、profile、settings（tabBar：今日/记录/计划/我的）
  src/styles                 v0.2 设计 tokens（oklch 已换算 hex）与基础组件样式
com.familyos.wechat          WxJava 适配与 WechatIdentityProvider（真实/假实现）
com.familyos.auth.consumer   C 端认证端点（wechat-login/join/me/logout）、成员白名单拦截与来源 IP 解析（ClientIpResolver）
com.familyos.auth.invite     邀请码签发、核销与限流（Owner 管理接口在 auth.invite）
com.familyos.activity        只追加的 family_activity_events 审计事件
com.familyos.shared.web      FeatureController：GET /api/v1/features 功能可用性来源（常驻注册）
```

小程序命令（`apps/miniapp`）：`pnpm build:weapp` / `build:h5` /
`dev:weapp` / `lint` / `typecheck` / `test`；其中 lint、typecheck、
weapp 构建与单测接入根 `pnpm verify`，`build:h5` 与 `dev:weapp` 需
单独运行。发布网关经 `TARO_APP_API_BASE` 注入（见
`apps/miniapp/config/prod.ts`）。

数据库：V15 新增 `member_accounts`、`account_identities`、
`family_invite_codes`、`family_activity_events`。
