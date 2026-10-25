'use client';

import { useEffect, useState } from 'react';
import { CommandPalette } from './CommandPalette';
import { InstallHint } from './InstallHint';
import { MobileTabBar } from './MobileTabBar';
import { SideNav } from './SideNav';
import { WorkspaceMotion } from './WorkspaceMotion';

function isEditableTarget(target: EventTarget | null) {
  if (!(target instanceof HTMLElement)) {
    return false;
  }
  return (
    target.isContentEditable ||
    target.tagName === 'INPUT' ||
    target.tagName === 'TEXTAREA' ||
    target.tagName === 'SELECT'
  );
}

export function AppShell({ children }: { children: React.ReactNode }) {
  const [paletteOpen, setPaletteOpen] = useState(false);

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        setPaletteOpen((open) => !open);
        return;
      }
      if (event.key === '/' && !event.metaKey && !event.ctrlKey && !event.altKey && !isEditableTarget(event.target)) {
        event.preventDefault();
        setPaletteOpen(true);
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, []);

  return (
    <div className="app-shell">
      <SideNav onOpenSearch={() => setPaletteOpen(true)} />
      <main id="main-content" className="main" tabIndex={-1}>{children}</main>
      <WorkspaceMotion />
      <MobileTabBar onOpenSearch={() => setPaletteOpen(true)} />
      <InstallHint />
      <CommandPalette open={paletteOpen} onClose={() => setPaletteOpen(false)} />
    </div>
  );
}
