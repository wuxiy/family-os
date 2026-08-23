// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { FamilyTask } from '@family-os/types';

const apiGet = vi.fn<(path: string) => Promise<unknown>>();
const apiPost = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();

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
}));

vi.mock('@tarojs/components', async () => {
  const { createElement } = await import('react');
  return {
    Text: (props: Record<string, unknown>) => createElement('span', props),
    View: (props: Record<string, unknown>) => createElement('div', props),
    Textarea: (props: Record<string, unknown>) =>
      createElement('textarea', {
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
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

vi.mock('../../../hooks/useAuth', () => ({ useRequireSession: () => undefined }));

import PlanPage from '../index';
import { addDaysIso, todayIso } from '../../../lib/date';

const today = todayIso();

function task(id: number, title: string, dueDate: string | null): FamilyTask {
  return {
    id,
    familyId: 1,
    title,
    description: null,
    assignedMemberId: null,
    dueDate,
    dueTime: null,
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
}

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <PlanPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('家庭计划页（CEND-AUD-007 关键页面状态）', () => {
  it('today 与 overdue 两次独立请求并分别分组渲染', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path === '/tasks?scope=today') {
        return Promise.resolve([task(1, '晚饭后散步', today)]);
      }
      if (path === '/tasks?scope=overdue') {
        return Promise.resolve([task(2, '昨天的绘本', addDaysIso(today, -1))]);
      }
      return Promise.reject(new Error(`unexpected GET ${path}`));
    });
    renderPage();

    expect(await screen.findByText('晚饭后散步')).toBeTruthy();
    expect(screen.getByText('昨天的绘本')).toBeTruthy();
    expect(apiGet).toHaveBeenCalledWith('/tasks?scope=today');
    expect(apiGet).toHaveBeenCalledWith('/tasks?scope=overdue');
  });

  it('完成任务：反馈 sheet 收集 feedbackScore 后提交 complete', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path === '/tasks?scope=today') {
        return Promise.resolve([task(1, '晚饭后散步', today)]);
      }
      return Promise.resolve([]);
    });
    apiPost.mockResolvedValue({});
    renderPage();
    await screen.findByText('晚饭后散步');

    fireEvent.click(screen.getAllByText('○')[0]);
    expect(await screen.findByText('完成这项任务')).toBeTruthy();

    fireEvent.click(screen.getByText('5'));
    fireEvent.click(screen.getByText('确认完成'));

    await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/tasks/1/complete', { feedbackScore: 5, feedbackNote: null }));
  });

  it('跳过任务：提交 skip 命令', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path === '/tasks?scope=today') {
        return Promise.resolve([task(3, '去公园', today)]);
      }
      return Promise.resolve([]);
    });
    apiPost.mockResolvedValue({});
    renderPage();
    await screen.findByText('去公园');

    fireEvent.click(screen.getByText('跳过'));
    expect(await screen.findByText('跳过这项任务')).toBeTruthy();

    fireEvent.click(screen.getByText('2'));
    fireEvent.click(screen.getByText('确认跳过'));

    await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/tasks/3/skip', { feedbackScore: 2, feedbackNote: null }));
  });

  it('overdue 失败只影响逾期区，今日任务照常渲染', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path === '/tasks?scope=today') {
        return Promise.resolve([task(1, '晚饭后散步', today)]);
      }
      return Promise.reject(new Error('逾期加载失败'));
    });
    renderPage();

    expect(await screen.findByText('晚饭后散步')).toBeTruthy();
    expect(await screen.findByText('逾期任务加载失败。')).toBeTruthy();
    expect(screen.queryByText('没有逾期任务。')).toBeNull();
  });
});
