import { useEffect, useState } from 'react';
import Taro from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import './NavBar.scss';

let cachedStatusBarHeight: number | null = null;

function statusBarHeight(): number {
  if (cachedStatusBarHeight === null) {
    try {
      const info = Taro.getSystemInfoSync();
      cachedStatusBarHeight = typeof info.statusBarHeight === 'number' ? info.statusBarHeight : 20;
    } catch {
      cachedStatusBarHeight = 20;
    }
  }
  return cachedStatusBarHeight;
}

/**
 * 自定义导航（v0.2 无原生导航栏设计）。tab 页用 SafeTop 只补状态栏高度；
 * 二级页传 title 显示返回按钮。
 */
export function SafeTop() {
  return <View style={{ height: `${statusBarHeight()}px` }} />;
}

export default function NavBar({ title }: { title: string }) {
  const [status, setStatus] = useState(statusBarHeight);
  useEffect(() => setStatus(statusBarHeight()), []);

  return (
    <View className="nav-bar" style={{ paddingTop: `${status}px` }}>
      <View
        className="nav-bar__side nav-bar__back"
        hoverClass="nav-bar__back--active"
        onClick={() => Taro.navigateBack({ delta: 1 }).catch(() => undefined)}
      >
        <Text className="nav-bar__chevron">‹</Text>
      </View>
      <Text className="nav-bar__title">{title}</Text>
      <View className="nav-bar__side" />
    </View>
  );
}
