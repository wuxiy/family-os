import type { JournalRequest, Mood } from '@family-os/types';

const DRAFT_KEY_PREFIX = 'familyos:journal-draft:v1';
const LAST_USED_KEY = 'familyos:journal-last-used:v1';

export interface JournalLastUsed {
  involvedMemberIds: number[];
  tags: string[];
  mood: Mood | null;
}

export function journalDraftKey(journalDate: string): string {
  return `${DRAFT_KEY_PREFIX}:${journalDate}`;
}

export function readJournalDraft(journalDate: string): JournalRequest | null {
  if (typeof window === 'undefined') {
    return null;
  }
  try {
    const raw = window.localStorage.getItem(journalDraftKey(journalDate));
    if (!raw) {
      return null;
    }
    const parsed: unknown = JSON.parse(raw);
    if (
      !parsed ||
      typeof parsed !== 'object' ||
      (parsed as JournalRequest).journalDate !== journalDate ||
      typeof (parsed as JournalRequest).content !== 'string'
    ) {
      return null;
    }
    return parsed as JournalRequest;
  } catch {
    return null;
  }
}

export function saveJournalDraft(request: JournalRequest): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.localStorage.setItem(journalDraftKey(request.journalDate), JSON.stringify(request));
  } catch {
    // 存储不可用或已满时静默放弃，表单本身不受影响。
  }
}

export function removeJournalDraft(journalDate: string): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.localStorage.removeItem(journalDraftKey(journalDate));
  } catch {
    // 同上：清理失败不阻塞表单。
  }
}

export function readJournalLastUsed(): JournalLastUsed | null {
  if (typeof window === 'undefined') {
    return null;
  }
  try {
    const raw = window.localStorage.getItem(LAST_USED_KEY);
    if (!raw) {
      return null;
    }
    const parsed: unknown = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object') {
      return null;
    }
    const candidate = parsed as Partial<JournalLastUsed>;
    if (
      !Array.isArray(candidate.involvedMemberIds) ||
      !candidate.involvedMemberIds.every((id) => typeof id === 'number') ||
      !Array.isArray(candidate.tags) ||
      !candidate.tags.every((tag) => typeof tag === 'string')
    ) {
      return null;
    }
    return {
      involvedMemberIds: candidate.involvedMemberIds,
      tags: candidate.tags,
      mood: candidate.mood ?? null,
    };
  } catch {
    return null;
  }
}

export function saveJournalLastUsed(request: JournalRequest): void {
  if (typeof window === 'undefined') {
    return;
  }
  const payload: JournalLastUsed = {
    involvedMemberIds: request.involvedMemberIds ?? [],
    tags: request.tags ?? [],
    mood: request.mood ?? null,
  };
  try {
    window.localStorage.setItem(LAST_USED_KEY, JSON.stringify(payload));
  } catch {
    // 存储不可用时建议默认值缺席即可。
  }
}

// 只有存在实质内容（正文、补充文本或非默认开关）时才值得落草稿；
// 仅套用了成员/标签/情绪建议不算，避免制造空草稿。
export function hasJournalDraftContent(request: JournalRequest): boolean {
  return (
    request.content.trim() !== '' ||
    (request.memorableMoment ?? '').trim() !== '' ||
    (request.tomorrowAttention ?? '').trim() !== '' ||
    request.hasConflict ||
    request.authorMemberId !== null ||
    request.sensitivityLevel !== 'normal' ||
    !request.aiAllowed ||
    !request.memoryCandidateAllowed
  );
}
