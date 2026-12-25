import Taro from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import type { DailyJournal, JournalDayStatus } from '@family-os/types';
import { api } from '../../lib/api-client';
import { addDaysIso, timeLabel, todayIso } from '../../lib/date';
import { deriveJournalTitle, groupJournalsByDay, journalPreview } from '../../lib/journal';
import { useRequireSession } from '../../hooks/useAuth';
import NavBar from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import './index.scss';

/** 客户端筛选分段（M4 契约：列表用 /journals?from=&to=，日条用 /journals/recent-days）。 */
const SEGMENTS = [
  { label: '7 天', days: 7 },
  { label: '30 天', days: 30 },
  { label: '90 天', days: 90 },
] as const;

const DAY_STRIP_DAYS = 14;

export default function RecordHistoryPage() {
  useRequireSession();
  const today = todayIso();
  const [days, setDays] = useState<number>(30);
  const from = addDaysIso(today, -(days - 1));

  const journals = useQuery<DailyJournal[]>({
    queryKey: ['journals', 'range', from, today],
    queryFn: () => api.get<DailyJournal[]>(`/journals?from=${from}&to=${today}`),
  });
  const dayStatuses = useQuery<JournalDayStatus[]>({
    queryKey: ['journals', 'recent-days', DAY_STRIP_DAYS],
    queryFn: () => api.get<JournalDayStatus[]>(`/journals/recent-days?days=${DAY_STRIP_DAYS}`),
  });

  const groups = groupJournalsByDay(journals.data ?? [], today);
  const strip = (dayStatuses.data ?? []).slice(-DAY_STRIP_DAYS);

  return (
    <View className="screen">
      <NavBar title="记录历史" />
      <View className="page-pad">
        <View className="page-head">
          <Text className="page-title">记录</Text>
          <Text className="page-lead">按日回看家庭里真实发生的事。</Text>
        </View>

        <View className="segment-row" aria-role="radiogroup">
          {SEGMENTS.map((segment) => (
            <Text
              key={segment.days}
              className={`segment-row__item${segment.days === days ? ' segment-row__item--active' : ''}`}
              aria-role="radio"
              aria-checked={segment.days === days}
              onClick={() => setDays(segment.days)}
            >
              {segment.label}
            </Text>
          ))}
        </View>

        <View className="section-block">
          <Text className="block-label">
            最近 14 天的记录{strip.length > 0 ? ` · ${strip[0].date.slice(5)} 至 ${strip[strip.length - 1].date.slice(5)}` : ''}
          </Text>
          {dayStatuses.isLoading && dayStatuses.data === undefined ? (
            <Skeleton height={32} />
          ) : dayStatuses.isError ? (
            <View className="error-inline">
              <Text className="error-inline__message">最近记录日历加载失败。</Text>
              <Text className="text-link" aria-role="button" onClick={() => void dayStatuses.refetch()}>
                重试
              </Text>
            </View>
          ) : (
            <View className="day-strip">
              {strip.map((status) => (
                <View key={status.date} className={`day-strip__cell${status.recorded ? ' day-strip__cell--on' : ''}`}>
                  <Text className="day-strip__day">{status.date.slice(8)}</Text>
                </View>
              ))}
            </View>
          )}
        </View>

        {journals.isLoading && journals.data === undefined ? (
          <View className="history-skeleton">
            <Skeleton height={20} width="30%" />
            <Skeleton height={64} />
            <Skeleton height={64} />
            <Skeleton height={20} width="30%" />
            <Skeleton height={64} />
          </View>
        ) : journals.isError ? (
          <View className="error-block">
            <Text className="error-block__message">记录加载失败，请稍后重试。</Text>
            <Text className="text-link" aria-role="button" onClick={() => void journals.refetch()}>
              重试
            </Text>
          </View>
        ) : groups.length === 0 ? (
          <View className="empty-note">最近 {days} 天还没有记录。写下第一条吧。</View>
        ) : (
          groups.map((group) => (
            <View className="journal-group" key={group.date}>
              <Text className="journal-group__title">{group.label}</Text>
              {group.journals.map((journal) => (
                <View
                  key={journal.id}
                  className="journal-row"
                  aria-role="button"
                  onClick={() => Taro.navigateTo({ url: `/pages/record-detail/index?id=${journal.id}` })}
                >
                  <Text className="journal-row__time">{timeLabel(journal.createdAt)}</Text>
                  <View className="journal-row__copy">
                    <Text className="journal-row__title">{deriveJournalTitle(journal.content)}</Text>
                    {journalPreview(journal.content) !== '' && (
                      <Text className="journal-row__preview">{journalPreview(journal.content)}</Text>
                    )}
                    {!journal.aiAllowed && <Text className="journal-row__flag">AI 已关闭</Text>}
                  </View>
                </View>
              ))}
            </View>
          ))
        )}
      </View>
    </View>
  );
}
