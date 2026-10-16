import type { Mood } from '@family-os/types';

export const moodOptions: Array<{ value: Mood; label: string }> = [
  { value: 'relaxed', label: '放松' },
  { value: 'tired', label: '疲惫' },
  { value: 'anxious', label: '焦虑' },
  { value: 'happy', label: '开心' },
  { value: 'angry', label: '生气' },
  { value: 'sad', label: '难过' },
];

export function moodLabel(value: Mood) {
  return moodOptions.find((option) => option.value === value)?.label ?? value;
}
