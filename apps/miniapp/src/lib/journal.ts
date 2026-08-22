import type { DailyJournal } from '@family-os/types';
import { dayGroupLabel } from './date';

const TITLE_MAX_LENGTH = 40;
const SENTENCE_BREAK = /[。！？!?；;\n]/;

/**
 * 记录标题：由正文首个非空句稳定派生（ARC-10，服务端无 title 字段）。
 * 空白正文返回「未填写内容」。
 */
export function deriveJournalTitle(content: string | null | undefined): string {
  const text = (content ?? '').trim();
  if (text === '') {
    return '未填写内容';
  }
  for (const part of text.split(SENTENCE_BREAK)) {
    const sentence = part.trim();
    if (sentence !== '') {
      return sentence.length > TITLE_MAX_LENGTH ? `${sentence.slice(0, TITLE_MAX_LENGTH)}…` : sentence;
    }
  }
  return text.slice(0, TITLE_MAX_LENGTH);
}

/** 正文摘要：首个非空句之后的一行预览。 */
export function journalPreview(content: string | null | undefined): string {
  const text = (content ?? '').trim();
  if (text === '') {
    return '';
  }
  const breakMatch = text.match(SENTENCE_BREAK);
  if (breakMatch === null || breakMatch.index === undefined) {
    return '';
  }
  const rest = text
    .slice(breakMatch.index)
    .replace(/^[。！？!?；;\n\s]+/, '')
    .trim();
  return rest !== '' ? rest.slice(0, 60) : '';
}

export interface JournalDayGroup {
  date: string;
  label: string;
  journals: DailyJournal[];
}

/** 按记录日期倒序分组（记录历史页，FLOW-05）。 */
export function groupJournalsByDay(journals: DailyJournal[], today = new Date().toISOString().slice(0, 10)): JournalDayGroup[] {
  const byDate = new Map<string, DailyJournal[]>();
  for (const journal of journals) {
    const bucket = byDate.get(journal.journalDate) ?? [];
    bucket.push(journal);
    byDate.set(journal.journalDate, bucket);
  }
  return [...byDate.entries()]
    .sort(([left], [right]) => (left < right ? 1 : left > right ? -1 : 0))
    .map(([date, items]) => ({
      date,
      label: dayGroupLabel(date, today),
      journals: [...items].sort((left, right) => (left.createdAt < right.createdAt ? 1 : -1)),
    }));
}

/** 记录归属：当前成员只能改/删本人记录（AUTH-11 → UI 只读态）。 */
export function canModifyJournal(journal: Pick<DailyJournal, 'authorMemberId'>, currentMemberId: number | null | undefined): boolean {
  return currentMemberId != null && journal.authorMemberId === currentMemberId;
}
