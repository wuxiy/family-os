import type { KeyboardEvent } from 'react';

const TAB_KEYS = new Set(['ArrowLeft', 'ArrowRight', 'Home', 'End']);

export function handleTabKeyDown(event: KeyboardEvent<HTMLElement>) {
  if (!TAB_KEYS.has(event.key)) {
    return;
  }

  const tabList = event.currentTarget.closest('[role="tablist"]');
  const tabs = tabList
    ? Array.from(tabList.querySelectorAll<HTMLElement>('[role="tab"]'))
    : [];
  const currentIndex = tabs.indexOf(event.currentTarget);

  if (currentIndex < 0 || tabs.length === 0) {
    return;
  }

  event.preventDefault();
  const nextIndex = event.key === 'Home'
    ? 0
    : event.key === 'End'
      ? tabs.length - 1
      : (currentIndex + (event.key === 'ArrowRight' ? 1 : -1) + tabs.length) % tabs.length;
  tabs[nextIndex]?.focus();
  tabs[nextIndex]?.click();
}
