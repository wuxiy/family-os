'use client';

import { useQuery } from '@tanstack/react-query';
import { ArrowUpRight, Search } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useEffect, useMemo, useRef, useState } from 'react';
import { navItems } from './nav-items';
import { searchFamily, searchItemHref, searchItemTypeLabel } from '@/lib/search';
import type { SearchItem } from '@family-os/types';

const QUICK_ACTIONS = [
  { label: '记录今天', href: '/journal' },
  { label: '新建任务', href: '/tasks?create=task' },
  { label: '新建清单', href: '/tasks?view=lists&create=1' },
  { label: '生成周报', href: '/report' },
];

interface PaletteEntry {
  id: string;
  kind: 'action' | 'page' | 'result';
  label: string;
  href: string;
  hint?: string;
  item?: SearchItem;
}

export function CommandPalette({ open, onClose }: { open: boolean; onClose: () => void }) {
  const router = useRouter();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const restoreFocusRef = useRef<HTMLElement | null>(null);
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);
  const listRef = useRef<HTMLUListElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      restoreFocusRef.current = document.activeElement as HTMLElement | null;
      // jsdom 无 showModal；浏览器走原生模态（焦点约束 + Esc）。
      if (typeof dialog.showModal === 'function') {
        dialog.showModal();
      } else {
        dialog.setAttribute('open', '');
      }
    }
    if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  useEffect(() => {
    if (open) {
      setQuery('');
      setDebouncedQuery('');
      setActiveIndex(0);
    }
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const overflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.body.style.overflow = overflow;
    };
  }, [open]);

  useEffect(() => {
    const handle = window.setTimeout(() => {
      setDebouncedQuery(query.trim());
    }, 250);
    return () => window.clearTimeout(handle);
  }, [query]);

  const trimmed = query.trim();
  const isSearching = debouncedQuery.length > 0;
  const { data: results = [], isError, refetch, isFetching } = useQuery<SearchItem[]>({
    queryKey: ['search', debouncedQuery],
    queryFn: ({ signal }) => searchFamily({ q: debouncedQuery, signal }),
    enabled: open && isSearching,
    staleTime: 30_000,
  });

  const entries = useMemo<PaletteEntry[]>(() => {
    const lower = trimmed.toLowerCase();
    const actions = QUICK_ACTIONS.filter((action) => !lower || action.label.toLowerCase().includes(lower)).map(
      (action) => ({ id: `action:${action.href}`, kind: 'action' as const, label: action.label, href: action.href }),
    );
    const pages = navItems
      .filter((item) => !lower || item.label.toLowerCase().includes(lower) || item.href.includes(lower))
      .map((item) => ({ id: `page:${item.href}`, kind: 'page' as const, label: item.label, href: item.href }));
    const searchResults = isSearching
      ? results.map((item) => ({
          id: `result:${item.type}:${item.id}`,
          kind: 'result' as const,
          label: item.title ?? `${item.date ?? ''} 的记录`,
          href: searchItemHref(item),
          hint: searchItemTypeLabel(item.type),
          item,
        }))
      : [];
    return [...actions, ...pages, ...searchResults];
  }, [trimmed, isSearching, results]);

  useEffect(() => {
    setActiveIndex(0);
  }, [debouncedQuery]);

  useEffect(() => {
    listRef.current
      ?.querySelector(`[data-index="${activeIndex}"]`)
      ?.scrollIntoView?.({ block: 'nearest' });
  }, [activeIndex]);

  function go(href: string) {
    onClose();
    router.push(href);
  }

  function handleInputKeyDown(event: React.KeyboardEvent<HTMLInputElement>) {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (entries.length === 0) return;
      setActiveIndex((current) =>
        event.key === 'ArrowDown'
          ? (current + 1) % entries.length
          : (current - 1 + entries.length) % entries.length,
      );
      return;
    }
    if (event.key === 'Enter') {
      event.preventDefault();
      const entry = entries[activeIndex];
      if (entry) {
        go(entry.href);
      }
    }
  }

  function closeWithRestore() {
    onClose();
    restoreFocusRef.current?.focus?.();
  }

  let renderedIndex = -1;

  return (
    <dialog
      ref={dialogRef}
      className="command-palette"
      aria-labelledby="command-palette-title"
      onCancel={closeWithRestore}
      onClose={closeWithRestore}
      onClick={(event) => {
        if (event.target === event.currentTarget) closeWithRestore();
      }}
    >
      <div className="command-palette-body">
        <h2 id="command-palette-title" className="sr-only">搜索与快捷操作</h2>
        <div className="command-palette-input-row">
          <Search size={18} aria-hidden="true" />
          <input
            className="command-palette-input"
            type="text"
            value={query}
            placeholder="搜索任务、清单、旅行、记忆、记录，或输入页面名…"
            aria-label="搜索家庭内容或跳转页面"
            role="combobox"
            aria-expanded="true"
            aria-controls="command-palette-list"
            aria-activedescendant={entries[activeIndex] ? `palette-opt-${activeIndex}` : undefined}
            autoComplete="off"
            autoFocus
            onChange={(event) => setQuery(event.target.value)}
            onKeyDown={handleInputKeyDown}
          />
        </div>
        <ul id="command-palette-list" ref={listRef} className="command-palette-list" role="listbox" aria-label="结果列表">
          {entries.length > 0 ? (
            entries.map((entry) => {
              renderedIndex += 1;
              const index = renderedIndex;
              const isActive = index === activeIndex;
              return (
                <li
                  key={entry.id}
                  id={`palette-opt-${index}`}
                  data-index={index}
                  role="option"
                  aria-selected={isActive}
                  className={`command-palette-item ${isActive ? 'is-active' : ''}`}
                  onMouseEnter={() => setActiveIndex(index)}
                  onClick={() => go(entry.href)}
                >
                  {entry.kind === 'result' ? (
                    <span className="command-palette-result">
                      <span className="command-palette-result-main">
                        {entry.item?.sensitivityLevel === 'sensitive' && entry.item?.type === 'journal' ? (
                          <span className="command-palette-muted">敏感记录 · 内容已隐藏，点击查看日期</span>
                        ) : (
                          entry.label
                        )}
                      </span>
                      {entry.item?.snippet ? <small className="command-palette-snippet">{entry.item.snippet}</small> : null}
                      <small className="command-palette-meta">
                        {entry.hint}
                        {entry.item?.date ? ` · ${entry.item.date}` : ''}
                      </small>
                    </span>
                  ) : (
                    <span className="command-palette-entry">
                      <span>{entry.label}</span>
                      <small className="command-palette-meta">{entry.kind === 'action' ? '快捷动作' : '页面'}</small>
                    </span>
                  )}
                  <ArrowUpRight size={15} aria-hidden="true" />
                </li>
              );
            })
          ) : (
            <li className="command-palette-empty" role="status">
              {isSearching ? (isFetching ? '搜索中…' : isError ? '搜索失败，请重试。' : '没有找到相关内容。') : '没有匹配的页面或动作。'}
            </li>
          )}
        </ul>
        {isSearching && isError ? (
          <div className="command-palette-footnote">
            <span>搜索服务暂时不可用。</span>
            <button className="button button-secondary" type="button" onClick={() => refetch()}>
              重试
            </button>
          </div>
        ) : (
          <p className="command-palette-footnote">
            <span>↑↓ 选择</span>
            <span>Enter 打开</span>
            <span>Esc 关闭</span>
            <span>用自然语言整理内容，请到首页 AI 收件箱。</span>
          </p>
        )}
      </div>
    </dialog>
  );
}
