'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { Search } from 'lucide-react';
import { navItems } from './nav-items';

export function SideNav({ onOpenSearch }: { onOpenSearch?: () => void }) {
  const pathname = usePathname();

  function renderItem(item: (typeof navItems)[number]) {
    const Icon = item.icon;
    const active = item.href === '/' ? pathname === '/' : pathname.startsWith(item.href);
    return (
      <Link key={item.href} href={item.href} className={`nav-item ${active ? 'active' : ''}`} aria-current={active ? 'page' : undefined}>
        <Icon size={19} strokeWidth={1.35} aria-hidden="true" />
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
        <button className="nav-item nav-search-trigger" type="button" onClick={onOpenSearch}>
          <Search size={19} strokeWidth={1.35} aria-hidden="true" />
          <span>搜索</span>
          <kbd className="nav-search-kbd" aria-hidden="true">⌘K</kbd>
        </button>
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
        <p><span className="nav-status-dot" aria-hidden="true" /> 一家人的日常，慢慢记。</p>
      </div>
    </aside>
  );
}
