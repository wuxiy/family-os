import type { FamilyList, FamilyTrip, FamilyTripItineraryItem } from '@family-os/types';

export interface DueListSummary {
  dueTodayCount: number;
  dueTodayUnchecked: number;
  overdueCount: number;
  overdueUnchecked: number;
}

export type TripPhase = 'ongoing' | 'upcoming';

export interface TripNextItem {
  itemDate: string;
  startTime: string | null;
  title: string;
  location: string | null;
}

export interface TripBrief {
  id: number;
  title: string;
  destination: string;
  startDate: string;
  phase: TripPhase;
  dayNumber: number | null;
  daysUntilStart: number | null;
  nextItem: TripNextItem | null;
}

export const TRIP_HORIZON_DAYS = 7;

// 均为 YYYY-MM-DD；正数表示 to 在 from 之后。
export function diffDays(from: string, to: string): number {
  const fromMs = Date.parse(`${from}T00:00:00Z`);
  const toMs = Date.parse(`${to}T00:00:00Z`);
  if (Number.isNaN(fromMs) || Number.isNaN(toMs)) {
    return 0;
  }
  return Math.round((toMs - fromMs) / 86_400_000);
}

export function summarizeDueLists(lists: FamilyList[], today: string): DueListSummary {
  const summary: DueListSummary = {
    dueTodayCount: 0,
    dueTodayUnchecked: 0,
    overdueCount: 0,
    overdueUnchecked: 0,
  };
  for (const list of lists) {
    if (!list.targetDate) {
      continue;
    }
    if (list.targetDate === today) {
      summary.dueTodayCount += 1;
      summary.dueTodayUnchecked += uncheckedCount(list);
    } else if (list.targetDate < today) {
      summary.overdueCount += 1;
      summary.overdueUnchecked += uncheckedCount(list);
    }
  }
  return summary;
}

export function summarizeTrips(trips: FamilyTrip[], today: string, horizonDays = TRIP_HORIZON_DAYS): TripBrief[] {
  const briefs: TripBrief[] = [];
  for (const trip of trips) {
    const phase = tripPhase(trip, today, horizonDays);
    if (!phase) {
      continue;
    }
    briefs.push({
      id: trip.id,
      title: trip.title,
      destination: trip.destination,
      startDate: trip.startDate,
      phase,
      dayNumber: phase === 'ongoing' ? diffDays(trip.startDate, today) + 1 : null,
      daysUntilStart: phase === 'upcoming' ? diffDays(today, trip.startDate) : null,
      nextItem: nextItineraryItem(trip.itineraryItems ?? [], today),
    });
  }
  briefs.sort((a, b) => {
    if (a.phase !== b.phase) {
      return a.phase === 'ongoing' ? -1 : 1;
    }
    return a.startDate < b.startDate ? -1 : a.startDate > b.startDate ? 1 : a.id - b.id;
  });
  return briefs;
}

function uncheckedCount(list: FamilyList): number {
  return (list.items ?? []).filter((item) => !item.checked).length;
}

function tripPhase(trip: FamilyTrip, today: string, horizonDays: number): TripPhase | null {
  if (trip.startDate <= today && today <= trip.endDate) {
    return 'ongoing';
  }
  if (today < trip.startDate && diffDays(today, trip.startDate) <= horizonDays) {
    return 'upcoming';
  }
  return null;
}

function nextItineraryItem(items: FamilyTripItineraryItem[], today: string): TripNextItem | null {
  const upcoming = items
    .filter((item) => item.itemDate >= today)
    .sort((a, b) => {
      if (a.itemDate !== b.itemDate) {
        return a.itemDate < b.itemDate ? -1 : 1;
      }
      return a.position - b.position;
    });
  const first = upcoming[0];
  if (!first) {
    return null;
  }
  return {
    itemDate: first.itemDate,
    startTime: first.startTime,
    title: first.title,
    location: first.location,
  };
}
