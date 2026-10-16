// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const apiGet = vi.fn<(path: string) => Promise<unknown>>();
const apiPost = vi.fn();

vi.mock('@/lib/api-client', () => ({
  API_BASE: 'http://localhost:8080/api/v1',
  ApiException: class ApiException extends Error {},
  api: { get: (path: string) => apiGet(path), post: (...args: unknown[]) => apiPost(...args) },
}));
vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

import HomePage from '../page';
import JournalPage from '../journal/page';
import MemoryPage from '../memory/page';

const cases = [
  { name: '今日建议', Page: HomePage, endpoint: '/suggestions', errorTitle: '今日建议加载失败', emptyText: '从今天的一条记录开始' },
  { name: '当天记录', Page: JournalPage, endpoint: '/journals?', errorTitle: '当天记录加载失败', emptyText: '这一天还没有记录。' },
  { name: '家庭记忆', Page: MemoryPage, endpoint: '/memories/recent', errorTitle: '家庭记忆加载失败', emptyText: '还没有已保存的家庭记忆。' },
];

let failedEndpoint: string | null;
const clients: QueryClient[] = [];

beforeEach(() => {
  failedEndpoint = null;
  vi.clearAllMocks();
  apiGet.mockImplementation(async (path) => {
    if (failedEndpoint && path.startsWith(failedEndpoint)) throw new Error('连接暂时中断');
    if (path === '/suggestions' || path === '/child/insight') return null;
    if (path === '/ai/settings') return { provider: 'deepseek', cloudAllowed: false };
    return [];
  });
});

afterEach(() => {
  cleanup();
  clients.splice(0).forEach((client) => client.clear());
});

function renderPage(Page: (typeof cases)[number]['Page']) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } });
  clients.push(client);
  render(<QueryClientProvider client={client}><Page /></QueryClientProvider>);
}

describe.each(cases)('$name 查询状态', ({ Page, endpoint, errorTitle, emptyText }) => {
  it('读取失败不显示空态，重试成功后才显示真实空态', async () => {
    failedEndpoint = endpoint;
    renderPage(Page);
    await screen.findByText(errorTitle);
    expect(screen.queryByText(emptyText)).toBeNull();
    expect(screen.queryByRole('heading', { name: '0 条家庭记忆' })).toBeNull();

    failedEndpoint = null;
    fireEvent.click(screen.getByRole('button', { name: '重试' }));
    await screen.findByText(emptyText);
    expect(screen.queryByText(errorTitle)).toBeNull();
  });

  it('读取成功且没有数据时正常显示空态', async () => {
    renderPage(Page);
    await screen.findByText(emptyText);
    expect(screen.queryByText(errorTitle)).toBeNull();
  });
});

it('云端 AI 关闭时禁用草稿提交，保留手动清单入口', async () => {
  renderPage(HomePage);
  await screen.findByRole('link', { name: '手动新建清单' });
  const input = screen.getByPlaceholderText('交代一件家里的事...') as HTMLInputElement;
  expect(input.disabled).toBe(true);
  expect((screen.getByRole('button', { name: '整理为草稿' }) as HTMLButtonElement).disabled).toBe(true);
  fireEvent.change(input, { target: { value: '准备周末出门' } });
  fireEvent.submit(input.closest('form')!);
  expect(apiPost).not.toHaveBeenCalled();
});
