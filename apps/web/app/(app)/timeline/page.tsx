'use client';

import type { TimelineItem, TimelineItemType, TimelinePage } from '@family-os/types';
import { useInfiniteQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { useEffect, useState } from 'react';
import { QueryState } from '@/components/ui/query-state';
import { api } from '@/lib/api-client';

const TYPE_FILTERS: Array<{ value: TimelineItemType | null; label: string }> = [
  { value: null, label: '全部' },
  { value: 'journal', label: '记录' },
  { value: 'memory', label: '记忆' },
  { value: 'trip', label: '旅行' },
  { value: 'report', label: '周报' },
  { value: 'child_review', label: '儿童复盘' },
];

const TYPE_LABELS: Record<TimelineItemType, string> = {
  journal: '记录',
  memory: '记忆',
  trip: '旅行',
  report: '周报',
  child_review: '儿童复盘',
};

function timelinePath(before: string | null, types: TimelineItemType | null) {
  const params = new URLSearchParams();
  if (before) {
    params.set('before', before);
  }
  if (types) {
    params.set('types', types);
  }
  const query = params.toString();
  return `/timeline${query ? `?${query}` : ''}`;
}

export default function TimelinePage() {
  const [typeFilter, setTypeFilter] = useState<TimelineItemType | null>(null);

  useEffect(() => {
    const type = new URLSearchParams(window.location.search).get('types');
    setTypeFilter(TYPE_FILTERS.find((item) => item.value === type)?.value ?? null);
  }, []);

  function selectFilter(type: TimelineItemType | null) {
    setTypeFilter(type);
    window.history.replaceState(null, '', timelinePath(null, type));
  }

  const timeline = useInfiniteQuery<TimelinePage>({
    queryKey: ['timeline', typeFilter],
    queryFn: ({ pageParam }) => api.get(timelinePath(pageParam as string | null, typeFilter)),
    initialPageParam: null as string | null,
    getNextPageParam: (lastPage) => (lastPage.hasMore ? lastPage.nextBefore : undefined),
  });

  const items = timeline.data?.pages.flatMap((page) => page.items) ?? [];
  const grouped = groupByMonth(items);

  return (
    <div className="page-stack timeline-page">
      <header className="page-header">
        <div>
          <h1 className="page-title">家庭时间线</h1>
          <p className="muted">记录、记忆、旅行、周报与儿童复盘的统一时间流。</p>
        </div>
      </header>

      <div className="chip-row">
        {TYPE_FILTERS.map((filter) => (
          <button
            key={filter.label}
            className={`chip ${typeFilter === filter.value ? 'selected' : ''}`.trim()}
            type="button"
            aria-pressed={typeFilter === filter.value}
            onClick={() => selectFilter(filter.value)}
          >
            {filter.label}
          </button>
        ))}
      </div>

      <QueryState
        isLoading={timeline.isLoading}
        error={timeline.error}
        isEmpty={items.length === 0}
        empty={typeFilter ? (
          <>
            <p>没有匹配的{TYPE_LABELS[typeFilter]}。</p>
            <button className="button button-secondary" type="button" onClick={() => selectFilter(null)}>清除筛选</button>
          </>
        ) : '还没有任何家庭数据，先去记录今天吧。'}
        errorTitle="时间线加载失败"
        onRetry={() => timeline.refetch()}
      >
        {grouped.map(([month, monthItems]) => (
          <section className="timeline-month" key={month}>
            <h2 className="panel-title">{month}</h2>
            <div className="timeline-entries">
              {monthItems.map((item) => (
                <Link className="timeline-entry" key={`${item.type}-${item.refId}`} href={item.href}>
                  <div className="timeline-entry-heading">
                    <span>
                      <strong>{item.title}</strong>
                      <br />
                      <time className="muted" dateTime={item.date}>{item.date}</time>
                    </span>
                    <span className="chip">{TYPE_LABELS[item.type]}</span>
                  </div>
                  {item.summary && item.summary !== item.title ? (
                    <p className="muted">{clamp(item.summary, 120)}</p>
                  ) : null}
                </Link>
              ))}
            </div>
          </section>
        ))}
      </QueryState>

      {timeline.hasNextPage ? (
        <button
          className="button button-secondary"
          type="button"
          disabled={timeline.isFetchingNextPage}
          onClick={() => timeline.fetchNextPage()}
        >
          {timeline.isFetchingNextPage ? '加载中…' : '加载更多'}
        </button>
      ) : null}
    </div>
  );
}

function groupByMonth(items: TimelineItem[]) {
  const groups: Array<[string, TimelineItem[]]> = [];
  for (const item of items) {
    const month = item.date.slice(0, 7);
    const current = groups[groups.length - 1];
    if (current && current[0] === month) {
      current[1].push(item);
    } else {
      groups.push([month, [item]]);
    }
  }
  return groups;
}

function clamp(text: string, max: number) {
  return text.length <= max ? text : `${text.slice(0, max)}…`;
}
