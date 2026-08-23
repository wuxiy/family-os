// @vitest-environment jsdom
import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useCooldown } from '../useCooldown';

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  vi.useRealTimers();
});

describe('useCooldown 429 冷却（CEND-AUD-005 / ERR-04）', () => {
  it('按 Retry-After 建立截止时间并逐秒递减到 0', () => {
    const { result } = renderHook(() => useCooldown(1000));

    act(() => result.current.start(3));
    expect(result.current.remainingSeconds).toBe(3);

    act(() => vi.advanceTimersByTime(1000));
    expect(result.current.remainingSeconds).toBe(2);
    act(() => vi.advanceTimersByTime(1000));
    expect(result.current.remainingSeconds).toBe(1);
    act(() => vi.advanceTimersByTime(1000));
    expect(result.current.remainingSeconds).toBe(0);
  });

  it('零值、负数与缺失（NaN）不进入冷却', () => {
    const { result } = renderHook(() => useCooldown(1000));

    act(() => result.current.start(0));
    act(() => result.current.start(-3));
    act(() => result.current.start(Number.NaN));
    expect(result.current.remainingSeconds).toBe(0);
    expect(vi.getTimerCount()).toBe(0);
  });

  it('再次 429 以新截止时间重置', () => {
    const { result } = renderHook(() => useCooldown(1000));

    act(() => result.current.start(5));
    act(() => vi.advanceTimersByTime(2000));
    expect(result.current.remainingSeconds).toBe(3);

    act(() => result.current.start(4));
    expect(result.current.remainingSeconds).toBe(4);
  });

  it('卸载时清理计时器', () => {
    const { result, unmount } = renderHook(() => useCooldown(1000));

    act(() => result.current.start(3));
    expect(vi.getTimerCount()).toBe(1);
    unmount();
    expect(vi.getTimerCount()).toBe(0);
  });
});
