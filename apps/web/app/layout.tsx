import type { Metadata, Viewport } from 'next';
import { Providers } from './providers';
import './globals.css';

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
  themeColor: '#F7F3EA',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="zh-CN">
      <body>
        <Providers>{children}</Providers>
      </body>
    </html>
  );
}
