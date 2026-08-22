import { beforeEach, describe, expect, it, vi } from 'vitest';

const { reLaunch } = vi.hoisted(() => ({ reLaunch: vi.fn(async () => undefined) }));

vi.mock('@tarojs/taro', () => ({
  default: {
    reLaunch,
    request: vi.fn(async () => ({ statusCode: 0, data: null, header: {} })),
    getStorageSync: vi.fn(() => ''),
    setStorageSync: vi.fn(),
    removeStorageSync: vi.fn(),
  },
}));

import { api, ApiException, setTransport } from '../api-client';
import { setTokenStorage } from '../session';
import type { Transport } from '../transport';

function memoryToken() {
  let token: string | null = null;
  return {
    get: () => token,
    set: (value: string) => {
      token = value;
    },
    clear: () => {
      token = null;
    },
  };
}

function respondWith(status: number, data: unknown, header: Record<string, string> = {}): Transport {
  return async () => ({ status, data, header });
}

describe('api-client 错误映射', () => {
  beforeEach(() => {
    reLaunch.mockClear();
    setTokenStorage(memoryToken());
  });

  it('2xx 返回解析后的数据', async () => {
    setTransport(respondWith(200, { ok: true }));
    await expect(api.get('/c/auth/me')).resolves.toEqual({ ok: true });
  });

  it('业务错误体映射为 ApiException 且保留业务码', async () => {
    setTransport(respondWith(400, { code: 'INVITE_UNAVAILABLE', message: '邀请码无效', retryable: false }));
    const error = await api.post('/c/auth/join', {}).catch((exception: unknown) => exception);
    expect(error).toBeInstanceOf(ApiException);
    expect((error as ApiException).code).toBe('INVITE_UNAVAILABLE');
    expect((error as ApiException).message).toBe('邀请码无效');
  });

  it('非 JSON 错误体归一化为可重试的 INTERNAL_ERROR', async () => {
    setTransport(respondWith(502, 'bad gateway'));
    const error = await api.get('/members').catch((exception: unknown) => exception);
    expect((error as ApiException).status).toBe(502);
    expect((error as ApiException).retryable).toBe(true);
  });

  it('传输抛出异常映射为 NETWORK_ERROR', async () => {
    setTransport(async () => {
      throw new Error('offline');
    });
    const error = await api.get('/members').catch((exception: unknown) => exception);
    expect((error as ApiException).code).toBe('NETWORK_ERROR');
    expect((error as ApiException).retryable).toBe(true);
  });
});

describe('api-client 认证头与 401/403/429', () => {
  beforeEach(() => {
    reLaunch.mockClear();
  });

  it('请求携带 familyos_token 头', async () => {
    const storage = memoryToken();
    storage.set('token-1');
    setTokenStorage(storage);
    const seen: Array<Record<string, string> | undefined> = [];
    setTransport(async (request) => {
      seen.push(request.header);
      return { status: 200, data: null, header: {} };
    });
    await api.get('/c/auth/me');
    expect(seen[0]?.familyos_token).toBe('token-1');
  });

  it('401 清除令牌并回到登录页（ERR-01）', async () => {
    const storage = memoryToken();
    storage.set('expired');
    setTokenStorage(storage);
    setTransport(respondWith(401, { code: 'UNAUTHORIZED', message: '未登录', retryable: false }));
    const error = await api.get('/c/auth/me').catch((exception: unknown) => exception);
    expect((error as ApiException).status).toBe(401);
    expect(storage.get()).toBeNull();
    expect(reLaunch).toHaveBeenCalledWith({ url: '/pages/entry/index' });
  });

  it('403 保持语义不改写为 404（ERR-02）', async () => {
    setTransport(respondWith(403, { code: 'FORBIDDEN', message: '家庭成员无权访问该功能', retryable: false }));
    const error = await api.get('/invite-codes').catch((exception: unknown) => exception);
    expect((error as ApiException).status).toBe(403);
    expect((error as ApiException).message).toBe('家庭成员无权访问该功能');
  });

  it('429 捕获 Retry-After 秒数（ERR-04）', async () => {
    setTransport(respondWith(429, { code: 'RATE_LIMITED', message: '尝试过多', retryable: false }, { 'Retry-After': '120' }));
    const error = await api.post('/c/auth/join', {}).catch((exception: unknown) => exception);
    expect((error as ApiException).retryAfterSeconds).toBe(120);
  });

  it('header 数组形式也能解析 Retry-After', async () => {
    setTransport(async () => ({
      status: 429,
      data: { code: 'RATE_LIMITED', message: 'x', retryable: false },
      header: { 'retry-after': '30' },
    }));
    const error = await api.post('/c/auth/join', {}).catch((exception: unknown) => exception);
    expect((error as ApiException).retryAfterSeconds).toBe(30);
  });
});
