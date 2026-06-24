'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { navItems } from './nav-items';

export function MobileTabBar() {
  const pathname = usePathname();

  return (
    <nav className="mobile-tabs" aria-label="底部导航">
      {navItems.map((item) => {
        const Icon = item.icon;
        const active = item.href === '/' ? pathname === '/' : pathname.startsWith(item.href);
        return (
          <Link key={item.href} href={item.href} className={`mobile-tab ${active ? 'active' : ''}`}>
            <Icon size={18} strokeWidth={2} />
            <span>{item.short}</span>
          </Link>
        );
      })}
    </nav>
  );
}
