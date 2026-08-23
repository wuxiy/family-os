// @vitest-environment jsdom
import type { AiSettings, CreatedInviteCode, Family, FamilyMember, Features, InviteCode } from '@family-os/types';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const apiGet = vi.fn<(path: string) => Promise<unknown>>();
const listInviteCodes = vi.fn<() => Promise<InviteCode[]>>();
const createInviteCode = vi.fn<(body: { memberId: number }) => Promise<CreatedInviteCode>>();
const revokeInviteCode = vi.fn<(id: number) => Promise<void>>();

vi.mock('@/lib/api-client', () => ({
  API_BASE: 'http://localhost:8080/api/v1',
  ApiException: class ApiException extends Error {
    constructor(public error: { code: string; message: string; retryable: boolean }) {
      super(error.message);
    }
  },
  api: {
    get: (path: string) => apiGet(path),
    post: vi.fn(),
    put: vi.fn(),
    patch: vi.fn(),
    del: vi.fn(),
  },
}));

vi.mock('@/lib/invite-codes', () => ({
  listInviteCodes: () => listInviteCodes(),
  createInviteCode: (body: { memberId: number }) => createInviteCode(body),
  revokeInviteCode: (id: number) => revokeInviteCode(id),
}));

vi.mock('@/lib/auth', () => ({ logout: vi.fn() }));
vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }) }));
vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

import SettingsPage from '../page';

const family: Family = { id: 1, name: '测试家庭', timezone: 'Asia/Shanghai', createdAt: '', updatedAt: '' };
const member: FamilyMember = {
  id: 2,
  familyId: 1,
  displayName: '小满',
  role: 'child',
  birthDate: null,
  notes: null,
  createdAt: '',
  updatedAt: '',
};
const aiSettings: AiSettings = {
  provider: 'deepseek',
  modelName: 'deepseek-chat',
  baseUrl: '',
  promptVersion: 'v2',
  cloudAllowed: true,
  fakeResponseEnabled: false,
  apiKeyConfigured: true,
};
const activeInvite: InviteCode = {
  id: 11,
  codeHint: 'AB******',
  targetMemberId: 2,
  targetMemberName: '小满',
  expiresAt: '2026-08-25T00:00:00Z',
  usedAt: null,
  disabledAt: null,
  createdAt: '2026-08-24T00:00:00Z',
  status: 'active',
};

function setupResponses(features: Features) {
  apiGet.mockImplementation(async (path: string) => {
    switch (path) {
      case '/families/me':
        return family;
      case '/members':
        return [member];
      case '/ai/settings':
        return aiSettings;
      case '/features':
        return features;
      default:
        throw new Error(`unexpected GET ${path}`);
    }
  });
}

function renderSettings() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <SettingsPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('设置页邀请码区块的功能开关（CEND-AUD-002）', () => {
  it('C 端关闭：不请求 /invite-codes，也不渲染家庭邀请码区块', async () => {
    setupResponses({ cEndEnabled: false });

    renderSettings();

    await waitFor(() => expect(apiGet).toHaveBeenCalledWith('/features'));
    // 等 features 落定后再断言邀请码区块从未被请求、从未渲染。
    await waitFor(() => expect(screen.getByText('家庭档案')).toBeTruthy());
    expect(listInviteCodes).not.toHaveBeenCalled();
    expect(apiGet).not.toHaveBeenCalledWith('/invite-codes');
    expect(screen.queryByText('家庭邀请码')).toBeNull();
    expect(screen.queryByRole('button', { name: /生成邀请码/ })).toBeNull();
  });

  it('C 端开启：展示列表，创建与撤销可用', async () => {
    setupResponses({ cEndEnabled: true });
    listInviteCodes.mockResolvedValue([activeInvite]);
    createInviteCode.mockResolvedValue({
      id: 12,
      code: 'ABCDEFGH',
      targetMemberId: 2,
      targetMemberName: '小满',
      expiresAt: '2026-08-25T00:00:00Z',
    });
    revokeInviteCode.mockResolvedValue(undefined);

    renderSettings();

    await waitFor(() => expect(listInviteCodes).toHaveBeenCalled());
    expect(await screen.findByText('家庭邀请码')).toBeTruthy();
    expect(await screen.findByText('AB****** · 小满')).toBeTruthy();

    fireEvent.change(screen.getByLabelText('指定成员'), { target: { value: '2' } });
    fireEvent.click(screen.getByRole('button', { name: /生成邀请码/ }));
    await waitFor(() => expect(createInviteCode).toHaveBeenCalledWith({ memberId: 2 }));

    fireEvent.click(screen.getByRole('button', { name: '撤销' }));
    await waitFor(() => expect(revokeInviteCode).toHaveBeenCalledWith(11));
  });
});
