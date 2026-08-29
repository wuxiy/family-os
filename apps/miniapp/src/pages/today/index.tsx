import Taro, { useDidShow } from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useQuery } from '@tanstack/react-query';
import type { AiSuggestion, DailyJournal, FamilyTask, MemoryCandidate } from '@family-os/types';
import { api } from '../../lib/api-client';
import { daypartGreeting, formatChineseDate, todayIso } from '../../lib/date';
import { useRequireSession, useSessionMe } from '../../hooks/useAuth';
import { SafeTop } from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import { ErrorBlock } from '../../components/QueryState';
import './index.scss';

export default function TodayPage() {
  useRequireSession();
  const today = todayIso();
  const me = useSessionMe();

  const journals = useQuery<DailyJournal[]>({
    queryKey: ['journals', today],
    queryFn: () => api.get<DailyJournal[]>(`/journals?date=${today}`),
  });
  const suggestion = useQuery<AiSuggestion | null>({
    queryKey: ['suggestion', today],
    queryFn: () => api.get<AiSuggestion | null>(`/suggestions?for_date=${today}`),
  });
  const tasks = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'today'],
    queryFn: () => api.get<FamilyTask[]>('/tasks?scope=today'),
  });
  // CEND-AUD-004：待确认记忆候选独立区块；失败只影响本区块。
  const memoryCandidates = useQuery<MemoryCandidate[]>({
    queryKey: ['memory-candidates', 'pending'],
    queryFn: () => api.get<MemoryCandidate[]>('/memory-candidates?status=pending'),
  });

  useDidShow(() => {
    void journals.refetch();
    void suggestion.refetch();
    void tasks.refetch();
    void memoryCandidates.refetch();
  });

  const focus = suggestion.data !== undefined && suggestion.data !== null && suggestion.data.status === 'pending'
    ? suggestion.data
    : null;
  const pendingTasks = (tasks.data ?? []).filter((task) => task.status === 'pending');

  return (
    <View className="screen screen--tab">
      <SafeTop />
      <View className="page-pad">
        <View className="page-head">
          <Text className="page-head__eyeline">{formatChineseDate(today)}</Text>
          {/* 设计 02：时段问候 + 称呼（「晚上好，爸爸」）；身份未就绪时先不称呼。 */}
          <Text className="page-title">
            {me.data !== undefined ? `${daypartGreeting()}，${me.data.member.displayName}` : daypartGreeting()}
          </Text>
        </View>

        <View className="section-block">
          {suggestion.isLoading && suggestion.data === undefined ? (
            <View className="skeleton-stack">
              <Skeleton height={14} width="72px" />
              <Skeleton height={26} />
              <Skeleton height={16} width="60%" />
            </View>
          ) : suggestion.isError ? (
            <ErrorBlock error={suggestion.error} onRetry={() => void suggestion.refetch()} />
          ) : focus !== null ? (
            <View className="focus-block">
              <Text className="focus-block__label">今晚</Text>
              <Text className="focus-block__title">{focus.title}</Text>
              {focus.suggestedWords !== null && focus.suggestedWords !== '' && (
                <Text className="focus-block__copy">{focus.suggestedWords}</Text>
              )}
              <Text
                className="button button--primary"
                aria-role="button"
                aria-label={`完成后反馈：${focus.title}`}
                onClick={() => Taro.switchTab({ url: '/pages/plan/index' })}
              >
                完成后反馈
              </Text>
            </View>
          ) : (
            <View className="empty-note">今天还没有待确认的 AI 行动。先记录一条，晚上再看回顾。</View>
          )}
        </View>

        <View className="section-block">
          {journals.isLoading && journals.data === undefined ? (
            <View className="skeleton-stack">
              <Skeleton height={20} width="50%" />
              <Skeleton height={16} />
            </View>
          ) : journals.isError ? (
            <ErrorBlock error={journals.error} onRetry={() => void journals.refetch()} />
          ) : (
            <View
              className="quiet-row"
              aria-role="button"
              aria-label={`查看记录，今天 ${(journals.data ?? []).length} 条家庭记录`}
              onClick={() => Taro.navigateTo({ url: '/pages/record-history/index' })}
            >
              <View className="quiet-row__main">
                <Text className="quiet-row__strong">今天已记录</Text>
                <Text className="quiet-row__small">{(journals.data ?? []).length} 条家庭记录</Text>
              </View>
              <View className="quiet-row__aside">
                <Text>查看记录 ›</Text>
              </View>
            </View>
          )}
          <View
            className="quiet-row"
            aria-role="button"
            onClick={() => Taro.switchTab({ url: '/pages/record-edit/index' })}
          >
            <View className="quiet-row__main">
              <Text className="quiet-row__strong">继续记录</Text>
              <Text className="quiet-row__small">写下今天发生的另一件事</Text>
            </View>
            <View className="quiet-row__aside">
              <Text>去记录 ›</Text>
            </View>
          </View>
        </View>

        <View className="section-block">
          <Text className="block-label">待确认的家庭记忆</Text>
          {memoryCandidates.isLoading && memoryCandidates.data === undefined ? (
            <View className="skeleton-stack">
              <Skeleton height={44} />
              <Skeleton height={44} />
            </View>
          ) : memoryCandidates.isError ? (
            <ErrorBlock error={memoryCandidates.error} onRetry={() => void memoryCandidates.refetch()} />
          ) : (memoryCandidates.data ?? []).length === 0 ? (
            <View className="empty-note">暂无待确认的家庭记忆候选。</View>
          ) : (
            (memoryCandidates.data ?? []).slice(0, 3).map((candidate) => (
              <View
                key={candidate.id}
                className="quiet-row"
                aria-role="button"
                aria-label={`确认记忆候选：${candidate.title}`}
                onClick={() => Taro.navigateTo({ url: '/pages/memory/index' })}
              >
                <View className="quiet-row__main">
                  <Text className="quiet-row__strong">{candidate.title}</Text>
                  <Text className="quiet-row__small">{candidate.reason ?? '来自每日回顾'}</Text>
                </View>
                <View className="quiet-row__aside">
                  <Text>去确认 ›</Text>
                </View>
              </View>
            ))
          )}
        </View>

        <View className="section-block">
          <Text className="block-label">接下来 · {pendingTasks.length} 项</Text>
          {tasks.isLoading && tasks.data === undefined ? (
            <View className="skeleton-stack">
              <Skeleton height={44} />
              <Skeleton height={44} />
            </View>
          ) : tasks.isError ? (
            <ErrorBlock error={tasks.error} onRetry={() => void tasks.refetch()} />
          ) : pendingTasks.length === 0 ? (
            <View className="empty-note">今天没有待执行的任务。</View>
          ) : (
            pendingTasks.slice(0, 3).map((task) => (
              <View
                key={task.id}
                className="quiet-row"
                aria-role="button"
                onClick={() => Taro.switchTab({ url: '/pages/plan/index' })}
              >
                <View className="quiet-row__main">
                  <Text className="quiet-row__strong">{task.title}</Text>
                  <Text className="quiet-row__small">{task.dueTime ?? task.description ?? ''}</Text>
                </View>
                {task.dueTime !== null && (
                  <View className="quiet-row__aside">
                    <Text>{task.dueTime}</Text>
                  </View>
                )}
              </View>
            ))
          )}
        </View>
      </View>
    </View>
  );
}
