import { Text, View } from '@tarojs/components';
import { useDidShow } from '@tarojs/taro';
import { useQuery } from '@tanstack/react-query';
import type { CMemberAiStatus } from '@family-os/types';
import { api } from '../lib/api-client';

export function useCloudPermission() {
  const query = useQuery<CMemberAiStatus>({
    queryKey: ['c-ai-status'],
    queryFn: () => api.get<CMemberAiStatus>('/c/ai-status'),
    retry: false,
  });
  useDidShow(() => { void query.refetch(); });
  return query;
}

export function CloudPermission({ query }: { query: ReturnType<typeof useCloudPermission> }) {
  if (query.isError) {
    return (
      <View className="consent-line">
        <Text>云端 AI 许可未知</Text>
        <Text className="text-link" aria-role="button" onClick={() => void query.refetch()}>重试读取许可</Text>
      </View>
    );
  }
  return (
    <Text className="draft-note cloud-permission">
      {query.data ? query.data.providerDisplayName + ' · 云端 AI ' + (query.data.cloudAllowed ? '已开启' : '已关闭') : '正在读取云端 AI 许可…'}
    </Text>
  );
}
