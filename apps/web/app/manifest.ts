import type { MetadataRoute } from 'next';

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: 'FamilyOS',
    short_name: 'FamilyOS',
    description: '私人家庭记录与 AI 明日行动工作台',
    start_url: '/',
    scope: '/',
    display: 'standalone',
    background_color: '#F4F5F3',
    theme_color: '#F4F5F3',
    icons: [
      {
        src: '/icon.svg',
        sizes: 'any',
        type: 'image/svg+xml',
        purpose: 'maskable',
      },
    ],
  };
}
