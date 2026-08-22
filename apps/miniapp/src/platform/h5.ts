import type { PlatformLogin } from './types';

/**
 * H5 mock 实现：返回固定 code，仅用于浏览器快速开发（ADP-02）。
 * 真实验收不以 H5 mock 代替微信开发者工具。
 */
export const h5Login: PlatformLogin = {
  async login(): Promise<string> {
    return 'h5-mock-code';
  },
};
