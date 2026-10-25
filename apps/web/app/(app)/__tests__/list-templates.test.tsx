// @vitest-environment jsdom
import type { FamilyList, FamilyListTemplate } from '@family-os/types';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { toast } from 'sonner';
import { FamilyListEditor } from '@/components/lists/FamilyListEditor';
import { ListTemplatePanel } from '@/components/lists/ListTemplatePanel';

vi.mock('sonner', () => ({
  toast: { success: vi.fn(), error: vi.fn() },
}));

const templatesApi = vi.fn<() => Promise<FamilyListTemplate[]>>();
const deleteTemplateApi = vi.fn<(id: number) => Promise<void>>();

vi.mock('@/lib/family-lists', () => ({
  listFamilyListTemplates: () => templatesApi(),
  createFamilyListTemplate: vi.fn(),
  deleteFamilyListTemplate: (id: number) => deleteTemplateApi(id),
}));

const sampleTemplate: FamilyListTemplate = {
  id: 3,
  familyId: 1,
  title: '出门 / 旅行',
  listType: 'packing',
  items: ['身份证件与票务', '充电器与充电线', '常用药品'],
  createdAt: '2026-10-25T00:00:00Z',
  updatedAt: '2026-10-25T00:00:00Z',
};

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(() => {
  cleanup();
});

describe('ListTemplatePanel', () => {
  function renderPanel(onPick = () => {}) {
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={client}>
        <ListTemplatePanel onClose={() => {}} onPick={onPick} onTemplateChanged={() => {}} />
      </QueryClientProvider>,
    );
  }

  it('展示模板卡：类型、条目数与条目预览', async () => {
    templatesApi.mockResolvedValue([sampleTemplate]);
    renderPanel();

    await waitFor(() => expect(document.querySelector('.list-template-title')?.textContent).toContain('出门 / 旅行'));
    expect(screen.getByText('3 项')).toBeTruthy();
    expect(screen.getByText('身份证件与票务')).toBeTruthy();
  });

  it('选择模板回调带完整模板数据', async () => {
    templatesApi.mockResolvedValue([sampleTemplate]);
    const onPick = vi.fn();
    renderPanel(onPick);

    await waitFor(() => expect(screen.getByRole('button', { name: '用这个模板' })).toBeTruthy());
    fireEvent.click(screen.getByRole('button', { name: '用这个模板' }));

    expect(onPick).toHaveBeenCalledWith(sampleTemplate);
  });

  it('删除模板调用 API 并提示成功；失败提示错误', async () => {
    templatesApi.mockResolvedValue([sampleTemplate]);
    deleteTemplateApi.mockResolvedValue(undefined);
    renderPanel();

    await waitFor(() => expect(screen.getByRole('button', { name: '删除模板 出门 / 旅行' })).toBeTruthy());
    fireEvent.click(screen.getByRole('button', { name: '删除模板 出门 / 旅行' }));

    await waitFor(() => expect(deleteTemplateApi).toHaveBeenCalledWith(3));
    expect(toast.success).toHaveBeenCalledWith('模板已删除');

    deleteTemplateApi.mockRejectedValueOnce(new Error('boom'));
    fireEvent.click(screen.getByRole('button', { name: '删除模板 出门 / 旅行' }));
    await waitFor(() => expect(toast.error).toHaveBeenCalledWith('模板删除失败'));
  });

  it('无模板时显示空态', async () => {
    templatesApi.mockResolvedValue([]);
    renderPanel();

    await waitFor(() => expect(screen.getByText('还没有模板。编辑一张清单时可以把它保存为模板。')).toBeTruthy());
  });
});

describe('FamilyListEditor 模板能力', () => {
  function listItem(id: number, content: string, quantity: string | null) {
    return {
      id,
      listId: 9,
      position: id,
      content,
      quantity,
      note: null,
      checked: false,
      checkedAt: null,
      createdAt: '',
      updatedAt: '',
    };
  }

  it('seed 预填标题、类型与条目，创建请求走既有路径', async () => {
    const onCreate = vi.fn<(request: import('@family-os/types').FamilyListRequest) => Promise<unknown>>().mockResolvedValue(undefined);
    render(
      <FamilyListEditor
        seed={{ title: '出门 / 旅行', listType: 'packing', items: ['充电器', '药品'] }}
        onCancel={() => {}}
        onCreate={onCreate}
        onUpdate={async () => undefined}
      />,
    );

    expect((screen.getByLabelText('标题') as HTMLInputElement).value).toBe('出门 / 旅行');
    expect((screen.getByLabelText('第 1 项内容') as HTMLInputElement).value).toBe('充电器');
    expect((screen.getByLabelText('第 2 项内容') as HTMLInputElement).value).toBe('药品');

    fireEvent.click(screen.getByRole('button', { name: '创建清单' }));
    await waitFor(() => expect(onCreate).toHaveBeenCalledTimes(1));
    expect(onCreate.mock.calls[0][0]).toMatchObject({
      title: '出门 / 旅行',
      listType: 'packing',
      sourceType: 'manual',
      items: [
        { content: '充电器', quantity: null, note: null },
        { content: '药品', quantity: null, note: null },
      ],
    });
  });

  it('编辑模式保存为模板：条目文本带数量并入', async () => {
    const list = {
      id: 9,
      familyId: 1,
      title: '周末采购',
      listType: 'shopping',
      targetDate: null,
      status: 'active',
      sourceType: 'manual',
      sourceDraftKey: null,
      sensitivityLevel: 'normal',
      completedAt: null,
      createdAt: '',
      updatedAt: '',
      items: [listItem(1, '纸尿裤', '2 包'), listItem(2, '洗衣液', null)],
    } satisfies FamilyList;
    const onSaveAsTemplate = vi.fn<(request: import('@family-os/types').FamilyListTemplateRequest) => Promise<unknown>>().mockResolvedValue(undefined);
    render(
      <FamilyListEditor
        list={list}
        onCancel={() => {}}
        onCreate={async () => undefined}
        onUpdate={async () => undefined}
        onSaveAsTemplate={onSaveAsTemplate}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: /保存为模板/ }));

    await waitFor(() => expect(onSaveAsTemplate).toHaveBeenCalledTimes(1));
    expect(onSaveAsTemplate.mock.calls[0][0]).toEqual({
      title: '周末采购',
      listType: 'shopping',
      items: ['纸尿裤 ×2 包', '洗衣液'],
    });
  });

  it('未提供 onSaveAsTemplate 时不显示保存为模板按钮', () => {
    render(
      <FamilyListEditor
        seed={{ title: 'x', listType: 'other', items: ['a'] }}
        onCancel={() => {}}
        onCreate={async () => undefined}
        onUpdate={async () => undefined}
      />,
    );
    expect(screen.queryByRole('button', { name: /保存为模板/ })).toBeNull();
  });
});
