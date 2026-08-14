import { describe, expect, it } from 'vitest';

import { dateParamOrToday, formatAge, todayIsoInZone } from '@/lib/date';

describe('formatAge', () => {
  it('returns empty string for missing or invalid birth dates', () => {
    expect(formatAge(null, '2026-08-14')).toBe('');
    expect(formatAge(undefined, '2026-08-14')).toBe('');
    expect(formatAge('', '2026-08-14')).toBe('');
    expect(formatAge('not-a-date', '2026-08-14')).toBe('');
    expect(formatAge('2026/03/10', '2026-08-14')).toBe('');
  });

  it('labels months only under one year', () => {
    expect(formatAge('2026-03-10', '2026-08-14')).toBe('5 个月');
  });

  it('does not count an incomplete month before the birth day-of-month', () => {
    // 14 < 20，本月尚未满，因此是 4 个月而不是 5 个月。
    expect(formatAge('2026-03-20', '2026-08-14')).toBe('4 个月');
  });

  it('combines years and months after one year', () => {
    expect(formatAge('2024-05-14', '2026-08-14')).toBe('2 岁 3 个月');
  });

  it('omits months on exact year boundaries', () => {
    expect(formatAge('2024-08-14', '2026-08-14')).toBe('2 岁');
  });

  it('returns empty string for birth dates in the future', () => {
    expect(formatAge('2026-08-15', '2026-08-14')).toBe('');
    expect(formatAge('2027-01-01', '2026-08-14')).toBe('');
  });
});

describe('todayIsoInZone', () => {
  it('returns a YYYY-MM-DD date for a valid zone', () => {
    expect(todayIsoInZone('Asia/Shanghai')).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it('falls back to the local today for missing or invalid zones', () => {
    expect(todayIsoInZone(null)).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    expect(todayIsoInZone(undefined)).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    expect(todayIsoInZone('Not/AZone')).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });
});

describe('dateParamOrToday', () => {
  it('returns the requested date when it is a valid non-future date', () => {
    expect(dateParamOrToday('?date=2020-01-01')).toBe('2020-01-01');
  });

  it('falls back to today for missing, invalid, or future dates', () => {
    const today = dateParamOrToday('');
    expect(dateParamOrToday('')).toBe(today);
    expect(dateParamOrToday('?date=2020-13-01')).toBe(today);
    expect(dateParamOrToday('?date=2999-01-01')).toBe(today);
  });
});
