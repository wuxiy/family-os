'use client';

import Link from 'next/link';
import { MoreHorizontal } from 'lucide-react';
import { usePathname } from 'next/navigation';
import { useState } from 'react';
import { navItems } from './nav-items';

const OVERFLOW_HREFS = ['/report', '/timeline', '/memory', '/settings'];

const mobilePrimaryNavItems = navItems.filter((item) => !OVERFLOW_HREFS.includes(item.href));
const mobileOverflowNavItems = navItems.filter((item) => OVERFLOW_HREFS.includes(item.href));

export function MobileTabBar() {
  const pathname = usePathname();
  const [moreOpen, setMoreOpen] = useState(false);
  const moreActive = mobileOverflowNavItems.some((item) => pathname.startsWith(item.href));

  return (
    <nav className="mobile-tabs" aria-label="底部导航">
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
            <Icon size={18} strokeWidth={2} />
            <span>{item.short}</span>
          </Link>
        );
      })}
      <button
        className={`mobile-tab mobile-more-trigger ${moreActive ? 'active' : ''}`}
        type="button"
        aria-expanded={moreOpen}
        aria-controls="mobile-more-menu"
        aria-haspopup="menu"
        onClick={() => setMoreOpen((current) => !current)}
      >
        <MoreHorizontal size={18} strokeWidth={2} />
        <span>更多</span>
      </button>
      {moreOpen ? (
        <div id="mobile-more-menu" className="mobile-more-menu" role="menu" aria-label="更多导航">
          {mobileOverflowNavItems.map((item) => {
            const Icon = item.icon;
            const active = pathname.startsWith(item.href);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`mobile-more-item ${active ? 'active' : ''}`}
                role="menuitem"
                aria-current={active ? 'page' : undefined}
                onClick={() => setMoreOpen(false)}
              >
                <Icon size={18} strokeWidth={2} />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </div>
      ) : null}
    </nav>
  );
}
