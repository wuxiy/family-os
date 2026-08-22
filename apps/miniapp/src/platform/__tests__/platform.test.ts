import { describe, expect, it, vi } from 'vitest';

vi.mock('@tarojs/taro', () => ({
  default: {
    login: vi.fn(async () => ({ code: 'wx-code' })),
  },
}));

import { h5Login } from '../h5';
import { wechatLogin } from '../wechat';
import type { PlatformLogin } from '../types';

describe('平台适配器（ARC-02/ARC-03/ADP-07）', () => {
  it('微信与 H5 适配器实现同一平台接口', () => {
    const adapters: PlatformLogin[] = [wechatLogin, h5Login];
    expect(adapters).toHaveLength(2);
    for (const adapter of adapters) {
      expect(typeof adapter.login).toBe('function');
    }
  });

  it('H5 mock 返回确定性 code，不触碰微信 API', async () => {
    await expect(h5Login.login()).resolves.toBe('h5-mock-code');
  });
});
