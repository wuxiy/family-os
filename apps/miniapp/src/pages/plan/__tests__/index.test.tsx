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

    // CEND-UI-002：勾选控件对读屏播报完整操作对象；CEND-UI-011 后
    // 行内不再有常驻「跳过」，跳过动作只出现在反馈 sheet 内。
    // 页面先渲染逾期区再渲染今日区，因此第一行属于逾期的「昨天的绘本」。
    const checks = screen.getAllByText('○');
    expect(checks).toHaveLength(2);
    expect(checks[0].getAttribute('aria-role')).toBe('button');
    expect(checks[0].getAttribute('aria-label')).toBe('完成任务：昨天的绘本');
    expect(checks[1].getAttribute('aria-label')).toBe('完成任务：晚饭后散步');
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
    expect(await screen.findByText('这项行动完成得如何？')).toBeTruthy();
    expect(screen.getByText('这项行动完成得如何？').closest('[aria-role="dialog"]')).not.toBeNull();

    fireEvent.click(screen.getByText('5'));
    fireEvent.click(screen.getByText('完成任务'));

    await waitFor(() => expect(apiPost).toHaveBeenCalledWith('/tasks/1/complete', { feedbackScore: 5, feedbackNote: null }));
  });

  it('跳过任务：sheet 内提交 skip 命令（CEND-UI-011）', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path === '/tasks?scope=today') {
        return Promise.resolve([task(3, '去公园', today)]);
      }
      return Promise.resolve([]);
    });
    apiPost.mockResolvedValue({});
    renderPage();
    await screen.findByText('去公园');

    // 行内没有跳过入口，必须先打开反馈 sheet。
    expect(screen.queryByText('跳过任务')).toBeNull();
    fireEvent.click(screen.getByText('○'));
    expect(await screen.findByText('这项行动完成得如何？')).toBeTruthy();

    fireEvent.click(screen.getByText('2'));
    const skip = screen.getByText('跳过任务');
    expect(skip.getAttribute('aria-role')).toBe('button');
    fireEvent.click(skip);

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
