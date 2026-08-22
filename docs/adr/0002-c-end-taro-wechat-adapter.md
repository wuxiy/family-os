# ADR 0002：C 端采用 Taro + WxJava 与平台中立身份

> 日期：2026-08-21
>
> 状态：已接受

## 背景

FamilyOS 第一阶段只交付了 Web Owner 端（单 Owner Cookie 会话）。C 端
（家庭成员日常使用）的首个平台是微信小程序。原有长期方向
（`docs/architecture/system-baseline.md` §5）写的是"后期新增 Expo /
React Native App"。2026-08-21 的 C 端第一期计划审核确认了新的技术边界，
本 ADR 以显式需求更新替换该方向。

## 决策

1. **客户端技术**：C 端小程序使用 Taro 4 + React + TypeScript
   （`apps/miniapp`，`@family-os/miniapp`）。理由：微信小程序是首个
   平台目标，Taro 允许复用 React 生态与既有 TypeScript 类型
   （`@family-os/types`），并为后续 H5 等平台保留编译目标。不再采用
   Expo / React Native 作为 C 端方向。
2. **微信服务端能力**：仅通过 WxJava（`weixin-java-miniapp`）接入，
   集中在 `com.familyos.wechat` 包。业务代码只依赖
   `WechatIdentityProvider` 接口，不直接耦合 WxJava 类型。
3. **平台中立身份**：核心账号（`member_accounts`）与平台身份
   （`account_identities`）拆分。一个成员账号可绑定多个 C 端身份
   提供者；微信只是第一个适配器。账号模型不出现 `openid` 字段，
   也不与任何单一平台身份硬耦合。
4. **显式假模式**：`FAMILYOS_C_END_ENABLED` 默认 `false`。C 端启用后
   `FAMILYOS_WECHAT_FAKE_ENABLED` 默认 `false`，仅 `local/test` profile
   可显式开启；假身份使用独立 provider 命名空间
   （`fake-wechat-miniapp`），与真实身份（`wechat-miniapp`）不可互换。
   真实模式缺少必要配置时启动失败，绝不自动降级为假模式。
5. **成员授权**：member 会话默认拒绝，仅按"HTTP 方法 + 精确路径"白名单
   放行第一期核心闭环接口；Owner 管理能力只来自既有 Web Owner 会话，
   Owner 的微信身份在小程序中按普通成员授权。
6. **渠道无关事件**：新增只追加的 `family_activity_events`，在业务事务
   内记录操作者与共享操作。第一期不做通知投递；第二期通知从该事件表
   读取事实，经渠道无关服务生成站内消息，再由微信等渠道适配器投递。
   业务服务不得直接调用 WxJava 消息接口。

## 后果

- `docs/architecture/system-baseline.md` §5 的 Expo/React Native 方向
  由本 ADR 替换；多端策略改为"Web Owner 端 + Taro C 端"。
- C 端功能由 `FAMILYOS_C_END_ENABLED` 隔离：关闭时不注册 C 端端点，
  既有 Web 部署无需微信或邀请码配置即可启动。
- 新增第二个平台（如支付宝小程序、H5 登录）只需实现平台身份接口与
   配置，不改账号表、页面或核心业务接口。
- 提醒、消息中心、订阅授权与渠道投递归第二期独立需求。

## 关联

- 需求：`docs/requirements/2026-08-21-c-end-phase1-core-loop.md`
- 计划：`docs/plans/2026-08-21-c-end-phase1-implementation-plan.md`
- 设计：`docs/design/c-end/v0.2/README.md`
