import Taro from '@tarojs/taro';
import type { PlatformLogin } from './types';

/** 微信小程序实现：wx.login 换取 code（ARC-02，唯一允许触碰微信登录 API 的位置）。 */
export const wechatLogin: PlatformLogin = {
  async login(): Promise<string> {
    const result = await Taro.login();
    return result.code;
  },
};
