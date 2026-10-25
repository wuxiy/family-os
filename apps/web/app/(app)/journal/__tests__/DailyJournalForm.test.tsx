// @vitest-environment jsdom
import type { DailyJournal, FamilyMember, JournalRequest } from '@family-os/types';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { DailyJournalForm } from '@/components/journal/DailyJournalForm';
import { journalDraftKey, readJournalDraft, readJournalLastUsed, saveJournalDraft, saveJournalLastUsed } from '@/lib/journal-draft';

const members: FamilyMember[] = [
  {
    id: 1,
    familyId: 1,
    displayName: '爸爸',
    role: 'father',
    birthDate: null,
    notes: null,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
  },
  {
    id: 2,
    familyId: 1,
    displayName: '妈妈',
    role: 'mother',
    birthDate: null,
    notes: null,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
  },
];

function baseRequest(overrides: Partial<JournalRequest> = {}): JournalRequest {
  return {
    journalDate: '2026-10-25',
    authorMemberId: null,
    content: '',
    involvedMemberIds: [],
    tags: [],
    mood: null,
    hasConflict: false,
    memorableMoment: '',
    tomorrowAttention: '',
    sensitivityLevel: 'normal',
    aiAllowed: true,
    memoryCandidateAllowed: true,
    ...overrides,
  };
}

function renderForm(props: Partial<Parameters<typeof DailyJournalForm>[0]> = {}) {
  const onSubmit = vi.fn<(request: JournalRequest) => Promise<boolean>>().mockResolvedValue(true);
  const onDone = vi.fn<(date: string) => void>();
  render(
    <DailyJournalForm
      members={members}
      submitting={false}
      defaultJournalDate="2026-10-25"
      onSubmit={onSubmit}
      onDone={onDone}
      {...props}
    />,
  );
  return { onSubmit, onDone };
}

function contentTextarea(): HTMLTextAreaElement {
  return screen.getByPlaceholderText('写真实发生的事，不用整理成报告。') as HTMLTextAreaElement;
}

function typeContent(value: string) {
  fireEvent.change(contentTextarea(), { target: { value } });
}

beforeEach(() => {
  window.localStorage.clear();
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('草稿保护', () => {
  it('存在当日草稿时提示恢复，恢复后表单还原且提示消失', () => {
    saveJournalDraft(baseRequest({ content: '今晚孩子自己收了玩具', tags: ['育儿'], mood: 'tired' }));
    renderForm();

    expect(screen.getByText('这一天有未提交的草稿。')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: '恢复草稿' }));

    expect(contentTextarea().value).toBe('今晚孩子自己收了玩具');
    expect(screen.getByRole('button', { name: '育儿' }).className).toContain('selected');
    expect(screen.getByRole('button', { name: '疲惫' }).className).toContain('selected');
    expect(screen.queryByText('这一天有未提交的草稿。')).toBeNull();
  });

  it('放弃草稿会删除本地存储并隐藏提示', () => {
    saveJournalDraft(baseRequest({ content: '写了一半' }));
    renderForm();

    fireEvent.click(screen.getByRole('button', { name: '放弃' }));

    expect(screen.queryByText('这一天有未提交的草稿。')).toBeNull();
    expect(window.localStorage.getItem(journalDraftKey('2026-10-25'))).toBeNull();
  });

  it('其他日期的草稿不显示恢复提示', () => {
    saveJournalDraft(baseRequest({ journalDate: '2026-10-24', content: '昨天的草稿' }));
    renderForm();

    expect(screen.queryByText('这一天有未提交的草稿。')).toBeNull();
  });

  it('输入即自动保存草稿，提交成功后清除并记住上次使用', async () => {
    const { onSubmit } = renderForm();
    typeContent('今天全家去公园');
    fireEvent.click(screen.getByRole('button', { name: '爸爸' }));

    await waitFor(() => expect(readJournalDraft('2026-10-25')?.content).toBe('今天全家去公园'));

    fireEvent.click(screen.getByRole('button', { name: '保存，再记一条' }));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledTimes(1));

    expect(readJournalDraft('2026-10-25')).toBeNull();
    expect(readJournalLastUsed()).toEqual({
      involvedMemberIds: [1],
      tags: [],
      mood: null,
    });
    expect(screen.queryByText('这一天有未提交的草稿。')).toBeNull();
  });

  it('编辑已有记录时不写草稿也不显示恢复提示', () => {
    const editing = baseRequest({ content: '已有记录内容' });
    renderForm({ initialValue: editing });

    typeContent('已有记录内容（修改）');

    expect(readJournalDraft('2026-10-25')).toBeNull();
    expect(screen.queryByText('这一天有未提交的草稿。')).toBeNull();
  });

  it('清空按钮会一并清除已保存的草稿', () => {
    renderForm();
    typeContent('写了一半');
    expect(readJournalDraft('2026-10-25')?.content).toBe('写了一半');

    fireEvent.click(screen.getByRole('button', { name: '清空' }));

    expect(readJournalDraft('2026-10-25')).toBeNull();
    expect(contentTextarea().value).toBe('');
  });
});

