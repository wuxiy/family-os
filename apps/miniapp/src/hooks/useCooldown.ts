import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * 429 客户端冷却（ERR-04）：按服务端 Retry-After 建立截止时间，
 * 展示可更新的剩余秒数；页面隐藏/恢复后按截止时间重算，不重复提交。
 * 零值或缺失 header 不进入冷却；组件卸载时清理计时器。
 */
export function useCooldown(intervalMs = 250) {
  const [remainingSeconds, setRemainingSeconds] = useState(0);
  const deadlineRef = useRef<number | null>(null);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  const stopTimer = useCallback(() => {
    if (timerRef.current !== null) {
      clearInterval(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const tick = useCallback(() => {
    const deadline = deadlineRef.current;
    if (deadline === null) {
      return;
    }
    const remaining = Math.ceil((deadline - Date.now()) / 1000);
    if (remaining <= 0) {
      deadlineRef.current = null;
      setRemainingSeconds(0);
      stopTimer();
      return;
    }
    setRemainingSeconds(remaining);
  }, [stopTimer]);

  const start = useCallback(
    (seconds: number) => {
      if (!Number.isFinite(seconds) || seconds <= 0) {
        return;
      }
      deadlineRef.current = Date.now() + seconds * 1000;
      setRemainingSeconds(Math.ceil(seconds));
      stopTimer();
      timerRef.current = setInterval(tick, intervalMs);
    },
    [intervalMs, stopTimer, tick],
  );

  useEffect(() => stopTimer, [stopTimer]);

  return { remainingSeconds, start };
}
