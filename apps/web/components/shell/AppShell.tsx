import { MobileTabBar } from './MobileTabBar';
import { SideNav } from './SideNav';
import { WorkspaceMotion } from './WorkspaceMotion';

export function AppShell({ children }: { children: React.ReactNode }) {
  return (
    <div className="app-shell">
      <SideNav />
      <main id="main-content" className="main" tabIndex={-1}>{children}</main>
      <WorkspaceMotion />
      <MobileTabBar />
    </div>
  );
}
