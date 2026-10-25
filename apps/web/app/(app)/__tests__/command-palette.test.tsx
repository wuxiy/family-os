// @vitest-environment jsdom
import type { SearchItem } from '@family-os/types';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const searchGet = vi.fn<(path: string, signal?: AbortSignal) => Promise<unknown>>();

vi.mock('@/lib/api-client', () => ({
  API_BASE: 'http://localhost:8080/api/v1',
  ApiException: class ApiException extends Error {},
  api: {
    get: (path: string, signal?: AbortSignal) => searchGet(path, signal),
    post: vi.fn(),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

const push = vi.fn<(href: string) => void>();
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push, prefetch: vi.fn() }),
  usePathname: () => '/',
}));

import { CommandPalette } from '@/components/shell/CommandPalette';

function renderPalette(open: boolean, onClose = () => {}) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <CommandPalette open={open} onClose={onClose} />
    </QueryClientProvider>,
  );
}

function input(): HTMLInputElement {
  return screen.getByRole('combobox', { name: '搜索家庭内容或跳转页面' });
}

const taskHit: SearchItem = {
  type: 'task',
  id: 7,
  title: '预约体检',
  snippet: '儿保所年度体检',
  date: '2026-10-26',
  sensitivityLevel: 'normal',
};
const sensitiveJournalHit: SearchItem = {
  type: 'journal',
  id: 9,
  title: null,
  snippet: null,
  date: '2026-10-24',
  sensitivityLevel: 'sensitive',
};

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('CommandPalette', () => {
  it('打开时渲染快捷动作与页面，空查询不发起搜索请求', () => {
    renderPalette(true);

    expect(screen.getAllByRole('option').length).toBeGreaterThan(10);
    expect(screen.getAllByText('记录今天').length).toBeGreaterThanOrEqual(2);
    expect(screen.getByText('家庭周报')).toBeTruthy();
    expect(searchGet).not.toHaveBeenCalled();
  });

  it('未打开时渲染 dialog 但不 showModal', () => {
    renderPalette(false);
    const dialog = document.querySelector('dialog.command-palette') as HTMLDialogElement | null;
    expect(dialog?.open).toBe(false);
  });

  it('输入查询后展示搜索结果，敏感日志隐藏正文', async () => {
    searchGet.mockResolvedValue({ query: '体检', items: [taskHit, sensitiveJournalHit] });
    renderPalette(true);

    fireEvent.change(input(), { target: { value: '体检' } });

    await waitFor(() => expect(screen.getByText('预约体检')).toBeTruthy());
    expect(screen.getByText('儿保所年度体检')).toBeTruthy();
    expect(screen.getByText('敏感记录 · 内容已隐藏，点击查看日期')).toBeTruthy();
    expect(screen.getByText('任务 · 2026-10-26')).toBeTruthy();
    expect(screen.getByText('记录 · 2026-10-24')).toBeTruthy();
    expect(searchGet).toHaveBeenCalledWith(expect.stringContaining('q=%E4%BD%93%E6%A3%80'), expect.anything());
  });

  it('空查询再次输入仅按前缀过滤页面与动作', () => {
    renderPalette(true);

    fireEvent.change(input(), { target: { value: '周报' } });

    const options = screen.getAllByRole('option');
    expect(options.length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('生成周报')).toBeTruthy();
    expect(screen.getByText('家庭周报')).toBeTruthy();
    expect(screen.queryByText('记录今天')).toBeNull();
  });

  it('键盘上下移动并 Enter 导航到选中项', async () => {
    const onClose = vi.fn();
    renderPalette(true, onClose);

    fireEvent.keyDown(input(), { key: 'ArrowDown' });
    fireEvent.keyDown(input(), { key: 'ArrowDown' });
    const active = document.querySelector('.command-palette-item.is-active');
    expect(active?.textContent).toBeTruthy();

    fireEvent.keyDown(input(), { key: 'Enter' });

    expect(onClose).toHaveBeenCalledTimes(1);
    expect(push).toHaveBeenCalledTimes(1);
  });

  it('搜索失败显示错误与重试，重试重新发起请求', async () => {
    searchGet.mockRejectedValueOnce(new Error('boom')).mockResolvedValueOnce({ query: 'x', items: [] });
    renderPalette(true);

    fireEvent.change(input(), { target: { value: '关键词' } });
    await waitFor(() => expect(screen.getByText('搜索失败，请重试。')).toBeTruthy());

    await screen.getByRole('button', { name: '重试' }).click();
    await waitFor(() => expect(searchGet).toHaveBeenCalledTimes(2));
  });
});
