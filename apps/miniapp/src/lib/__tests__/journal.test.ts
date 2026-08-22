import { describe, expect, it } from 'vitest';
import { deriveJournalTitle, journalPreview, groupJournalsByDay, canModifyJournal } from '../journal';
import type { DailyJournal } from '@family-os/types';

function journal(overrides: Partial<DailyJournal>): DailyJournal {
  return {
    id: 1,
    familyId: 1,
    authorMemberId: 10,
    journalDate: '2026-08-22',
    content: '内容',
    involvedMemberIds: [],
    tags: [],
    mood: null,
    hasConflict: false,
    memorableMoment: null,
    tomorrowAttention: null,
    sensitivityLevel: 'normal',
    aiAllowed: true,
    memoryCandidateAllowed: true,
    createdAt: '2026-08-22T19:42:00+08:00',
    updatedAt: '2026-08-22T19:42:00+08:00',
    ...overrides,
  };
}

describe('deriveJournalTitle 标题派生（ARC-10）', () => {
  it('取首个非空句', () => {
    expect(deriveJournalTitle('晚饭前孩子不想洗手。后来给了两个选择。')).toBe('晚饭前孩子不想洗手');
  });

  it('跳过空白行与前置标点', () => {
    expect(deriveJournalTitle('\n  ！她终于走进洗手间；全程没有哭。')).toBe('她终于走进洗手间');
  });

  it('超长句子截断并加省略号', () => {
    const title = deriveJournalTitle('这'.repeat(60));
    expect(title.length).toBe(41);
    expect(title.endsWith('…')).toBe(true);
  });

  it('空正文返回占位文案', () => {
    expect(deriveJournalTitle('   ')).toBe('未填写内容');
    expect(deriveJournalTitle(null)).toBe('未填写内容');
  });
});

describe('journalPreview 预览', () => {
  it('返回标题之后的剩余内容', () => {
    expect(journalPreview('第一句话。第二句话。')).toBe('第二句话。');
  });

  it('只有一句话时返回空串', () => {
    expect(journalPreview('唯一一句。')).toBe('');
  });
});

describe('groupJournalsByDay 按日分组', () => {
  it('按日期倒序、组内按创建时间倒序', () => {
    const groups = groupJournalsByDay(
      [
        journal({ id: 1, journalDate: '2026-08-20', createdAt: '2026-08-20T08:00:00+08:00' }),
        journal({ id: 2, journalDate: '2026-08-21', createdAt: '2026-08-21T09:00:00+08:00' }),
        journal({ id: 3, journalDate: '2026-08-21', createdAt: '2026-08-21T21:00:00+08:00' }),
      ],
      '2026-08-22',
    );
    expect(groups.map((group) => group.date)).toEqual(['2026-08-21', '2026-08-20']);
    expect(groups[0].journals.map((item) => item.id)).toEqual([3, 2]);
    expect(groups[0].label).toBe('昨天');
  });
});

describe('canModifyJournal 归属（AUTH-11 → UI）', () => {
  it('本人记录可编辑', () => {
    expect(canModifyJournal(journal({ authorMemberId: 10 }), 10)).toBe(true);
  });

  it('他人记录只读', () => {
    expect(canModifyJournal(journal({ authorMemberId: 20 }), 10)).toBe(false);
  });

  it('无作者记录对成员只读', () => {
    expect(canModifyJournal(journal({ authorMemberId: null }), 10)).toBe(false);
  });
});
