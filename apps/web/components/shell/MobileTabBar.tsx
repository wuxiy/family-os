'use client';

import Link from 'next/link';
import { MoreHorizontal } from 'lucide-react';
import { usePathname } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';
import { navItems } from './nav-items';

const PRIMARY_HREFS = ['/', '/journal', '/tasks', '/child'];

const mobilePrimaryNavItems = PRIMARY_HREFS.map((href) => navItems.find((item) => item.href === href)!);
const mobileOverflowNavItems = navItems.filter((item) => !PRIMARY_HREFS.includes(item.href));

export function MobileTabBar() {
  const pathname = usePathname();
  const [moreOpen, setMoreOpen] = useState(false);
  const navRef = useRef<HTMLElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const moreActive = mobileOverflowNavItems.some((item) => pathname.startsWith(item.href));

  useEffect(() => {
    if (!moreOpen) return;
    function dismiss(event: PointerEvent) {
      if (event.target instanceof Node && !navRef.current?.contains(event.target)) setMoreOpen(false);
    }
    function escape(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setMoreOpen(false);
        triggerRef.current?.focus();
      }
    }
    document.addEventListener('pointerdown', dismiss);
    document.addEventListener('keydown', escape);
    return () => {
      document.removeEventListener('pointerdown', dismiss);
      document.removeEventListener('keydown', escape);
    };
  }, [moreOpen]);

  return (
    <nav ref={navRef} className="mobile-tabs" aria-label="底部导航">
      {mobilePrimaryNavItems.map((item) => {
        const Icon = item.icon;
        const active = item.href === '/' ? pathname === '/' : pathname.startsWith(item.href);
        return (
          <Link
            key={item.href}
            href={item.href}
            className={`mobile-tab ${active ? 'active' : ''}`}
            aria-current={active ? 'page' : undefined}
            onClick={() => setMoreOpen(false)}
          >
            <Icon size={20} strokeWidth={1.75} aria-hidden="true" />
            <span>{item.short}</span>
          </Link>
        );
      })}
      <button
        ref={triggerRef}
        className={`mobile-tab mobile-more-trigger ${moreActive ? 'active' : ''}`}
        type="button"
        aria-expanded={moreOpen}
        aria-controls="mobile-more-menu"
        onClick={() => setMoreOpen((current) => !current)}
      >
        <MoreHorizontal size={20} strokeWidth={1.75} aria-hidden="true" />
        <span>更多</span>
      </button>
      {moreOpen ? (
        <div id="mobile-more-menu" className="mobile-more-menu" aria-label="更多导航">
          <span className="nav-group-label">回看与设置</span>
          {mobileOverflowNavItems.map((item) => {
            const Icon = item.icon;
            const active = pathname.startsWith(item.href);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`mobile-more-item ${active ? 'active' : ''}`}
                aria-current={active ? 'page' : undefined}
                onClick={() => setMoreOpen(false)}
              >
                <Icon size={18} strokeWidth={1.75} aria-hidden="true" />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </div>
      ) : null}
    </nav>
  );
}
