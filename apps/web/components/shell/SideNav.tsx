'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { navItems } from './nav-items';

export function SideNav() {
  const pathname = usePathname();

  function renderItem(item: (typeof navItems)[number]) {
    const Icon = item.icon;
    const active = item.href === '/' ? pathname === '/' : pathname.startsWith(item.href);
    return (
      <Link key={item.href} href={item.href} className={`nav-item ${active ? 'active' : ''}`} aria-current={active ? 'page' : undefined}>
        <Icon size={18} strokeWidth={1.75} aria-hidden="true" />
        <span>{item.label}</span>
      </Link>
    );
  }

  return (
    <aside className="side-nav">
      <Link href="/" className="brand">
        <span className="brand-mark" aria-hidden="true">F</span>
        <span className="brand-copy">FamilyOS<small>私人家庭工作台</small></span>
      </Link>
      <nav className="nav-list" aria-label="主导航">
        <div className="nav-group">
          <span className="nav-group-label">日常</span>
          {['/', '/journal', '/tasks', '/child'].map((href) => renderItem(navItems.find((item) => item.href === href)!))}
        </div>
        <div className="nav-group">
          <span className="nav-group-label">回看与整理</span>
          {navItems.filter((item) => ['/summary', '/memory', '/report', '/timeline'].includes(item.href)).map(renderItem)}
        </div>
      </nav>
      <div className="nav-footer">
        {renderItem(navItems.find((item) => item.href === '/settings')!)}
        <p>记录 · 行动 · 记忆</p>
      </div>
    </aside>
  );
}
