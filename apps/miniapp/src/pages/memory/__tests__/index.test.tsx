// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { MemoryCandidate } from '@family-os/types';

let selectedId: string | undefined;
const apiGet = vi.fn<(path: string) => Promise<unknown>>();
const apiPost = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();
const apiPatch = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();

vi.mock('@tarojs/taro', () => ({
  default: {
    showToast: vi.fn(async () => undefined),
    reLaunch: vi.fn(async () => undefined),
    navigateTo: vi.fn(async () => undefined),
    navigateBack: vi.fn(async () => undefined),
    getSystemInfoSync: () => ({ statusBarHeight: 20 }),
    request: vi.fn(async () => ({ statusCode: 0, data: null, header: {} })),
    getStorageSync: vi.fn(() => ''),
    setStorageSync: vi.fn(),
    removeStorageSync: vi.fn(),
  },
  useDidShow: vi.fn(),
  useRouter: () => ({ params: { id: selectedId } }),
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
  ApiException: class ApiException extends Error {},
  api: {
    get: (path: string) => apiGet(path),
    post: (path: string, body?: unknown) => apiPost(path, body),
    put: vi.fn(),
    patch: (path: string, body?: unknown) => apiPatch(path, body),
    del: vi.fn(),
  },
}));

vi.mock('../../../hooks/useAuth', () => ({ useRequireSession: () => undefined }));

import MemoryPage from '../index';

function candidate(overrides: Partial<MemoryCandidate>): MemoryCandidate {
  return {
    id: 9,
    familyId: 1,
    sourceSummaryId: null,
    sourceType: 'ai_summary',
    sourceId: 1,
    journalDate: '2026-08-23',
    sourceJournalIds: [],
    title: '孩子第一次自己睡整夜',
    content: '连续三天稳定入睡。',
    reason: '稳定信号',
    sensitivityLevel: 'normal',
    status: 'pending',
    createdAt: '',
    updatedAt: '',
    ...overrides,
  };
}

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  selectedId = undefined;
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('记忆候选页（CEND-AUD-007 关键页面状态）', () => {
  it('普通候选：确认保存直接提交 confirm', async () => {
    apiGet.mockResolvedValue([candidate({})]);
    apiPost.mockResolvedValue({});
    renderPage();

    expect(await screen.findByText('孩子第一次自己睡整夜')).toBeTruthy();
    expect(screen.getByText(/普通候选/).textContent).toContain('家庭可见');
    // CEND-UI-002：决策双钮向读屏播报角色与可用状态。
    expect(screen.getByText('确认保存').getAttribute('aria-role')).toBe('button');
    expect(screen.getByText('暂不保存').getAttribute('aria-disabled')).toBe('false');

    fireEvent.click(screen.getByText('确认保存'));
    await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/memory-candidates/9/confirm', { confirmSensitive: false }));
  });

  it('敏感候选：二次确认可取消，取消不触发写操作', async () => {
    apiGet.mockResolvedValue([candidate({ sensitivityLevel: 'sensitive' })]);
    renderPage();
    await waitFor(() => expect(screen.getByText(/敏感候选/).textContent).toContain('二次确认'));

    fireEvent.click(screen.getByText('确认保存'));
    expect(await screen.findByText('确认保存敏感记忆？')).toBeTruthy();
    expect(screen.getByText('确认保存敏感记忆？').closest('[aria-role="alertdialog"]')).not.toBeNull();

    fireEvent.click(screen.getByText('取消'));
    expect(apiPost).not.toHaveBeenCalled();
    expect(screen.queryByText('确认保存敏感记忆？')).toBeNull();
  });

  it('敏感候选：坚持保存时携带 confirmSensitive=true', async () => {
    apiGet.mockResolvedValue([candidate({ sensitivityLevel: 'sensitive' })]);
    apiPost.mockResolvedValue({});
    renderPage();
    await screen.findByText('确认保存');

    fireEvent.click(screen.getByText('确认保存'));
    fireEvent.click(await screen.findByText('仍要保存'));

    await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/memory-candidates/9/confirm', { confirmSensitive: true }));
  });

  it('拒绝候选：PATCH status=rejected', async () => {
    apiGet.mockResolvedValue([candidate({})]);
    apiPatch.mockResolvedValue({});
    renderPage();
    await screen.findByText('孩子第一次自己睡整夜');

    fireEvent.click(screen.getByText('暂不保存'));
    await waitFor(() => expect(apiPatch).toHaveBeenCalledWith('/memory-candidates/9', { status: 'rejected' }));
  });

  it('无候选：显示完成空态', async () => {
    apiGet.mockResolvedValue([]);
    renderPage();

    expect(await screen.findByText('没有待确认的记忆')).toBeTruthy();
  });

  it('加载失败：显示错误块与重试', async () => {
    apiGet.mockRejectedValue(new Error('候选加载失败'));
    renderPage();

    expect(await screen.findByText('记忆候选加载失败，请稍后重试。')).toBeTruthy();
    expect(screen.getByText('重试')).toBeTruthy();
  });
});

it('从今日打开第二条私密候选时按 ID 审阅和确认', async () => {
  selectedId = '13';
  apiGet.mockResolvedValue([candidate({}), candidate({ id: 13, title: '第二条', sensitivityLevel: 'private' })]);
  apiPost.mockResolvedValue({});
  renderPage();
  await screen.findByText('第二条');
  expect(screen.getByText(/私密候选/)).toBeTruthy();
  fireEvent.click(screen.getByText('确认保存'));
  await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/memory-candidates/13/confirm', { confirmSensitive: false }));
});

it('指定候选不在列表中时不替换成首条', async () => {
  selectedId = '13';
  apiGet.mockResolvedValue([candidate({})]);
  renderPage();
  await screen.findByText(/该候选已处理/);
  expect(screen.queryByText('确认保存')).toBeNull();
});
