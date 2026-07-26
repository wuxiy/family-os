import type { FamilyListStatus, FamilyListType } from '@family-os/types';

export const LIST_TYPE_OPTIONS: Array<{ value: FamilyListType; label: string }> = [
  { value: 'shopping', label: '采购' },
  { value: 'packing', label: '出门 / 旅行' },
  { value: 'medical', label: '体检 / 就医' },
  { value: 'activity', label: '家庭活动' },
  { value: 'other', label: '其他' },
];

export function listTypeLabel(value: FamilyListType) {
  return LIST_TYPE_OPTIONS.find((option) => option.value === value)?.label ?? '其他';
}

export function listStatusLabel(value: FamilyListStatus) {
  const labels: Record<FamilyListStatus, string> = {
    active: '使用中',
    completed: '已完成',
    archived: '已归档',
  };
  return labels[value];
}
