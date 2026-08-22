import { describe, expect, it } from 'vitest';
import { mergeTaskGroups, taskRowCaption } from '../tasks';
import type { FamilyTask } from '@family-os/types';

function task(overrides: Partial<FamilyTask>): FamilyTask {
  return {
    id: 1,
    familyId: 1,
    title: '任务',
    description: null,
    assignedMemberId: null,
    dueDate: '2026-08-22',
    dueTime: null,
    status: 'pending',
    sourceType: 'ai_suggestion',
    sourceId: null,
    sensitivityLevel: 'normal',
    feedbackScore: null,
    feedbackNote: null,
    outcomeFeedback: null,
    createdAt: '2026-08-22T08:00:00+08:00',
    updatedAt: '2026-08-22T08:00:00+08:00',
    ...overrides,
  };
}

describe('mergeTaskGroups（FLOW-08）', () => {
  it('today 与 overdue 合并去重', () => {
    const shared = task({ id: 7, dueDate: '2026-08-21' });
    const merged = mergeTaskGroups(
      [task({ id: 1 }), shared],
      [shared, task({ id: 2, dueDate: '2026-08-20' })],
    );
    expect(merged.pending.map((item) => item.id)).toEqual([7, 2, 1]);
  });

  it('done/skipped 分入 finished', () => {
    const merged = mergeTaskGroups(
      [task({ id: 1, status: 'done' }), task({ id: 2, status: 'skipped' })],
      [],
    );
    expect(merged.pending).toEqual([]);
    expect(merged.finished.map((item) => item.id)).toEqual([1, 2]);
  });
});

describe('taskRowCaption 副标题', () => {
  const today = '2026-08-22';

  it('逾期任务优先展示逾期信息', () => {
    expect(taskRowCaption(task({ dueDate: '2026-08-20', dueTime: '20:30' }), today)).toBe(
      '逾期 · 2026-08-20 20:30',
    );
  });

  it('当天任务显示时间', () => {
    expect(taskRowCaption(task({ dueTime: '20:45' }), today)).toBe('20:45');
  });

  it('无时间时回落到描述', () => {
    expect(taskRowCaption(task({ description: '完成后记录反馈' }), today)).toBe('完成后记录反馈');
  });
});
