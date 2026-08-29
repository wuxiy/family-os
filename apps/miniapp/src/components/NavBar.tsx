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

/** tab 页状态栏占位。 */
export function SafeTop() {
  return <View style={{ height: `${statusBarHeight()}px` }} />;
}

/**
 * 自定义导航（v0.2 无原生导航栏设计）。tab 页用 SafeTop 只补状态栏高度；
 * 二级页传 title 显示返回按钮。
 * CEND-UI-012：设计稿导航区只有返回箭头，页面大标题由 page-head 承担，
 * 故不再渲染居中标题；title 仅用于读屏的返回名称。
 */
export default function NavBar({ title }: { title: string }) {
  const [status, setStatus] = useState(statusBarHeight);
  useEffect(() => setStatus(statusBarHeight()), []);

  return (
    <View className="nav-bar" style={{ paddingTop: `${status}px` }}>
      <View
        className="nav-bar__side nav-bar__back"
        hoverClass="nav-bar__back--active"
        aria-role="button"
        aria-label={`返回，当前页 ${title}`}
        onClick={() => Taro.navigateBack({ delta: 1 }).catch(() => undefined)}
      >
        <Text className="nav-bar__chevron">‹</Text>
      </View>
    </View>
  );
}
