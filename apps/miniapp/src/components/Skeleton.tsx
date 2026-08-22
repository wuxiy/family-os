import { View } from '@tarojs/components';

/** 定高骨架占位（STATE-10：结构与最终内容一致，避免布局跳动）。 */
export default function Skeleton({ height, width, radius }: { height: number; width?: string; radius?: number }) {
  return (
    <View
      className="skeleton"
      style={{
        height: `${height}px`,
        width: width ?? '100%',
        borderRadius: radius !== undefined ? `${radius}px` : undefined,
      }}
    />
  );
}
