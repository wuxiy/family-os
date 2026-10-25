import type { FamilyList, FamilyTrip } from '@family-os/types';
import { describe, expect, it } from 'vitest';
import { diffDays, summarizeDueLists, summarizeTrips } from '../home-plan';

const today = '2026-10-25';

function makeList(overrides: Partial<FamilyList>): FamilyList {
  return {
    id: 1,
    familyId: 1,
    title: '清单',
    listType: 'shopping',
    targetDate: null,
    status: 'active',
    sourceType: 'manual',
    sourceDraftKey: null,
    sensitivityLevel: 'normal',
    completedAt: null,
    createdAt: '2026-10-01T00:00:00Z',
    updatedAt: '2026-10-01T00:00:00Z',
    items: [],
    ...overrides,
  };
}

function makeTrip(overrides: Partial<FamilyTrip>): FamilyTrip {
  return {
    id: 1,
    familyId: 1,
    title: '杭州之行',
    destination: '杭州',
    startDate: '2026-10-28',
    endDate: '2026-10-30',
    status: 'active',
    notes: null,
    sensitivityLevel: 'normal',
    completedAt: null,
    createdAt: '2026-10-01T00:00:00Z',
    updatedAt: '2026-10-01T00:00:00Z',
    memberIds: [],
    itineraryItems: [],
    preparationLists: [],
    ...overrides,
  };
}

describe('diffDays', () => {
  it('按日历日计算差值', () => {
    expect(diffDays('2026-10-25', '2026-10-25')).toBe(0);
    expect(diffDays('2026-10-25', '2026-10-28')).toBe(3);
    expect(diffDays('2026-10-28', '2026-10-25')).toBe(-3);
    expect(diffDays('2026-10-31', '2026-11-01')).toBe(1);
  });
});

describe('summarizeDueLists', () => {
  it('区分今日到期与已逾期并统计未完成条目', () => {
    const summary = summarizeDueLists(
      [
        makeList({
          id: 1,
          targetDate: today,
          items: [
            { id: 11, listId: 1, position: 1, content: '护照', quantity: null, note: null, checked: false, checkedAt: null, createdAt: '', updatedAt: '' },
            { id: 12, listId: 1, position: 2, content: '充电器', quantity: null, note: null, checked: true, checkedAt: null, createdAt: '', updatedAt: '' },
          ],
        }),
        makeList({ id: 2, targetDate: '2026-10-20', items: [] }),
        makeList({ id: 3, targetDate: null }),
        makeList({ id: 4, targetDate: '2026-11-01' }),
      ],
      today,
    );

    expect(summary).toEqual({
      dueTodayCount: 1,
      dueTodayUnchecked: 1,
      overdueCount: 1,
      overdueUnchecked: 0,
    });
  });

  it('无到期清单时返回全零', () => {
    expect(summarizeDueLists([makeList({ id: 5, targetDate: null })], today)).toEqual({
      dueTodayCount: 0,
      dueTodayUnchecked: 0,
      overdueCount: 0,
      overdueUnchecked: 0,
    });
  });
});

describe('summarizeTrips', () => {
  it('进行中旅行计算天数并排序在前', () => {
    const briefs = summarizeTrips(
      [
        makeTrip({ id: 2, startDate: '2026-10-28', endDate: '2026-10-30' }),
        makeTrip({ id: 1, startDate: '2026-10-24', endDate: '2026-10-26' }),
      ],
      today,
    );

    expect(briefs[0]).toMatchObject({ id: 1, phase: 'ongoing', dayNumber: 2, daysUntilStart: null });
    expect(briefs[1]).toMatchObject({ id: 2, phase: 'upcoming', dayNumber: null, daysUntilStart: 3 });
  });

  it('超出 7 天视界的未来旅行不进入一览', () => {
    const briefs = summarizeTrips([makeTrip({ startDate: '2026-11-05', endDate: '2026-11-08' })], today);
    expect(briefs).toHaveLength(0);
  });

  it('已结束的旅行不进入一览', () => {
    const briefs = summarizeTrips([makeTrip({ startDate: '2026-10-01', endDate: '2026-10-03' })], today);
    expect(briefs).toHaveLength(0);
  });

  it('下一个日程取今天起最早日期、同日按位置排序', () => {
    const briefs = summarizeTrips(
      [
        makeTrip({
          startDate: '2026-10-24',
          endDate: '2026-10-26',
          itineraryItems: [
            { id: 3, tripId: 1, itemDate: '2026-10-26', startTime: '14:00', endTime: null, position: 1, title: '西溪湿地', location: '西溪', notes: null, createdAt: '', updatedAt: '' },
            { id: 4, tripId: 1, itemDate: '2026-10-26', startTime: '09:00', endTime: null, position: 2, title: '早餐后出发', location: null, notes: null, createdAt: '', updatedAt: '' },
            { id: 2, tripId: 1, itemDate: '2026-10-23', startTime: null, endTime: null, position: 1, title: '已过去的日程', location: null, notes: null, createdAt: '', updatedAt: '' },
          ],
        }),
      ],
      today,
    );

    expect(briefs[0].nextItem).toEqual({
      itemDate: '2026-10-26',
      startTime: '14:00',
      title: '西溪湿地',
      location: '西溪',
    });
  });

  it('没有未来日程时 nextItem 为空', () => {
    const briefs = summarizeTrips([makeTrip({ startDate: '2026-10-28', endDate: '2026-10-30' })], today);
    expect(briefs[0].nextItem).toBeNull();
  });
});
