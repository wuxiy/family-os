// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { AiSuggestion, DailyJournal, FamilyTask, MemoryCandidate } from '@family-os/types';

const apiGet = vi.fn<(path: string) => Promise<unknown>>();

vi.mock('@tarojs/taro', () => ({
  default: {
    switchTab: vi.fn(async () => undefined),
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
    post: vi.fn(),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

vi.mock('../../../hooks/useAuth', async () => {
  const { useQuery } = await import('@tanstack/react-query');
  return {
    useRequireSession: () => undefined,
    // 今日页问候需要身份（CEND-UI-004）；与真实 hook 同一 queryKey。
    useSessionMe: () =>
      useQuery({ queryKey: ['c-me'], queryFn: () => apiGet('/c/auth/me') }),
  };
});

import Taro from '@tarojs/taro';
import TodayPage from '../index';

const suggestion: AiSuggestion = {
  id: 1,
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
};

const task: FamilyTask = {
  id: 2,
  familyId: 1,
  title: '晚饭后散步',
  description: null,
  assignedMemberId: null,
  dueDate: '2026-08-24',
  dueTime: '19:30',
  status: 'pending',
  sourceType: 'manual',
  sourceId: null,
  sensitivityLevel: 'normal',
  feedbackScore: null,
  feedbackNote: null,
  outcomeFeedback: null,
  createdAt: '',
  updatedAt: '',
};

const candidate: MemoryCandidate = {
  id: 3,
  familyId: 1,
  sourceSummaryId: null,
  sourceType: 'ai_summary',
  sourceId: 9,
  journalDate: '2026-08-23',
  sourceJournalIds: [],
  title: '孩子第一次自己睡整夜',
  content: '内容',
  reason: '连续三天稳定入睡',
  sensitivityLevel: 'normal',
  status: 'pending',
  createdAt: '',
  updatedAt: '',
};

function respondWith(overrides: Record<string, () => Promise<unknown>> = {}) {
  apiGet.mockImplementation((path: string) => {
    if (path.startsWith('/suggestions')) {
      return overrides['/suggestions']?.() ?? Promise.resolve(suggestion);
    }
    if (path.startsWith('/tasks')) {
      return overrides['/tasks']?.() ?? Promise.resolve([task]);
    }
    if (path.startsWith('/journals')) {
      return Promise.resolve([] as DailyJournal[]);
    }
    if (path.startsWith('/c/auth/me')) {
      return Promise.resolve({
        member: { accountId: 1, memberId: 1, displayName: '爸爸', role: 'father', familyId: 1 },
        family: { id: 1, name: '我们的家', timezone: 'Asia/Shanghai' },
        identities: [],
      });
    }
    if (path.startsWith('/memory-candidates')) {
      const handler = overrides['/memory-candidates'];
      if (handler) {
        return handler();
      }
      return Promise.resolve([candidate]);
    }
    return Promise.reject(new Error(`unexpected GET ${path}`));
  });
}

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <TodayPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('今日页（CEND-AUD-004）', () => {
  it('成功态：焦点行动、任务与待确认记忆候选同时展示', async () => {
    respondWith();

    renderPage();

    expect(await screen.findByText('睡前收玩具')).toBeTruthy();
    expect(await screen.findByText('晚饭后散步')).toBeTruthy();
    expect(await screen.findByText('孩子第一次自己睡整夜')).toBeTruthy();
    expect(screen.getByText('去确认 ›')).toBeTruthy();
  });

  it('读屏语义：主操作与行按钮带角色与完整操作标签（CEND-UI-002）', async () => {
    respondWith();

    renderPage();

    const cta = await screen.findByText('查看行动回顾');
    fireEvent.click(cta);
    expect(Taro.navigateTo).toHaveBeenCalledWith({ url: '/pages/daily-review/index?date=2026-08-23' });
    expect(cta.getAttribute('aria-role')).toBe('button');
    expect(cta.getAttribute('aria-label')).toContain('睡前收玩具');

    const candidateRow = screen.getByText('去确认 ›').closest('[aria-role="button"]');
    fireEvent.click(candidateRow!);
    expect(Taro.navigateTo).toHaveBeenCalledWith({ url: '/pages/memory/index?id=3' });
    expect(candidateRow?.getAttribute('aria-label')).toContain('孩子第一次自己睡整夜');

    const historyRow = screen.getByText('查看记录 ›').closest('[aria-role="button"]');
    expect(historyRow?.getAttribute('aria-role')).toBe('button');
  });

  it('标题按时段问候并带上称呼（CEND-UI-004）', async () => {
    respondWith();

    renderPage();

    expect(await screen.findByText(/(早上好|下午好|晚上好)，爸爸/)).toBeTruthy();
    // 分组标签是安静的 muted 小字而非加粗标题（CEND-UI-003）。
    const label = screen.getByText('待确认的家庭记忆');
    expect(label.className).toBe('block-label');
  });

  it('记忆候选加载失败只影响本区块，其他内容照常展示', async () => {
    respondWith({ '/memory-candidates': () => Promise.reject(new Error('记忆候选加载失败')) });

    renderPage();

    expect(await screen.findByText('睡前收玩具')).toBeTruthy();
    expect(await screen.findByText('晚饭后散步')).toBeTruthy();
    expect(await screen.findByText('记忆候选加载失败')).toBeTruthy();
    expect(screen.getByText('重试')).toBeTruthy();
  });

  it('记忆候选为空时显示空态文案', async () => {
    respondWith({ '/memory-candidates': () => Promise.resolve([]) });

    renderPage();

    expect(await screen.findByText('暂无待确认的家庭记忆候选。')).toBeTruthy();
    expect(await screen.findByText('晚饭后散步')).toBeTruthy();
  });

  it('等待候选接口返回前展示骨架而不隐藏其他区块', async () => {
    respondWith({ '/memory-candidates': () => new Promise(() => undefined) });

    renderPage();

    expect(await screen.findByText('晚饭后散步')).toBeTruthy();
    await waitFor(() => expect(screen.getByText('待确认的家庭记忆')).toBeTruthy());
  });
});

it.each([null, undefined])('无建议 %s 显示引导', async (value) => {
  respondWith({ '/suggestions': async () => value });
  renderPage();
  expect(await screen.findByText(/今天还没有待确认/)).toBeTruthy();
  expect(screen.queryByText(/undefined/)).toBeNull();
});

it('已有对应任务时前往计划反馈，敏感候选不显示标题', async () => {
  respondWith({
    '/tasks': async () => [{ ...task, sourceType: 'ai_suggestion', sourceId: suggestion.id }],
    '/memory-candidates': async () => [{ ...candidate, sensitivityLevel: 'sensitive' }],
  });
  renderPage();
  fireEvent.click(await screen.findByText('完成后反馈'));
  expect(Taro.switchTab).toHaveBeenCalledWith({ url: '/pages/plan/index' });
  await screen.findByText(/敏感记忆候选/);
  expect(screen.queryByText(candidate.title)).toBeNull();
});
