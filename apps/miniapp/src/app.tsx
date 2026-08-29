import { Component, PropsWithChildren } from 'react';
import { View } from '@tarojs/components';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import type { CSSProperties } from 'react';
import { fontScale } from './lib/font-scale';
import './app.scss';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: false,
      refetchOnWindowFocus: false,
      staleTime: 30_000,
    },
  },
});

class App extends Component<PropsWithChildren> {
  render() {
    // CEND-UI-013：根节点注入 --font-scale，全局核心阅读字号按用户
    // 微信字体设置等比放大（详见 lib/font-scale.ts）。
    const rootStyle = { '--font-scale': String(fontScale()) } as CSSProperties;
    return (
      <QueryClientProvider client={queryClient}>
        <View className="app-root" style={rootStyle}>{this.props.children}</View>
      </QueryClientProvider>
    );
  }
}

export default App;
