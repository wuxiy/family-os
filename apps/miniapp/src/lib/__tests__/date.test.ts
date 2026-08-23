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

  it('timeLabel 解析 ISO 时间为本地 HH:mm（任意时区下确定）', () => {
    const date = new Date('2026-08-22T19:42:00+08:00');
    const expected = `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
    expect(timeLabel('2026-08-22T19:42:00+08:00')).toBe(expected);
    // 同一时刻的 Z 偏移写法必须渲染出相同的本地时间。
    expect(timeLabel('2026-08-22T11:42:00Z')).toBe(expected);
  });

  it('timeLabel 对空与非法输入返回空串（ERR-09 归一化）', () => {
    expect(timeLabel(null)).toBe('');
    expect(timeLabel(undefined)).toBe('');
    expect(timeLabel('garbage')).toBe('');
  });

  it('dayGroupLabel 今天/昨天/更早（从传入 today 推导，与系统时钟无关）', () => {
    expect(dayGroupLabel('2026-08-22', '2026-08-22')).toBe('今天');
    expect(dayGroupLabel('2026-08-21', '2026-08-22')).toBe('昨天');
    expect(dayGroupLabel('2026-08-01', '2026-08-22')).toBe('2026-08-01');
  });

  it('dayGroupLabel 跨月与跨年边界', () => {
    expect(dayGroupLabel('2026-08-31', '2026-09-01')).toBe('昨天');
    expect(dayGroupLabel('2025-12-31', '2026-01-01')).toBe('昨天');
    expect(dayGroupLabel('2026-08-01', '2026-08-31')).toBe('2026-08-01');
  });

  it('addDaysIso 正向与跨月', () => {
    expect(addDaysIso('2026-08-22', 1)).toBe('2026-08-23');
    expect(addDaysIso('2026-08-31', 1)).toBe('2026-09-01');
    expect(addDaysIso('2026-08-22', -1)).toBe('2026-08-21');
  });
});
