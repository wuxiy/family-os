// @vitest-environment jsdom
import type { MemoryCandidate } from '@family-os/types';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryBulkConfirmDialog } from '@/components/memory/MemoryBulkConfirmDialog';
import { MemoryCandidateItem } from '@/components/memory/MemoryCandidateItem';

function candidate(overrides: Partial<MemoryCandidate> = {}): MemoryCandidate {
  return {
    id: 1,
    familyId: 1,
    sourceJournalId: null,
    title: '孩子第一次说完整句子',
    content: '晚饭时说出了第一句完整的话。',
    reason: '成长里程碑',
    status: 'pending',
    sensitivityLevel: 'normal',
    journalDate: '2026-10-24',
    createdAt: '',
    updatedAt: '',
    ...overrides,
  } as MemoryCandidate;
}

const confirmApi = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();

vi.mock('@/lib/api-client', () => ({
  API_BASE: '',
  ApiException: class ApiException extends Error {},
  api: {
    get: vi.fn(),
    post: (path: string, body?: unknown) => confirmApi(path, body),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('MemoryCandidateItem 键盘审阅', () => {
  function renderItem(item: MemoryCandidate, handlers = { onConfirm: vi.fn(), onReject: vi.fn(), onEdit: vi.fn() }) {
    render(<MemoryCandidateItem candidate={item} {...handlers} />);
    return handlers;
  }

  function card(): HTMLElement {
    return document.querySelector('article.candidate-item') as HTMLElement;
  }

  it('卡片可聚焦；Enter 一步确认普通候选', () => {
    const handlers = renderItem(candidate());
    expect(card().tabIndex).toBe(0);

    card().focus();
    fireEvent.keyDown(card(), { key: 'Enter' });

    expect(handlers.onConfirm).toHaveBeenCalledWith({ id: 1, request: undefined });
  });

  it('敏感候选 Enter 三步：查看 → 再次 Enter 装填 → Enter 确认带 confirmSensitive', () => {
    const handlers = renderItem(candidate({ id: 2, sensitivityLevel: 'sensitive' }));

    card().focus();
    fireEvent.keyDown(card(), { key: 'Enter' });
    expect(screen.getByText('来源日期：2026-10-24')).toBeTruthy();
    expect(document.activeElement).toBe(card());
    expect(screen.getByRole('button', { name: '确认保存' })).toBeTruthy();
    expect(handlers.onConfirm).not.toHaveBeenCalled();

    fireEvent.keyDown(card(), { key: 'Enter' });
    expect(screen.getByRole('button', { name: '再次点击确认保存' })).toBeTruthy();
    expect(handlers.onConfirm).not.toHaveBeenCalled();

    fireEvent.keyDown(card(), { key: 'Enter' });
    expect(handlers.onConfirm).toHaveBeenCalledWith({ id: 2, request: { confirmSensitive: true } });
  });

  it('退格跳过候选', () => {
    const handlers = renderItem(candidate());
    fireEvent.keyDown(card(), { key: 'Backspace' });
    expect(handlers.onReject).toHaveBeenCalledWith(1);
  });

  it('编辑态与按钮内按键不触发卡片快捷键', () => {
    const handlers = renderItem(candidate());
    fireEvent.click(screen.getByRole('button', { name: /编辑/ }));
    const input = screen.getByDisplayValue('孩子第一次说完整句子') as HTMLInputElement;
    fireEvent.keyDown(input, { key: 'Enter' });
    fireEvent.keyDown(input, { key: 'Backspace' });
    expect(handlers.onConfirm).not.toHaveBeenCalled();
    expect(handlers.onReject).not.toHaveBeenCalled();
  });

  it('disabled 时卡片快捷键全部失效', () => {
    const handlers = { onConfirm: vi.fn(), onReject: vi.fn(), onEdit: vi.fn() };
    render(<MemoryCandidateItem candidate={candidate()} disabled {...handlers} />);
    fireEvent.keyDown(card(), { key: 'Enter' });
    fireEvent.keyDown(card(), { key: 'Backspace' });
    expect(handlers.onConfirm).not.toHaveBeenCalled();
    expect(handlers.onReject).not.toHaveBeenCalled();
  });
});

describe('MemoryBulkConfirmDialog 两步批量', () => {
  const items = [
    candidate({ id: 1, title: '候选一', reason: '理由一' }),
    candidate({ id: 2, title: '候选二', reason: '理由二' }),
  ];

  function renderDialog(props = {}) {
    render(
      <MemoryBulkConfirmDialog candidates={items} open onClose={() => {}} onConfirmAll={() => {}} {...props} />,
    );
  }

  it('第一步完整展示每条标题与理由，不出现确认按钮', () => {
    renderDialog();

    expect(screen.getByText('候选一')).toBeTruthy();
    expect(screen.getByText('候选二')).toBeTruthy();
    expect(screen.getByText('为什么值得保存：理由一')).toBeTruthy();
    expect(screen.getByText('将保存 2 条记忆候选')).toBeTruthy();
    expect(screen.queryByRole('button', { name: /确认全部保存/ })).toBeNull();
    expect(screen.getByRole('button', { name: '我已逐条看过' })).toBeTruthy();
  });

  it('第二步才出现确认全部按钮并触发回调', () => {
    const onConfirmAll = vi.fn();
    renderDialog({ onConfirmAll });

    fireEvent.click(screen.getByRole('button', { name: '我已逐条看过' }));
    fireEvent.click(screen.getByRole('button', { name: '确认全部保存（2 条）' }));

    expect(onConfirmAll).toHaveBeenCalledTimes(1);
  });

  it('关闭时重置为第一步', () => {
    const { rerender } = render(<MemoryBulkConfirmDialog candidates={items} open onClose={() => {}} onConfirmAll={() => {}} />);
    fireEvent.click(screen.getByRole('button', { name: '我已逐条看过' }));
    rerender(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryBulkConfirmDialog candidates={items} open={false} onClose={() => {}} onConfirmAll={() => {}} />
      </QueryClientProvider>,
    );
    rerender(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryBulkConfirmDialog candidates={items} open onClose={() => {}} onConfirmAll={() => {}} />
      </QueryClientProvider>,
    );
    expect(screen.getByRole('button', { name: '我已逐条看过' })).toBeTruthy();
  });
});
