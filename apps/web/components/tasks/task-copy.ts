import type { FamilyMember, FamilyTask, Sensitivity, TaskSourceType, TaskStatus } from '@family-os/types';

export function taskStatusLabel(status: TaskStatus) {
  const labels: Record<TaskStatus, string> = {
    pending: '待处理',
    done: '已完成',
    skipped: '已跳过',
    archived: '已归档',
  };
  return labels[status];
}

export function taskSourceLabel(sourceType: TaskSourceType) {
  const labels: Record<TaskSourceType, string> = {
    ai_suggestion: 'AI 建议',
    ai_inbox: 'AI Inbox',
    child_rule_review: '规则复盘',
    child_weekly_rule_review: '每周规则复盘',
    child_regulation_review: '情绪共调复盘',
    manual: '手动',
  };
  return labels[sourceType];
}

export function sensitivityLabel(value: Sensitivity) {
  const labels: Record<Sensitivity, string> = {
    normal: '普通',
    private: '私密',
    sensitive: '敏感',
  };
  return labels[value];
}

export function assigneeName(task: FamilyTask, members: FamilyMember[]) {
  if (task.assignedMemberId == null) {
    return null;
  }
  return members.find((member) => member.id === task.assignedMemberId)?.displayName ?? `#${task.assignedMemberId}`;
}

export function formatDue(task: FamilyTask) {
  if (!task.dueDate && !task.dueTime) {
    return '无日期';
  }
  const date = task.dueDate ?? '';
  const time = task.dueTime ? task.dueTime.slice(0, 5) : '';
  return [date, time].filter(Boolean).join(' ');
}

export function taskRequestFromDraftTitle(value: string) {
  return value.trim();
}
