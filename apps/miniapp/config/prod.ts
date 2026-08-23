import type { UserConfigExport } from '@tarojs/cli';

/**
 * 正式发布配置（CEND-AUD-008）。
 *
 * API 网关在构建时通过 TARO_APP_API_BASE 注入 HTTPS 正式域名，例如：
 *
 *   TARO_APP_API_BASE=https://api.family.example.com/api/v1 \
 *     pnpm --filter @family-os/miniapp build:weapp
 *
 * 未注入时回落 http://localhost:8080/api/v1，仅限开发者工具本地调试
 * （见 `src/lib/request.ts`）。
 *
 * 发布前置条件（需 Owner 补充外部条件后执行，代码侧已就绪）：
 * 1. 微信小程序后台配置 request 合法域名（必须 HTTPS）。
 * 2. `project.config.json` 换成可验收的开发/测试 AppID；正式包按需开启
 *    `urlCheck`。
 * 3. API 以真实模式启动（`FAMILYOS_WECHAT_APPID/SECRET`、
 *    `FAMILYOS_WECHAT_FAKE_ENABLED=false`）后完成真实 `code2session`
 *    路径验证，不以 H5 mock 或 fake provider 代替。
 * 4. 反向代理部署将代理地址加入 `FAMILYOS_TRUSTED_PROXIES`（见需求 §7）。
 */
export default {
  mini: {},
  h5: {},
} satisfies UserConfigExport;
