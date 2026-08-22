import type { PlatformLogin } from './types';

export type { PlatformLogin } from './types';

/** 按 Taro 编译目标装配平台登录适配器；页面统一从该入口获取。 */
export const platformLogin: PlatformLogin =
  process.env.TARO_ENV === 'h5'
    ? // eslint-disable-next-line @typescript-eslint/no-require-imports
      (require('./h5') as { h5Login: PlatformLogin }).h5Login
    : // eslint-disable-next-line @typescript-eslint/no-require-imports
      (require('./wechat') as { wechatLogin: PlatformLogin }).wechatLogin;
