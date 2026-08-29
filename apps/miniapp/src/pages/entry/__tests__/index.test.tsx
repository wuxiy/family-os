// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const apiPost = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();

const { MockApiException } = vi.hoisted(() => {
  class MockApiException extends Error {
    constructor(
      public error: { code: string; message: string; retryable: boolean },
      public status: number,
      public retryAfterSeconds: number | null = null,
    ) {
      super(error.message);
    }
  }
  return { MockApiException };
});

vi.mock('@tarojs/taro', () => ({
  default: {
    reLaunch: vi.fn(async () => undefined),
    navigateTo: vi.fn(async () => undefined),
    showToast: vi.fn(),
    request: vi.fn(async () => ({ statusCode: 0, data: null, header: {} })),
    getStorageSync: vi.fn(() => ''),
    setStorageSync: vi.fn(),
    removeStorageSync: vi.fn(),
  },
  useDidShow: vi.fn(),
}));

vi.mock('@tarojs/components', async () => {
  const { createElement } = await import('react');
  return {
    Text: (props: Record<string, unknown>) => createElement('span', props),
    View: (props: Record<string, unknown>) => createElement('div', props),
    Input: (props: Record<string, unknown>) =>
      createElement('input', {
        ...props,
        onChange: (event: { target: { value: string } }) =>
          (props.onInput as ((event: { detail: { value: string } }) => void) | undefined)?.({ detail: { value: event.target.value } }),
      }),
  };
});

vi.mock('../../../lib/api-client', () => ({
  ApiException: MockApiException,
  api: {
    get: vi.fn(),
    post: (path: string, body?: unknown) => apiPost(path, body),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

vi.mock('../../../lib/session', () => ({
  saveToken: vi.fn(),
  clearToken: vi.fn(),
}));

vi.mock('../../../platform', () => ({
  platformLogin: { login: vi.fn(async () => 'wx-code') },
}));

import EntryPage from '../index';

function rateLimited(retryAfterSeconds: number | null) {
  return Promise.reject(
    new MockApiException(
      { code: 'RATE_LIMITED', message: '尝试次数过多，请稍后再试。', retryable: false },
      429,
      retryAfterSeconds,
    ),
  );
}

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <EntryPage />
    </QueryClientProvider>,
  );
}

/** 假定时器下不能用 waitFor 轮询：用 advanceTimersByTimeAsync 冲洗微任务。 */
async function flush() {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(0);
  });
}

function openJoinAndFillCode() {
  fireEvent.click(screen.getByText('使用家庭邀请码加入'));
  const input = screen.getByPlaceholderText('由家庭 Owner 在 Web 端生成') as HTMLInputElement;
  fireEvent.change(input, { target: { value: 'ABCD2345' } });
  return input;
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.useFakeTimers();
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe('加入流程 429 冷却（CEND-AUD-005 / ERR-04）', () => {
  it('Retry-After=5 进入倒计时，期间点击不再提交', async () => {
    apiPost.mockImplementation(() => rateLimited(5));
    renderPage();
    openJoinAndFillCode();

    fireEvent.click(screen.getByText('绑定家庭'));
    await flush();
    expect(apiPost).toHaveBeenCalledTimes(1);

    expect(screen.getByText('尝试次数过多，请 5 秒后再试。')).toBeTruthy();
    expect(screen.getByText('绑定家庭').className).toContain('button--disabled');
    // CEND-UI-002：视觉禁用态同时向读屏播报。
    expect(screen.getByText('绑定家庭').getAttribute('aria-disabled')).toBe('true');
    expect(screen.getByText('微信登录').getAttribute('aria-role')).toBe('button');

    fireEvent.click(screen.getByText('绑定家庭'));
    await flush();
    expect(apiPost).toHaveBeenCalledTimes(1);
  });

  it('倒计时结束后恢复可提交，再次 429 以新时长重置', async () => {
    // 拒绝 Promise 必须在调用时惰性创建：预创建会在微任务间隙被判定为未处理拒绝。
    const retryAfterPlan = [5, 2];
    apiPost.mockImplementation(() => rateLimited(retryAfterPlan.shift() ?? 5));
    renderPage();
    openJoinAndFillCode();

    fireEvent.click(screen.getByText('绑定家庭'));
    await flush();
    expect(screen.getByText('尝试次数过多，请 5 秒后再试。')).toBeTruthy();

    await act(async () => {
      await vi.advanceTimersByTimeAsync(5000);
    });
    expect(screen.queryByText(/秒后再试/)).toBeNull();
    expect(screen.getByText('绑定家庭').className).not.toContain('button--disabled');
    expect(screen.getByText('绑定家庭').getAttribute('aria-disabled')).toBe('false');

    fireEvent.click(screen.getByText('绑定家庭'));
    await flush();
    expect(apiPost).toHaveBeenCalledTimes(2);
    expect(screen.getByText('尝试次数过多，请 2 秒后再试。')).toBeTruthy();
  });

  it('缺失 Retry-After 时显示普通错误，不进入冷却', async () => {
    apiPost.mockImplementation(() =>
      Promise.reject(
        new MockApiException(
          { code: 'INVITE_UNAVAILABLE', message: '邀请码无效或已过期。', retryable: false },
          400,
          null,
        ),
      ),
    );
    renderPage();
    openJoinAndFillCode();

    fireEvent.click(screen.getByText('绑定家庭'));
    await flush();
    expect(apiPost).toHaveBeenCalledTimes(1);

    expect(screen.getByText('邀请码无效或已过期。')).toBeTruthy();
    expect(screen.queryByText(/秒后再试/)).toBeNull();
    expect(screen.getByText('绑定家庭').className).not.toContain('button--disabled');
  });
});
