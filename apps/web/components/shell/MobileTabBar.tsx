'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { Search } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { navItems } from './nav-items';

const PRIMARY_HREFS = ['/', '/journal', '/tasks', '/child'];
const primaryItems = PRIMARY_HREFS.map((href) => navItems.find((item) => item.href === href)!);
const overflowItems = navItems.filter((item) => !PRIMARY_HREFS.includes(item.href));

function MenuGlyph({ open = false }: { open?: boolean }) {
  return <span className={`menu-glyph ${open ? 'is-open' : ''}`} aria-hidden="true"><i /><i /></span>;
}

export function MobileTabBar({ onOpenSearch }: { onOpenSearch?: () => void }) {
  const pathname = usePathname();
  const [moreOpen, setMoreOpen] = useState(false);
  const dialogRef = useRef<HTMLDialogElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const moreActive = overflowItems.some((item) => pathname.startsWith(item.href));

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (moreOpen && !dialog.open) dialog.showModal();
    if (!moreOpen && dialog.open) dialog.close();
  }, [moreOpen]);

  useEffect(() => {
    if (!moreOpen) return;
    const overflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const desktop = window.matchMedia('(min-width: 841px)');
    function closeOnDesktop(event: MediaQueryListEvent) {
      if (event.matches) setMoreOpen(false);
    }
    desktop.addEventListener('change', closeOnDesktop);
    return () => {
      document.body.style.overflow = overflow;
      desktop.removeEventListener('change', closeOnDesktop);
    };
  }, [moreOpen]);

  function closeMenu() {
    setMoreOpen(false);
  }

  return (
    <nav className="mobile-tabs" aria-label="底部导航">
      {primaryItems.map((item) => {
        const Icon = item.icon;
        const active = item.href === '/' ? pathname === '/' : pathname.startsWith(item.href);
        return (
          <Link key={item.href} href={item.href} className={`mobile-tab ${active ? 'active' : ''}`} aria-current={active ? 'page' : undefined} onClick={closeMenu}>
            <Icon size={21} strokeWidth={1.35} aria-hidden="true" />
            <span>{item.short}</span>
          </Link>
        );
      })}
      <button ref={triggerRef} className={`mobile-tab mobile-more-trigger ${moreActive ? 'active' : ''}`} type="button" aria-expanded={moreOpen} aria-haspopup="dialog" aria-controls="mobile-more-dialog" onClick={() => setMoreOpen(true)}>
        <MenuGlyph open={moreOpen} />
        <span>更多</span>
      </button>
      <dialog id="mobile-more-dialog" ref={dialogRef} className="mobile-more-dialog" aria-labelledby="mobile-more-title" onCancel={closeMenu} onClose={() => { closeMenu(); triggerRef.current?.focus(); }} onClick={(event) => { if (event.target === event.currentTarget) closeMenu(); }}>
        <div id="mobile-more-menu" className="mobile-more-menu">
          <div className="mobile-menu-heading">
            <span className="brand-copy">FamilyOS<small>私人家庭工作台</small></span>
            <button className="icon-button mobile-menu-close" type="button" aria-label="关闭更多导航" onClick={closeMenu}><MenuGlyph open /></button>
          </div>
          <div className="mobile-menu-intro"><span className="page-eyebrow">回看与整理</span><h2 id="mobile-more-title">日常，慢慢积累。</h2></div>
          <button
            className="mobile-more-item mobile-search-item"
            type="button"
            style={{ animationDelay: '60ms' }}
            onClick={() => {
              closeMenu();
              onOpenSearch?.();
            }}
          >
            <Search size={22} strokeWidth={1.35} aria-hidden="true" />
            <span>搜索家庭内容</span>
            <span className="menu-item-index" aria-hidden="true">⌘K</span>
          </button>
          {overflowItems.map((item, index) => {
            const Icon = item.icon;
            const active = pathname.startsWith(item.href);
            return (
              <Link key={item.href} href={item.href} className={`mobile-more-item ${active ? 'active' : ''}`} aria-current={active ? 'page' : undefined} style={{ animationDelay: `${100 + index * 55}ms` }} onClick={closeMenu}>
                <Icon size={22} strokeWidth={1.35} aria-hidden="true" />
                <span>{item.label}</span><span className="menu-item-index" aria-hidden="true">0{index + 1}</span>
              </Link>
            );
          })}
          <p className="mobile-menu-footnote">AI 提出建议，决定留给你。</p>
        </div>
      </dialog>
    </nav>
  );
}
