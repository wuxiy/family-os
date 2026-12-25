import { useState } from 'react';
import Taro from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import type { FamilyMember } from '@family-os/types';
import { api } from '../../lib/api-client';
import { clearToken } from '../../lib/session';
import { useRequireSession, useSessionMe } from '../../hooks/useAuth';
import { SafeTop } from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import ConfirmDialog from '../../components/ConfirmDialog';
import './index.scss';

export default function ProfilePage() {
  useRequireSession();
  const me = useSessionMe();
  const queryClient = useQueryClient();
  const [logoutOpen, setLogoutOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const members = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });

  async function logout() {
    if (loggingOut) {
      return;
    }
    setLoggingOut(true);
    try {
      await api.post('/c/auth/logout');
    } catch {
      // 401/网络失败同样清理本地令牌（认证契约）。
    } finally {
      clearToken();
      await queryClient.clear();
      setLoggingOut(false);
      void Taro.reLaunch({ url: '/pages/entry/index' });
    }
  }

  return (
    <View className="screen screen--tab">
      <SafeTop />
      <View className="page-pad">
        {me.isLoading && me.data === undefined ? (
          <View className="profile-skeleton">
            <Skeleton height={64} width="70%" />
            <Skeleton height={56} />
            <Skeleton height={56} />
            <Skeleton height={56} />
          </View>
        ) : me.isError ? (
          <View className="error-block">
            <Text className="error-block__message">身份信息加载失败，请稍后重试。</Text>
            <Text className="text-link" aria-role="button" onClick={() => void me.refetch()}>
              重试
            </Text>
          </View>
        ) : me.data === undefined ? null : (
          <>
            <View className="identity-head">
              <Text className="avatar">{(me.data.member.displayName ?? '').slice(0, 1)}</Text>
              <View className="identity-head__text">
                <Text className="identity-head__name">{me.data.member.displayName}</Text>
                <Text className="identity-head__meta">
                  {me.data.family.name}，{members.isError ? '成员数量暂不可用' : members.data ? `${members.data.length} 位成员` : '正在读取成员…'}
                </Text>
              </View>
            </View>

            {members.isError && (
              <Text className="text-link" aria-role="button" onClick={() => void members.refetch()}>重试读取成员</Text>
            )}
            <View className="settings-list">
              <View
                className="settings-row"
                aria-role="button"
                onClick={() => Taro.navigateTo({ url: '/pages/settings/index?section=home' })}
              >
                <View className="settings-row__main">
                  <Text className="settings-row__strong">家庭</Text>
                  <Text className="settings-row__small">成员与家庭档案（只读）</Text>
                </View>
                <Text className="settings-row__aside">›</Text>
              </View>
              <View
                className="settings-row"
                aria-role="button"
                onClick={() => Taro.navigateTo({ url: '/pages/settings/index?section=privacy' })}
              >
                <View className="settings-row__main">
                  <Text className="settings-row__strong">隐私与 AI</Text>
                  <Text className="settings-row__small">可为单条记录关闭云端 AI</Text>
                </View>
                <Text className="settings-row__aside">›</Text>
              </View>
              <View
                className="settings-row"
                aria-role="button"
                onClick={() => Taro.navigateTo({ url: '/pages/settings/index?section=account' })}
              >
                <View className="settings-row__main">
                  <Text className="settings-row__strong">数据与账户</Text>
                  <Text className="settings-row__small">登录身份与数据管理</Text>
                </View>
                <Text className="settings-row__aside">›</Text>
              </View>
            </View>

            <View className="profile-logout">
              <Text
                className="button button--secondary button--wide"
                aria-role="button"
                onClick={() => setLogoutOpen(true)}
              >
                退出登录
              </Text>
            </View>

            <Text className="privacy-copy">完整数据导出和全量删除由 Owner 在 Web 管理端操作。</Text>
          </>
        )}
      </View>

      {logoutOpen && (
        <ConfirmDialog
          title="退出登录？"
          body="退出后需要重新通过微信登录；本机草稿会保留。"
          confirmLabel="退出"
          danger
          submitting={loggingOut}
          onConfirm={logout}
          onCancel={() => setLogoutOpen(false)}
        />
      )}
    </View>
  );
}
