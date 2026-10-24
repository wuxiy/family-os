import type { Metadata, Viewport } from 'next';
import { Providers } from './providers';
import './globals.css';
import './workbench.css';

export const metadata: Metadata = {
  applicationName: 'FamilyOS',
  title: 'FamilyOS',
  description: '私人家庭记录与 AI 明日行动工作台',
  manifest: '/manifest.webmanifest',
  appleWebApp: {
    capable: true,
    title: 'FamilyOS',
    statusBarStyle: 'default',
  },
  icons: {
    icon: '/icon.svg',
    apple: '/icon.svg',
  },
};

export const viewport: Viewport = {
  colorScheme: 'light',
  themeColor: '#F4F5F3',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="zh-CN">
      <body>
        <a className="skip-link" href="#main-content">跳到主要内容</a>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
