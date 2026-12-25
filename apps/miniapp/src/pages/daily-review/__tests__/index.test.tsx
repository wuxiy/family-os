// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { SummaryResult, SummaryView, TaskDraft } from '@family-os/types';

const apiGet = vi.fn<(path: string) => Promise<unknown>>();
const apiPost = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();

vi.mock('@tarojs/taro', () => ({
  default: {
    showToast: vi.fn(async () => undefined),
    navigateTo: vi.fn(async () => undefined),
    navigateBack: vi.fn(async () => undefined),
    reLaunch: vi.fn(async () => undefined),
    getSystemInfoSync: () => ({ statusBarHeight: 20 }),
    request: vi.fn(async () => ({ statusCode: 0, data: null, header: {} })),
    getStorageSync: vi.fn(() => ''),
    setStorageSync: vi.fn(),
    removeStorageSync: vi.fn(),
  },
  useDidShow: vi.fn(),
  useRouter: () => ({ params: {} }),
}));

vi.mock('@tarojs/components', async () => {
  const { createElement } = await import('react');
  return {
    Text: (props: Record<string, unknown>) => createElement('span', props),
    View: (props: Record<string, unknown>) => createElement('div', props),
  };
});

vi.mock('../../../lib/api-client', () => ({
  ApiException: class ApiException extends Error {},
  api: {
    get: (path: string) => apiGet(path),
    post: (path: string, body?: unknown) => apiPost(path, body),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

vi.mock('../../../hooks/useAuth', () => ({ useRequireSession: () => undefined }));

import DailyReviewPage from '../index';

const emptyView: SummaryView = {
  journalDate: '2026-08-24',
  summary: null,
  meta: null,
  stale: false,
  suggestion: null,
  candidates: [],
};

const populatedView: SummaryView = {
  journalDate: '2026-08-24',
  summary: {
    summary: '今天整体平稳。',
    positiveSignals: [],
    attentionPoints: ['睡前节奏偏晚'],
    tomorrowAction: { title: '睡前收玩具', reason: null, steps: [], suggestedWords: null },
  },
  meta: {
    id: 1,
    modelProvider: 'deepseek',
    modelName: 'deepseek-chat',
    promptVersion: 'v2',
    createdAt: '',
    updatedAt: '',
  },
  stale: false,
  suggestion: {
    id: 55,
    familyId: 1,
    sourceSummaryId: 1,
    forDate: '2026-08-24',
    title: '睡前收玩具',
    reason: null,
    steps: [],
    suggestedWords: '我们先收积木好吗',
    status: 'pending',
    feedbackScore: null,
    feedbackNote: null,
    createdAt: '',
    updatedAt: '',
  },
  candidates: [],
};

const taskDraft: TaskDraft = {
  title: '睡前收玩具',
  description: null,
  dueDate: '2026-08-25',
  dueTime: '20:30',
  assignedMemberId: null,
  sensitivityLevel: 'normal',
  sourceType: 'ai_suggestion',
  sourceId: 55,
  confidence: 1,
  clarificationQuestion: null,
};

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <DailyReviewPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('每日回顾页（CEND-AUD-007 关键页面状态）', () => {
  it('无回顾：显示生成入口；生成期间展示生成中状态', async () => {
    let resolveGenerate: (value: SummaryResult) => void;
    apiGet.mockImplementation(async (path) => path === '/c/ai-status'
      ? { cloudAllowed: true, providerDisplayName: 'DeepSeek' } : emptyView);
    apiPost.mockImplementation(
      () => new Promise<SummaryResult>((resolve) => {
        resolveGenerate = resolve;
      }),
    );
    renderPage();

    expect(await screen.findByText('今天还没有生成回顾。')).toBeTruthy();
    fireEvent.click(screen.getByText('生成今日回顾'));

    expect(await screen.findByText('生成中…')).toBeTruthy();
    expect(screen.getByText(/通常需要 10 至 30 秒/)).toBeTruthy();
    resolveGenerate!({} as SummaryResult);
  });

  it('有回顾：展示摘要、模型标识与待确认行动', async () => {
    apiGet.mockResolvedValue(populatedView);
    renderPage();

    expect(await screen.findByText('今天整体平稳。')).toBeTruthy();
    expect(screen.getByText('睡前节奏偏晚')).toBeTruthy();
    expect(screen.getByText(/DeepSeek · deepseek-chat/)).toBeTruthy();
    expect(screen.getByText('确认行动')).toBeTruthy();

    // CEND-UI-002：行动草稿的确认按钮向读屏播报操作对象。
    const confirm = screen.getByText('确认行动');
    expect(confirm.getAttribute('aria-role')).toBe('button');
    const suggestionTitle = populatedView.suggestion?.title ?? '';
    expect(confirm.getAttribute('aria-label')).toContain(suggestionTitle);
  });

  it('确认行动：先建任务草稿再建任务', async () => {
    apiGet.mockResolvedValue(populatedView);
    apiPost.mockResolvedValueOnce(taskDraft).mockResolvedValueOnce({});
    renderPage();
    await screen.findByText('确认行动');

    fireEvent.click(screen.getByText('确认行动'));

    await waitFor(() => expect(apiPost).toHaveBeenCalledTimes(2));
    expect(apiPost.mock.calls[0][0]).toBe('/task-drafts/from-suggestion/55');
    expect(apiPost.mock.calls[1][0]).toBe('/tasks');
  });

  it('回顾加载失败：显示重试错误块', async () => {
    apiGet.mockRejectedValue(new Error('回顾加载失败'));
    renderPage();

    expect(await screen.findByText('回顾加载失败，请稍后重试。')).toBeTruthy();
    expect(screen.getByText('重试')).toBeTruthy();
  });
});

it.each([
  [null, null, '暂无行动建议'],
  ['skipped', null, '已跳过'],
  ['done', null, '已完成'],
  ['pending', 'pending', '已加入计划'],
] as const)('按建议 %s 与任务 %s 显示真实结果', async (status, sourceTaskStatus, text) => {
  apiGet.mockResolvedValue({ ...populatedView, sourceTaskStatus,
    suggestion: status ? { ...populatedView.suggestion, status } : null });
  renderPage();
  expect(await screen.findByText(text)).toBeTruthy();
  expect(screen.queryByText('确认行动')).toBeNull();
});

it('旧版总结在确认前标注更新', async () => {
  apiGet.mockResolvedValue({ ...populatedView, stale: true });
  renderPage();
  expect(await screen.findByText(/记录已更新/)).toBeTruthy();
});

it('许可关闭时不触发生成', async () => {
  apiGet.mockImplementation(async (path) => path === '/c/ai-status'
    ? { cloudAllowed: false, providerDisplayName: 'DeepSeek' } : emptyView);
  renderPage();
  await screen.findByText(/云端 AI 已关闭/);
  fireEvent.click(screen.getByText('生成今日回顾'));
  expect(apiPost).not.toHaveBeenCalled();
});
