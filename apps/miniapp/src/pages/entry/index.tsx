import { useState } from 'react';
import Taro from '@tarojs/taro';
import { Input, Text, View } from '@tarojs/components';
import { useQueryClient } from '@tanstack/react-query';
import type { CLoginResult } from '@family-os/types';
import { api, ApiException } from '../../lib/api-client';
import { clearToken, saveToken } from '../../lib/session';
import { isCompleteInviteCode, normalizeInviteCode } from '../../lib/invite';
import { useCooldown } from '../../hooks/useCooldown';
import { platformLogin } from '../../platform';
import './index.scss';

export default function EntryPage() {
  const queryClient = useQueryClient();
  const [loginState, setLoginState] = useState<'idle' | 'loading'>('idle');
  const [joinOpen, setJoinOpen] = useState(false);
  const [inviteCode, setInviteCode] = useState('');
  const [joining, setJoining] = useState(false);
  const [error, setError] = useState('');
  // ERR-04：429 冷却倒计时，期间禁止重复提交。
  const cooldown = useCooldown();

  async function enter(result: CLoginResult) {
    saveToken(result.token);
    await queryClient.invalidateQueries();
    await Taro.reLaunch({ url: '/pages/today/index' });
  }

  async function wechatLogin() {
    if (loginState === 'loading') {
      return;
    }
    setLoginState('loading');
    setError('');
    try {
      const code = await platformLogin.login();
      const result = await api.post<CLoginResult>('/c/auth/wechat-login', { code });
      await enter(result);
    } catch (exception) {
      if (exception instanceof ApiException) {
        if (exception.code === 'JOIN_REQUIRED') {
          // 未绑定身份 → 邀请码流程，不自动重试（AUTH-03）。
          setJoinOpen(true);
          setError('该微信尚未加入家庭，请输入邀请码。');
        } else {
          setError(exception.message);
        }
      } else {
        setError('登录失败，请稍后重试。');
      }
      setLoginState('idle');
    }
  }

  async function join() {
    if (joining || cooldown.remainingSeconds > 0 || !isCompleteInviteCode(inviteCode)) {
      return;
    }
    setJoining(true);
    setError('');
    try {
      const wechatCode = await platformLogin.login();
      const result = await api.post<CLoginResult>('/c/auth/join', {
        inviteCode,
        wechatCode,
      });
      await enter(result);
    } catch (exception) {
      if (exception instanceof ApiException) {
        if (exception.status === 401) {
          return; // api-client 已清理令牌并跳转。
        }
        if (exception.retryAfterSeconds !== null && exception.retryAfterSeconds > 0) {
          // 进入冷却：剩余等待时间由倒计时持续展示，期间按钮禁用。
          setError('');
          cooldown.start(exception.retryAfterSeconds);
        } else {
          setError(exception.message);
        }
      } else {
        setError('加入失败，请稍后重试。');
      }
      setJoining(false);
    }
  }

  return (
    <View className="screen">
      <View className="entry-screen">
        <View className="entry-screen__intro">
          <Text className="brand">FamilyOS</Text>
          <View className="entry-screen__copy">
            <Text className="page-title">回到家里</Text>
            <Text className="page-lead">记录日常，也记住重要的事。</Text>
          </View>
        </View>
        <View className="entry-screen__body">
          <Text
            className={`button button--primary button--wide${loginState === 'loading' ? ' button--disabled' : ''}`}
            aria-role="button"
            aria-disabled={loginState === 'loading'}
            onClick={loginState === 'loading' ? undefined : wechatLogin}
          >
            {loginState === 'loading' ? '登录中' : '微信登录'}
          </Text>
          {!joinOpen && (
            <Text className="text-link text-link--center" aria-role="button" onClick={() => setJoinOpen(true)}>
              使用家庭邀请码加入
            </Text>
          )}
          {joinOpen && (
            <View className="entry-join">
              <View className="field">
                <Text className="entry-join__label">家庭邀请码（8 位）</Text>
                <Input
                  className="input entry-join__input"
                  value={inviteCode}
                  maxlength={8}
                  placeholder="由家庭 Owner 在 Web 端生成"
                  aria-label="家庭邀请码"
                  onInput={(event) => setInviteCode(normalizeInviteCode(event.detail.value))}
                />
                <Text className="entry-join__helper">邀请码 24 小时内有效，只能使用一次</Text>
              </View>
              <Text
                className={`button button--secondary button--wide${
                  joining || cooldown.remainingSeconds > 0 || inviteCode.length !== 8 ? ' button--disabled' : ''
                }`}
                aria-role="button"
                aria-disabled={joining || cooldown.remainingSeconds > 0 || inviteCode.length !== 8}
                onClick={join}
              >
                {joining ? '加入中' : '绑定家庭'}
              </Text>
            </View>
          )}
          {cooldown.remainingSeconds > 0 ? (
            <Text className="entry-join__error">尝试次数过多，请 {cooldown.remainingSeconds} 秒后再试。</Text>
          ) : (
            error !== '' && <Text className="entry-join__error">{error}</Text>
          )}
        </View>
        {/* CEND-UI-010：本地登录态重置降为长按彩蛋，调试能力不再常驻首屏。 */}
        <Text
          className="entry-screen__foot"
          onLongPress={() => {
            clearToken();
            setError('');
          }}
        >
          家庭数据保持私密；云端 AI 由你决定是否开启。
        </Text>
      </View>
    </View>
  );
}
