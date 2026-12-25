import Taro, { useRouter } from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useQuery } from '@tanstack/react-query';
import type { CMemberAiStatus, FamilyMember } from '@family-os/types';
import { api } from '../../lib/api-client';
import { useRequireSession, useSessionMe } from '../../hooks/useAuth';
import NavBar from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import './index.scss';

type Section = 'home' | 'privacy' | 'account';

const ROLE_LABELS: Record<string, string> = {
  father: '爸爸',
  mother: '妈妈',
  child: '孩子',
  grandmother: '奶奶/外婆',
  other: '成员',
};

function normalizeSection(value: string | undefined): Section {
  return value === 'privacy' || value === 'account' ? value : 'home';
}

export default function SettingsPage() {
  useRequireSession();
  const router = useRouter();
  const section = normalizeSection(router.params.section);
  const me = useSessionMe();
  const members = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const aiStatus = useQuery<CMemberAiStatus>({
    queryKey: ['c-ai-status'],
    queryFn: () => api.get<CMemberAiStatus>('/c/ai-status'),
    // STATE-09：AI 状态失败显示未知态并可重试，不误显示为“已关闭”。
    retry: false,
  });

  return (
    <View className="screen">
      <NavBar title="设置" />
      <View className="page-pad">
        {section === 'home' && (
          <>
            <Text className="section-title">我的家庭</Text>
            {me.data !== undefined && (
              <View className="option-row">
                <View className="option-row__copy">
                  <Text className="settings-row__strong">{me.data.family.name}</Text>
                  <Text className="settings-row__small">
                    {members.isError ? '成员数量暂不可用' : members.data ? `${members.data.length} 位成员` : '正在读取成员…'}，时区 {me.data.family.timezone}
                  </Text>
                </View>
              </View>
            )}
            {members.isLoading && members.data === undefined ? (
              <View className="settings-skeleton">
                <Skeleton height={48} />
                <Skeleton height={48} />
              </View>
            ) : members.isError ? (
              <View className="error-block">
                <Text className="error-block__message">成员列表加载失败。</Text>
                <Text className="text-link" aria-role="button" onClick={() => void members.refetch()}>
                  重试
                </Text>
              </View>
            ) : (
              (members.data ?? []).map((member) => (
                <View key={member.id} className="option-row">
                  <View className="option-row__copy">
                    <Text className="settings-row__strong">{member.displayName}</Text>
                    <Text className="settings-row__small">{ROLE_LABELS[member.role] ?? member.role}</Text>
                  </View>
                  {me.data?.member.memberId === member.id && <Text className="settings-tag">当前身份</Text>}
                </View>
              ))
            )}
            <Text className="privacy-copy">成员与家庭档案由 Owner 在 Web 端管理。</Text>
          </>
        )}

        {section === 'privacy' && (
          <>
            <Text className="section-title">隐私与 AI</Text>
            {aiStatus.isLoading && aiStatus.data === undefined ? (
              <View className="settings-skeleton">
                <Skeleton height={48} />
                <Skeleton height={48} />
              </View>
            ) : aiStatus.isError ? (
              <View className="error-block">
                <Text className="error-block__message">AI 状态暂不可用，无法确认当前配置。</Text>
                <Text className="text-link" aria-role="button" onClick={() => void aiStatus.refetch()}>
                  重试
                </Text>
              </View>
            ) : aiStatus.data !== undefined ? (
              <>
                <View className="option-row">
                  <View className="option-row__copy">
                    <Text className="settings-row__strong">云端 AI</Text>
                    <Text className="settings-row__small">
                      {aiStatus.data.providerDisplayName} · {aiStatus.data.modelName}
                    </Text>
                  </View>
                  <Text className="settings-tag">{aiStatus.data.cloudAllowed ? '已开启' : '已关闭'}</Text>
                </View>
                <View className="option-row">
                  <View className="option-row__copy">
                    <Text className="settings-row__strong">单条记录 AI 开关</Text>
                    <Text className="settings-row__small">每条记录都可以单独关闭 AI 分析</Text>
                  </View>
                </View>
              </>
            ) : null}
            <Text className="privacy-copy">
              全局 AI 许可由 Owner 在 Web 端管理；在这里始终可见，但成员不可修改。
            </Text>
          </>
        )}

        {section === 'account' && (
          <>
            <Text className="section-title">数据与账户</Text>
            {me.data !== undefined && (
              <>
                <View className="option-row">
                  <View className="option-row__copy">
                    <Text className="settings-row__strong">登录身份</Text>
                    <Text className="settings-row__small">{me.data.member.displayName}（家庭成员）</Text>
                  </View>
                </View>
                {me.data.identities.map((identity) => (
                  <View key={identity.id} className="option-row">
                    <View className="option-row__copy">
                      <Text className="settings-row__strong">
                        {identity.provider === 'wechat-miniapp' ? '微信' : identity.provider === 'fake-wechat-miniapp' ? '微信（本地测试）' : identity.provider}
                      </Text>
                      <Text className="settings-row__small">已绑定</Text>
                    </View>
                  </View>
                ))}
              </>
            )}
            <Text className="privacy-copy">完整数据导出和全量删除由 Owner 在 Web 管理端操作。</Text>
            <Text
              className="text-link"
              aria-role="button"
              onClick={() => Taro.switchTab({ url: '/pages/profile/index' })}
            >
              返回“我的”退出登录
            </Text>
          </>
        )}
      </View>
    </View>
  );
}
