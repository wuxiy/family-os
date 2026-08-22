import { beforeEach, describe, expect, it, vi } from 'vitest';

const storage = new Map<string, string>();

vi.mock('@tarojs/taro', () => ({
  default: {
    getStorageSync: vi.fn((key: string) => storage.get(key) ?? ''),
    setStorageSync: vi.fn((key: string, value: string) => {
      storage.set(key, value);
    }),
    removeStorageSync: vi.fn((key: string) => {
      storage.delete(key);
    }),
    reLaunch: vi.fn(async () => undefined),
  },
}));

import { clearToken, getToken, saveToken } from '../session';
import { clearRecordDraft, loadRecordDraft, saveRecordDraft } from '../drafts';

describe('会话 Storage（ARC/ADP-01）', () => {
  beforeEach(() => {
    storage.clear();
  });

  it('保存并读取令牌', () => {
    saveToken('abc');
    expect(getToken()).toBe('abc');
  });

  it('清理后读取为 null', () => {
    saveToken('abc');
    clearToken();
    expect(getToken()).toBeNull();
  });

  it('损坏的存储读取为 null', () => {
    storage.set('familyos_token', '');
    expect(getToken()).toBeNull();
  });
});

describe('快速记录本机草稿（STATE-03/ERR-01）', () => {
  beforeEach(() => {
    storage.clear();
  });

  it('草稿可保存与恢复', () => {
    saveRecordDraft({
      journalDate: '2026-08-22',
      content: '还没写完的记录',
      involvedMemberIds: [1, 2],
      tags: ['孩子成长'],
      mood: 'happy',
      aiAllowed: false,
      hasConflict: false,
      memorableMoment: '',
      tomorrowAttention: '',
      sensitivityLevel: 'normal',
      memoryCandidateAllowed: false,
    });
    const draft = loadRecordDraft();
    expect(draft?.content).toBe('还没写完的记录');
    expect(draft?.aiAllowed).toBe(false);
    expect(draft?.involvedMemberIds).toEqual([1, 2]);
  });

  it('清空草稿后读取为 null', () => {
    saveRecordDraft({
      journalDate: '2026-08-22',
      content: 'x',
      involvedMemberIds: [],
      tags: [],
      mood: null,
      aiAllowed: true,
      hasConflict: false,
      memorableMoment: '',
      tomorrowAttention: '',
      sensitivityLevel: 'normal',
      memoryCandidateAllowed: true,
    });
    clearRecordDraft();
    expect(loadRecordDraft()).toBeNull();
  });

  it('空存储读取为 null 不抛异常', () => {
    expect(loadRecordDraft()).toBeNull();
  });
});
