import type { FamilyTask } from '@family-os/types';

export interface TaskGroups {
  pending: FamilyTask[];
  finished: FamilyTask[];
}

/**
 * 计划页任务分组：today 与 overdue 两次独立请求（AUTH 白名单约束），
 * 客户端按未完成/已完成合并去重（FLOW-08）。
 */
export function mergeTaskGroups(todayTasks: FamilyTask[], overdueTasks: FamilyTask[]): TaskGroups {
  const seen = new Set<number>();
  const pending: FamilyTask[] = [];
  const finished: FamilyTask[] = [];
  const ordered = [...overdueTasks, ...todayTasks];
  for (const task of ordered) {
    if (seen.has(task.id)) {
      continue;
    }
    seen.add(task.id);
    if (task.status === 'done' || task.status === 'skipped') {
      finished.push(task);
    } else {
      pending.push(task);
    }
  }
  return { pending, finished };
}

/** 任务行的副标题：逾期优先，其次时间，其次描述。 */
export function taskRowCaption(task: FamilyTask, todayIso: string): string {
  if (task.dueDate !== null && task.dueDate < todayIso && task.status === 'pending') {
    return `逾期 · ${task.dueDate}${task.dueTime !== null ? ` ${task.dueTime}` : ''}`;
  }
  if (task.dueTime !== null) {
    return task.dueTime;
  }
  if (task.dueDate !== null && task.dueDate !== todayIso) {
    return task.dueDate;
  }
  return task.description ?? '';
}
