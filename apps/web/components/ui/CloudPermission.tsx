'use client';

import type { AiSettings } from '@family-os/types';
import { useQuery } from '@tanstack/react-query';
import { api } from '@/lib/api-client';

export function useCloudPermission() {
  const query = useQuery<AiSettings>({
    queryKey: ['ai-settings'],
    queryFn: () => api.get<AiSettings>('/ai/settings'),
    retry: false,
  });
  return { settings: query.isError ? undefined : query.data, failed: query.isError, retry: query.refetch };
}

export function CloudPermission({ permission }: { permission: ReturnType<typeof useCloudPermission> }) {
  const { settings, failed, retry } = permission;
  return (
    <div className="cloud-permission" role="status">
      {failed ? (
        <>
          云端 AI 许可未知
          <button className="button button-secondary" type="button" onClick={() => void retry()}>重试读取许可</button>
        </>
      ) : settings ? (
        <span>{settings.provider === 'deepseek' ? 'DeepSeek' : settings.provider} · 云端 AI {settings.cloudAllowed ? '已开启' : '已关闭'}</span>
      ) : '正在读取云端 AI 许可…'}
    </div>
  );
}
