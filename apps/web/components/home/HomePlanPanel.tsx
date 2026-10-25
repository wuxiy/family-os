'use client';

import { AlertTriangle, ArrowUpRight, CalendarDays, MapPin } from 'lucide-react';
import Link from 'next/link';
import type { DueListSummary, TripBrief } from '@/lib/home-plan';

// 被动一览：无到期清单且无相关旅行、也无读取错误时整体安静退场。
export function HomePlanPanel({
  due,
  trips,
  listsError,
  tripsError,
  onRetryLists,
  onRetryTrips,
}: {
  due: DueListSummary | null;
  trips: TripBrief[];
  listsError?: unknown;
  tripsError?: unknown;
  onRetryLists?: () => void;
  onRetryTrips?: () => void;
}) {
  const hasListContent = !!due && (due.dueTodayCount > 0 || due.overdueCount > 0);
  const hasTripContent = trips.length > 0;
  if (!hasListContent && !hasTripContent && !listsError && !tripsError) {
    return null;
  }

  return (
    <section className="panel home-plan-panel" aria-label="家庭计划一览">
      <div className="page-header">
        <div>
          <span className="section-label">家庭计划一览</span>
          <p className="muted">到期的清单与近期的出行，安静提醒。</p>
        </div>
        <Link className="button button-secondary" href="/tasks">
          查看全部
        </Link>
      </div>

      {listsError ? (
        <PlanErrorNotice text="清单读取失败。" onRetry={onRetryLists} />
      ) : hasListContent && due ? (
        <div className="home-plan-rows">
          {due.dueTodayCount > 0 ? (
            <Link href="/tasks?view=lists" className="home-plan-row">
              <CalendarDays size={17} />
              <span>
                {due.dueTodayCount} 张清单今天到期
                {due.dueTodayUnchecked > 0 ? `（${due.dueTodayUnchecked} 项未完成）` : ''}。
              </span>
              <ArrowUpRight size={15} aria-hidden="true" />
            </Link>
          ) : null}
          {due.overdueCount > 0 ? (
            <Link href="/tasks?view=lists" className="home-plan-row is-warning">
              <AlertTriangle size={17} />
              <span>
                {due.overdueCount} 张清单已逾期
                {due.overdueUnchecked > 0 ? `（${due.overdueUnchecked} 项未完成）` : ''}。
              </span>
              <ArrowUpRight size={15} aria-hidden="true" />
            </Link>
          ) : null}
        </div>
      ) : null}

      {tripsError ? (
        <PlanErrorNotice text="旅行读取失败。" onRetry={onRetryTrips} />
      ) : hasTripContent ? (
        <div className="home-plan-rows">
          {trips.slice(0, 2).map((brief) => (
            <Link key={brief.id} href="/tasks?view=trips" className="home-plan-row">
              <MapPin size={17} />
              <span>
                <span className="chip home-plan-phase">{tripPhaseLabel(brief)}</span>
                {brief.title} · {brief.destination}
                {brief.nextItem ? (
                  <small className="home-plan-next">
                    下一个日程：{formatItemDate(brief.nextItem.itemDate)}
                    {brief.nextItem.startTime ? ` ${brief.nextItem.startTime}` : ''} {brief.nextItem.title}
                  </small>
                ) : null}
              </span>
              <ArrowUpRight size={15} aria-hidden="true" />
            </Link>
          ))}
        </div>
      ) : null}
    </section>
  );
}

function PlanErrorNotice({ text, onRetry }: { text: string; onRetry?: () => void }) {
  return (
    <div className="notice">
      <AlertTriangle size={17} />
      <span>{text}</span>
      {onRetry ? (
        <button className="button button-secondary" type="button" onClick={onRetry}>
          重试
        </button>
      ) : null}
    </div>
  );
}

function tripPhaseLabel(brief: TripBrief) {
  if (brief.phase === 'ongoing') {
    return `进行中 · 第 ${brief.dayNumber} 天`;
  }
  const days = brief.daysUntilStart ?? 0;
  if (days <= 0) {
    return '今天出发';
  }
  if (days === 1) {
    return '明天出发';
  }
  return `还有 ${days} 天出发`;
}

function formatItemDate(value: string) {
  const [, month, day] = value.split('-');
  return `${month}/${day}`;
}
