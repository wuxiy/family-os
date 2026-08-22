import { describe, expect, it } from 'vitest';
import { addDaysIso, dayGroupLabel, formatChineseDate, timeLabel, todayIso } from '../date';

describe('日期工具', () => {
  it('todayIso 输出 YYYY-MM-DD', () => {
    expect(todayIso()).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it('formatChineseDate 输出中文日期与星期', () => {
    expect(formatChineseDate('2026-08-21')).toBe('8 月 21 日 · 星期五');
    expect(formatChineseDate('2026-08-22')).toBe('8 月 22 日 · 星期六');
  });

  it('非法输入原样返回', () => {
    expect(formatChineseDate('not-a-date')).toBe('not-a-date');
  });

  it('timeLabel 解析 ISO 时间为 HH:mm', () => {
    expect(timeLabel('2026-08-22T19:42:00+08:00')).toBe('19:42');
  });

  it('timeLabel 对空与非法输入返回空串（ERR-09 归一化）', () => {
    expect(timeLabel(null)).toBe('');
    expect(timeLabel(undefined)).toBe('');
    expect(timeLabel('garbage')).toBe('');
  });

  it('dayGroupLabel 今天/昨天/更早', () => {
    expect(dayGroupLabel('2026-08-22', '2026-08-22')).toBe('今天');
    expect(dayGroupLabel('2026-08-21', '2026-08-22')).toBe('昨天');
    expect(dayGroupLabel('2026-08-01', '2026-08-22')).toBe('2026-08-01');
  });

  it('addDaysIso 正向与跨月', () => {
    expect(addDaysIso('2026-08-22', 1)).toBe('2026-08-23');
    expect(addDaysIso('2026-08-31', 1)).toBe('2026-09-01');
    expect(addDaysIso('2026-08-22', -1)).toBe('2026-08-21');
  });
});
