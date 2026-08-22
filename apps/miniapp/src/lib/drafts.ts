import Taro from '@tarojs/taro';
import type { Mood } from '@family-os/types';

const DRAFT_KEY = 'familyos_record_draft';

export interface RecordDraft {
  journalDate: string;
  content: string;
  involvedMemberIds: number[];
  tags: string[];
  mood: Mood | null;
  aiAllowed: boolean;
  hasConflict: boolean;
  memorableMoment: string;
  tomorrowAttention: string;
  sensitivityLevel: 'normal' | 'private' | 'sensitive';
  memoryCandidateAllowed: boolean;
  updatedAt: string;
}

/** 本机草稿（STATE-03 / ERR-01：失败与 401 都不丢输入）。 */
export function saveRecordDraft(draft: Omit<RecordDraft, 'updatedAt'>) {
  const payload: RecordDraft = { ...draft, updatedAt: new Date().toISOString() };
  Taro.setStorageSync(DRAFT_KEY, payload);
}

export function loadRecordDraft(): RecordDraft | null {
  try {
    const value = Taro.getStorageSync(DRAFT_KEY);
    if (!value || typeof value !== 'object' || !('content' in value)) {
      return null;
    }
    return value as RecordDraft;
  } catch {
    return null;
  }
}

export function clearRecordDraft() {
  try {
    Taro.removeStorageSync(DRAFT_KEY);
  } catch {
    // 忽略清理异常。
  }
}
