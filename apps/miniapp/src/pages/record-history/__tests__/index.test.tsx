// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { DailyJournal, JournalDayStatus } from '@family-os/types';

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

vi.mock('../../../hooks/useAuth', () => ({ useRequireSession: () => undefined }));

import RecordHistoryPage from '../index';
import { addDaysIso, todayIso } from '../../../lib/date';

const today = todayIso();

function journal(id: number, date: string, content: string, createdAt: string): DailyJournal {
  return {
    id,
    familyId: 1,
    authorMemberId: 10,
    journalDate: date,
    content,
    involvedMemberIds: [],
    tags: [],
    mood: null,
    hasConflict: false,
    memorableMoment: null,
    tomorrowAttention: null,
    sensitivityLevel: 'normal',
    aiAllowed: true,
    memoryCandidateAllowed: true,
    createdAt,
    updatedAt: createdAt,
  };
}

const journals: DailyJournal[] = [
  journal(1, addDaysIso(today, -1), '孩子主动收拾了积木。', `2026-08-23T20:10:00`),
  journal(2, addDaysIso(today, -3), '晚饭后全家散步。', `2026-08-21T19:00:00`),
];

const dayStatuses: JournalDayStatus[] = [
  { date: addDaysIso(today, -2), journalCount: 0, recorded: false },
  { date: addDaysIso(today, -1), journalCount: 1, recorded: true },
  { date: today, journalCount: 0, recorded: false },
];

let failDayStatuses = false;

beforeEach(() => {
  vi.clearAllMocks();
  failDayStatuses = false;
  apiGet.mockImplementation((path: string) => {
    if (path.startsWith('/journals?from=')) {
      return Promise.resolve(journals);
    }
    if (path.startsWith('/journals/recent-days')) {
      return failDayStatuses ? Promise.reject(new Error('日历加载失败')) : Promise.resolve(dayStatuses);
    }
    return Promise.reject(new Error(`unexpected GET ${path}`));
  });
});

afterEach(() => {
  cleanup();
});

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <RecordHistoryPage />
    </QueryClientProvider>,
  );
}

describe('记录历史页（CEND-AUD-004）', () => {
  it('默认 30 天分段使用 from/to 契约并按日分组渲染', async () => {
    renderPage();

    await waitFor(() =>
      expect(apiGet).toHaveBeenCalledWith(`/journals?from=${addDaysIso(today, -29)}&to=${today}`));
    expect(await screen.findByText('孩子主动收拾了积木')).toBeTruthy();
    expect(screen.getByText('昨天')).toBeTruthy();
    // 日条来自 recent-days 契约
    expect(apiGet).toHaveBeenCalledWith('/journals/recent-days?days=14');
  });

  it('切换到 7 天分段后按新的 from/to 重新请求', async () => {
    renderPage();
    await screen.findByText('孩子主动收拾了积木');

    // CEND-UI-002：分段作为单选控件播报选中状态。
    expect(screen.getByText('30 天').getAttribute('aria-checked')).toBe('true');
    fireEvent.click(screen.getByText('7 天'));

    await waitFor(() =>
      expect(apiGet).toHaveBeenCalledWith(`/journals?from=${addDaysIso(today, -6)}&to=${today}`));
    expect(await screen.findByText('孩子主动收拾了积木')).toBeTruthy();
    expect(screen.getByText('7 天').getAttribute('aria-checked')).toBe('true');
  });

  it('recent-days 失败只影响日条，列表照常渲染', async () => {
    failDayStatuses = true;
    renderPage();

    expect(await screen.findByText('孩子主动收拾了积木')).toBeTruthy();
    expect(await screen.findByText('最近记录日历加载失败。')).toBeTruthy();
  });

  it('范围内没有记录时展示空态', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path.startsWith('/journals?from=')) {
        return Promise.resolve([]);
      }
      return Promise.resolve(dayStatuses);
    });

    renderPage();

    expect(await screen.findByText('最近 30 天还没有记录。写下第一条吧。')).toBeTruthy();
  });
});
