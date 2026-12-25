import { Text, View } from '@tarojs/components';
import { ApiException } from '../lib/api-client';
import Skeleton from './Skeleton';

/**
 * 局部查询状态（STATE-12：加载/空态/错误互斥）。后台刷新由
 * isFetching 单独传 refreshHint 显示，不重复整页骨架。
 */
export default function QueryState<T>({
  data,
  isLoading,
  error,
  onRetry,
  skeleton,
  empty,
  emptyNote,
  render,
}: {
  data: T | undefined;
  isLoading: boolean;
  error: unknown;
  onRetry: () => void;
  skeleton: React.ReactNode;
  empty: (value: T) => boolean;
  emptyNote: string;
  render: (value: T) => React.ReactNode;
}) {
  if (isLoading && data === undefined) {
    return <View>{skeleton}</View>;
  }
  if (data === undefined || data === null) {
    return <ErrorBlock error={error} onRetry={onRetry} />;
  }
  if (empty(data)) {
    return (
      <View>
        <View className="empty-note">{emptyNote}</View>
      </View>
    );
  }
  return <>{render(data)}</>;
}

export function ErrorBlock({ error, onRetry, fallback }: { error: unknown; fallback?: string; onRetry: () => void }) {
  const forbidden = error instanceof ApiException && error.status === 403;
  const message =
    error instanceof ApiException
      ? error.message
      : fallback ?? (error instanceof Error ? error.message : '请求失败，请稍后重试。');
  return (
    <View className="error-block">
      <Text className="error-block__message">
        {forbidden ? '当前家庭成员身份无权查看该内容。' : message}
      </Text>
      {!forbidden && (
        <Text className="text-link" aria-role="button" onClick={onRetry}>
          重试
        </Text>
      )}
    </View>
  );
}

export function SkeletonLine({ height = 16 }: { height?: number }) {
  return <Skeleton height={height} radius={4} />;
}
