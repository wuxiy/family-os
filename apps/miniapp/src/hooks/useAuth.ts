import { useEffect } from 'react';
import Taro from '@tarojs/taro';
import { useQuery } from '@tanstack/react-query';
import type { CSessionMe } from '@family-os/types';
import { api } from '../lib/api-client';
import { getToken } from '../lib/session';

/** 会话引导：受保护页面未登录时回到登录页（FLOW-11 返回手势不可重入）。 */
export function useRequireSession() {
  useEffect(() => {
    if (getToken() === null) {
      void Taro.reLaunch({ url: '/pages/entry/index' });
    }
  }, []);
}

export function useSessionMe() {
  return useQuery<CSessionMe>({
    queryKey: ['c-me'],
    queryFn: () => api.get<CSessionMe>('/c/auth/me'),
    enabled: getToken() !== null,
  });
}
