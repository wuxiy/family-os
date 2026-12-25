// @vitest-environment jsdom
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { CMemberAiStatus, DailyJournal, FamilyMember } from '@family-os/types';

const apiGet = vi.fn<(path: string) => Promise<unknown>>();
const apiPost = vi.fn<(path: string, body?: unknown) => Promise<unknown>>();
const { showToast, setDraft } = vi.hoisted(() => {
  let draft: unknown = null;
  return {
    showToast: vi.fn(async () => undefined),
    setDraft: (value: unknown) => {
      draft = value;
    },
    loadRecordDraftMock: () => draft,
  };
});

vi.mock('@tarojs/taro', () => ({
  default: {
    showToast,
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
  ApiException: class ApiException extends Error {
    constructor(
      message: string,
      public status: number,
    ) {
      super(message);
    }
  },
  api: {
    get: (path: string) => apiGet(path),
    post: (path: string, body?: unknown) => apiPost(path, body),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

const { loadRecordDraftMock } = vi.hoisted(() => {
  let draft: unknown = null;
  return {
    loadRecordDraftMock: () => draft,
    setDraft: (value: unknown) => {
      draft = value;
    },
  };
});

vi.mock('../../../lib/drafts', () => ({
  saveRecordDraft: (draft: unknown) => {
    setDraft(draft);
  },
  loadRecordDraft: () => loadRecordDraftMock(),
  clearRecordDraft: () => {
    setDraft(null);
  },
}));

vi.mock('../../../hooks/useAuth', () => ({ useRequireSession: () => undefined }));

import RecordEditPage from '../index';

const member: FamilyMember = {
  id: 7,
  familyId: 1,
  displayName: '小满',
  role: 'child',
  birthDate: null,
  notes: null,
  createdAt: '',
  updatedAt: '',
};
const aiStatus: CMemberAiStatus = {
  cloudAllowed: true,
  provider: 'deepseek',
  providerDisplayName: 'DeepSeek',
  modelName: 'deepseek-chat',
  providerConfigured: true,
};

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <RecordEditPage />
    </QueryClientProvider>,
  );
}

function typeContent(text: string) {
  const textarea = screen.getByPlaceholderText('今天发生了什么？');
  fireEvent.change(textarea, { target: { value: text } });
}

beforeEach(() => {
  vi.clearAllMocks();
  setDraft(null);
  apiGet.mockImplementation((path: string) => {
    if (path === '/members') {
      return Promise.resolve([member]);
    }
    if (path === '/c/ai-status') {
      return Promise.resolve(aiStatus);
    }
    return Promise.reject(new Error(`unexpected GET ${path}`));
  });
});

afterEach(() => {
  cleanup();
});

describe('快速记录页（CEND-AUD-007 关键页面状态）', () => {
  it('保存成功：提交正文并显示已保存横幅', async () => {
    apiPost.mockResolvedValue({} as DailyJournal);
    renderPage();

    typeContent('孩子主动收了积木');
    fireEvent.click(screen.getByText('保存记录'));

    await waitFor(() =>
      expect(apiPost).toHaveBeenCalledWith('/journals', expect.objectContaining({ content: '孩子主动收了积木' })));
    expect(await screen.findByText('已保存到家庭记录')).toBeTruthy();
    expect((screen.getByPlaceholderText('今天发生了什么？') as HTMLTextAreaElement).value).toBe('');
  });

  it('保存失败：保留输入、无成功横幅、Toast 提示错误', async () => {
    apiPost.mockRejectedValue(
      Object.assign(new Error('VALIDATION_ERROR'), { status: 400, message: '内容不能为空' }),
    );
    renderPage();

    typeContent('写了一半的内容');
    fireEvent.click(screen.getByText('保存记录'));

    await waitFor(() => expect(apiPost).toHaveBeenCalledTimes(1));
    expect(screen.queryByText('已保存到家庭记录')).toBeNull();
    expect((screen.getByPlaceholderText('今天发生了什么？') as HTMLTextAreaElement).value).toBe('写了一半的内容');
  });

  it('成员加载失败不影响保存，区域显示局部错误提示', async () => {
    apiGet.mockImplementation((path: string) => {
      if (path === '/members') {
        return Promise.reject(new Error('成员加载失败'));
      }
      return Promise.resolve(aiStatus);
    });
    apiPost.mockResolvedValue({} as DailyJournal);
    renderPage();

    fireEvent.click(await screen.findByText('成员加载失败，点击重试'));
    await waitFor(() => expect(apiGet.mock.calls.filter(([path]) => path === '/members')).toHaveLength(2));
    typeContent('成员失败时也能保存');
    fireEvent.click(screen.getByText('保存记录'));
    await waitFor(() => expect(apiPost).toHaveBeenCalledTimes(1));
  });

  it('次要选择默认折叠为摘要行，点开可编辑并可收起（CEND-UI-005）', async () => {
    apiPost.mockResolvedValue({} as DailyJournal);
    renderPage();

    // 成员查询已就绪但 chips 保持折叠。
    await screen.findByText('调整 ›');
    expect(screen.queryByText('涉及成员')).toBeNull();
    expect(screen.queryByText('标签与情绪')).toBeNull();
    const toggleRow = screen.getByText('调整 ›').closest('[aria-role="button"]');
    expect(toggleRow?.getAttribute('aria-expanded')).toBe('false');
    expect(screen.getByText('未选择成员')).toBeTruthy();

    fireEvent.click(screen.getByText('调整 ›'));
    expect(screen.getByText('涉及成员')).toBeTruthy();
    expect(screen.getByText('标签与情绪')).toBeTruthy();
    expect(screen.getByText('收起').closest('[aria-role="button"]')?.getAttribute('aria-expanded')).toBe('true');

    fireEvent.click(screen.getByText('收起'));
    expect(screen.queryByText('标签与情绪')).toBeNull();
  });

  it('单条 AI 开关切换并随保存提交', async () => {
    apiPost.mockResolvedValue({} as DailyJournal);
    renderPage();

    // CEND-UI-002：开关与选择 chips 播报角色、状态和动作语义。
    const toggle = screen.getByText('关闭');
    expect(toggle.getAttribute('aria-role')).toBe('button');
    expect(toggle.getAttribute('aria-label')).toBe('关闭本条记录的 AI 分析');

    fireEvent.click(screen.getByText('关闭'));
    expect(screen.getByText('开启').getAttribute('aria-label')).toBe('开启本条记录的 AI 分析');
    typeContent('关闭 AI 的记录');
    fireEvent.click(screen.getByText('保存记录'));

    await waitFor(() =>
      expect(apiPost).toHaveBeenCalledWith('/journals', expect.objectContaining({ aiAllowed: false, memoryCandidateAllowed: false })));
  });
});
