// @vitest-environment jsdom
import type { JournalRequest } from '@family-os/types';
import { beforeEach, describe, expect, it } from 'vitest';
import {
  hasJournalDraftContent,
  journalDraftKey,
  readJournalDraft,
  readJournalLastUsed,
  removeJournalDraft,
  saveJournalDraft,
  saveJournalLastUsed,
} from '../journal-draft';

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

describe('journal draft storage', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('按日期读写与删除草稿', () => {
    const draft = baseRequest({ content: '今晚孩子自己收了玩具' });
    saveJournalDraft(draft);

    expect(readJournalDraft('2026-10-25')).toEqual(draft);
    expect(readJournalDraft('2026-10-24')).toBeNull();

    removeJournalDraft('2026-10-25');
    expect(window.localStorage.getItem(journalDraftKey('2026-10-25'))).toBeNull();
    expect(readJournalDraft('2026-10-25')).toBeNull();
  });

  it('损坏或日期不匹配的草稿返回 null', () => {
    window.localStorage.setItem(journalDraftKey('2026-10-25'), '{oops');
    expect(readJournalDraft('2026-10-25')).toBeNull();

    window.localStorage.setItem(
      journalDraftKey('2026-10-25'),
      JSON.stringify(baseRequest({ journalDate: '2026-10-24', content: 'x' })),
    );
    expect(readJournalDraft('2026-10-25')).toBeNull();
  });

  it('只有实质内容才算可落草稿', () => {
    expect(hasJournalDraftContent(baseRequest())).toBe(false);
    expect(hasJournalDraftContent(baseRequest({ involvedMemberIds: [1], tags: ['育儿'], mood: 'tired' }))).toBe(false);
    expect(hasJournalDraftContent(baseRequest({ content: '一句话' }))).toBe(true);
    expect(hasJournalDraftContent(baseRequest({ hasConflict: true }))).toBe(true);
    expect(hasJournalDraftContent(baseRequest({ memorableMoment: '第一次说完整句子' }))).toBe(true);
    expect(hasJournalDraftContent(baseRequest({ sensitivityLevel: 'sensitive' }))).toBe(true);
    expect(hasJournalDraftContent(baseRequest({ aiAllowed: false }))).toBe(true);
  });
});

describe('journal last-used storage', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('保存并读回最近一次使用的成员、标签与情绪', () => {
    saveJournalLastUsed(baseRequest({ involvedMemberIds: [1, 2], tags: ['育儿'], mood: 'tired' }));

    expect(readJournalLastUsed()).toEqual({ involvedMemberIds: [1, 2], tags: ['育儿'], mood: 'tired' });
  });

  it('结构不合法时返回 null', () => {
    window.localStorage.setItem('familyos:journal-last-used:v1', '{"involvedMemberIds":"no"}');
    expect(readJournalLastUsed()).toBeNull();
  });
});
