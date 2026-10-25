// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { HomePlanPanel } from '@/components/home/HomePlanPanel';
import type { DueListSummary, TripBrief } from '@/lib/home-plan';

function due(overrides: Partial<DueListSummary> = {}): DueListSummary {
  return { dueTodayCount: 0, dueTodayUnchecked: 0, overdueCount: 0, overdueUnchecked: 0, ...overrides };
}

function brief(overrides: Partial<TripBrief> = {}): TripBrief {
  return {
    id: 1,
    title: '杭州之行',
    destination: '杭州',
    startDate: '2026-10-28',
    phase: 'upcoming',
    dayNumber: null,
    daysUntilStart: 3,
    nextItem: null,
    ...overrides,
  };
}

afterEach(() => {
  cleanup();
});

describe('HomePlanPanel', () => {
  it('无到期清单、无旅行、无错误时整体安静退场', () => {
    const { container } = render(<HomePlanPanel due={due()} trips={[]} />);
    expect(container.querySelector('.home-plan-panel')).toBeNull();
  });

  it('due 为 null 且无错误时不渲染清单区', () => {
    const { container } = render(<HomePlanPanel due={null} trips={[brief()]} />);
    expect(container.querySelector('.home-plan-panel')).not.toBeNull();
    expect(container.textContent).toContain('杭州之行');
    expect(container.textContent).not.toContain('清单今天到期');
  });

  it('展示今日到期与逾期清单的计数和链接', () => {
    render(
      <HomePlanPanel
        due={due({ dueTodayCount: 2, dueTodayUnchecked: 5, overdueCount: 1, overdueUnchecked: 3 })}
        trips={[]}
      />,
    );

    expect(screen.getByText('2 张清单今天到期（5 项未完成）。')).toBeTruthy();
    expect(screen.getByText('1 张清单已逾期（3 项未完成）。')).toBeTruthy();
    const dueLink = screen.getByText('2 张清单今天到期（5 项未完成）。').closest('a');
    expect(dueLink?.getAttribute('href')).toBe('/tasks?view=lists');
  });

  it('进行中旅行显示第几天与下一个日程', () => {
    render(
      <HomePlanPanel
        due={due()}
        trips={[
          brief({
            phase: 'ongoing',
            dayNumber: 2,
            daysUntilStart: null,
            nextItem: { itemDate: '2026-10-26', startTime: '09:00', title: '早餐后去动物园', location: '动物园' },
          }),
        ]}
      />,
    );

    expect(screen.getByText('进行中 · 第 2 天')).toBeTruthy();
    expect(screen.getByText('杭州之行 · 杭州')).toBeTruthy();
    expect(screen.getByText('下一个日程：10/26 09:00 早餐后去动物园')).toBeTruthy();
  });

  it('出发倒计时区分今天/明天/还有 N 天', () => {
    const { rerender } = render(<HomePlanPanel due={due()} trips={[brief({ daysUntilStart: 0 })]} />);
    expect(screen.getByText('今天出发')).toBeTruthy();

    rerender(<HomePlanPanel due={due()} trips={[brief({ daysUntilStart: 1 })]} />);
    expect(screen.getByText('明天出发')).toBeTruthy();

    rerender(<HomePlanPanel due={due()} trips={[brief({ daysUntilStart: 3 })]} />);
    expect(screen.getByText('还有 3 天出发')).toBeTruthy();
  });

  it('最多展示两趟旅行', () => {
    render(
      <HomePlanPanel
        due={due()}
        trips={[brief({ id: 1 }), brief({ id: 2 }), brief({ id: 3 })]}
      />,
    );

    const links = document.querySelectorAll('a.home-plan-row[href="/tasks?view=trips"]');
    expect(links).toHaveLength(2);
  });

  it('清单读取失败显示错误与重试，重试回调可触发', () => {
    const onRetry = vi.fn();
    render(<HomePlanPanel due={null} trips={[]} listsError={new Error('boom')} onRetryLists={onRetry} />);

    expect(screen.getByText('清单读取失败。')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: '重试' }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('旅行读取失败显示错误与重试，清单区保持安静', () => {
    render(<HomePlanPanel due={due()} trips={[]} tripsError={new Error('boom')} onRetryTrips={() => {}} />);

    expect(screen.getByText('旅行读取失败。')).toBeTruthy();
    expect(screen.queryByText(/张清单/)).toBeNull();
    expect(screen.queryByText('清单读取失败。')).toBeNull();
  });
});