describe('上次默认套用', () => {
  it('展示上次使用的成员、标签与情绪，一键套用后生效并隐藏建议行', () => {
    saveJournalLastUsed(baseRequest({ involvedMemberIds: [1, 2], tags: ['育儿'], mood: 'happy' }));
    renderForm();

    expect(screen.getByText('上次记录用了')).toBeTruthy();
    expect(screen.getByRole('button', { name: '一键套用' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: '爸爸' })?.className).not.toContain('selected');

    fireEvent.click(screen.getByRole('button', { name: '一键套用' }));

    expect(screen.getByRole('button', { name: '爸爸' }).className).toContain('selected');
    expect(screen.getByRole('button', { name: '妈妈' }).className).toContain('selected');
    expect(screen.getByRole('button', { name: '育儿' }).className).toContain('selected');
    expect(screen.getByRole('button', { name: '开心' }).className).toContain('selected');
    expect(screen.queryByRole('button', { name: '一键套用' })).toBeNull();
  });

  it('已手动选择过成员、标签或情绪时不再显示建议', () => {
    saveJournalLastUsed(baseRequest({ involvedMemberIds: [1], tags: [], mood: null }));
    renderForm();

    fireEvent.click(screen.getByRole('button', { name: '妈妈' }));

    expect(screen.queryByText('上次记录用了')).toBeNull();
  });

  it('已不存在的成员 ID 被过滤，不渲染无效建议', () => {
    saveJournalLastUsed(baseRequest({ involvedMemberIds: [1, 99], tags: [], mood: null }));
    renderForm();

    expect(screen.getByText('上次记录用了')).toBeTruthy();
    const suggestion = screen.getByText('上次记录用了').closest('.journal-last-used');
    expect(suggestion?.textContent).toContain('爸爸');
    expect(suggestion?.textContent).not.toContain('undefined');
  });
});

describe('可选补充折叠', () => {
  function optionalDetails(): HTMLDetailsElement {
    return document.querySelector('details.journal-optional-disclosure') as HTMLDetailsElement;
  }

  function fieldTextarea(labelText: string): HTMLTextAreaElement {
    const field = screen.getByText(labelText).closest('label');
    return field?.querySelector('textarea') as HTMLTextAreaElement;
  }

  it('新建时默认收起，编辑含补充内容的记录时自动展开', () => {
    renderForm();
    expect(optionalDetails().open).toBe(false);
    cleanup();

    renderForm({
      initialValue: baseRequest({ content: '已有记录', memorableMoment: '第一次说完整句子' }),
    });
    expect(optionalDetails().open).toBe(true);
  });

  it('填写补充内容后折叠标题显示已填标记', () => {
    renderForm();

    fireEvent.change(fieldTextarea('值得保存的瞬间'), { target: { value: '第一次自己穿上鞋' } });

    expect(screen.getByText('已填：值得保存的瞬间')).toBeTruthy();
  });

  it('折叠状态下已填写内容保留，不会因收起丢失', () => {
    renderForm({
      initialValue: baseRequest({ content: '已有记录', memorableMoment: '第一次自己穿上鞋', tomorrowAttention: '明天早点睡' }),
    });

    expect(fieldTextarea('值得保存的瞬间').value).toBe('第一次自己穿上鞋');
    expect(optionalDetails().open).toBe(true);
  });
});

describe('类型兼容', () => {
  it('接受 DailyJournal 转换后的编辑值', () => {
    const journal = {
      id: 1,
      familyId: 1,
      journalDate: '2026-10-25',
      authorMemberId: 1,
      content: '内容',
      involvedMemberIds: [2],
      tags: ['伴侣'],
      mood: 'relaxed',
      hasConflict: false,
      memorableMoment: null,
      tomorrowAttention: null,
      sensitivityLevel: 'normal',
      aiAllowed: true,
      memoryCandidateAllowed: true,
      createdAt: '2026-10-25T10:00:00Z',
      updatedAt: '2026-10-25T10:00:00Z',
    } satisfies DailyJournal;
    renderForm({
      initialValue: {
        journalDate: journal.journalDate,
        authorMemberId: journal.authorMemberId,
        content: journal.content,
        involvedMemberIds: journal.involvedMemberIds,
        tags: journal.tags,
        mood: journal.mood,
        hasConflict: journal.hasConflict,
        memorableMoment: journal.memorableMoment,
        tomorrowAttention: journal.tomorrowAttention,
        sensitivityLevel: journal.sensitivityLevel,
        aiAllowed: journal.aiAllowed,
        memoryCandidateAllowed: journal.memoryCandidateAllowed,
      },
    });

    expect(contentTextarea().value).toBe('内容');
  });
});
