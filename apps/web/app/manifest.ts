import type { MetadataRoute } from 'next';

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: 'FamilyOS',
    short_name: 'FamilyOS',
    description: '私人家庭记录与 AI 明日行动工作台',
    start_url: '/',
    scope: '/',
    display: 'standalone',
    background_color: '#F7F3EA',
    theme_color: '#F7F3EA',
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
