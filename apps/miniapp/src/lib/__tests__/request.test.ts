import { describe, expect, it, vi } from 'vitest';

vi.mock('@tarojs/taro', () => ({
  default: {
    request: vi.fn(async () => ({ statusCode: 0, data: null, header: {} })),
  },
}));

describe('API 网关按环境配置（CEND-AUD-008）', () => {
  it('未配置 TARO_APP_API_BASE 时回落本机地址（仅开发者工具调试）', async () => {
    delete process.env.TARO_APP_API_BASE;
    delete process.env.TARO_ENV;
    vi.resetModules();
    const { API_BASE } = await import('../request');
    expect(API_BASE).toBe('http://localhost:8080/api/v1');
  });

  it('注入 TARO_APP_API_BASE 后使用正式网关', async () => {
    process.env.TARO_APP_API_BASE = 'https://api.family.example.com/api/v1';
    delete process.env.TARO_ENV;
    vi.resetModules();
    const { API_BASE } = await import('../request');
    expect(API_BASE).toBe('https://api.family.example.com/api/v1');
    delete process.env.TARO_APP_API_BASE;
  });

  it('H5 环境始终使用同源相对路径', async () => {
    process.env.TARO_APP_API_BASE = 'https://api.family.example.com/api/v1';
    process.env.TARO_ENV = 'h5';
    vi.resetModules();
    const { API_BASE } = await import('../request');
    expect(API_BASE).toBe('/api/v1');
    delete process.env.TARO_APP_API_BASE;
    delete process.env.TARO_ENV;
  });
});
