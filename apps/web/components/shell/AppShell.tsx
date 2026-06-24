import { MobileTabBar } from './MobileTabBar';
import { SideNav } from './SideNav';

export function AppShell({ children }: { children: React.ReactNode }) {
  return (
    <div className="app-shell">
      <SideNav />
      <main className="main">{children}</main>
      <MobileTabBar />
    </div>
  );
}
