import Taro from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useQuery } from '@tanstack/react-query';
import type { DailyJournal } from '@family-os/types';
import { api } from '../../lib/api-client';
import { todayIso } from '../../lib/date';
import { deriveJournalTitle, groupJournalsByDay, journalPreview } from '../../lib/journal';
import { timeLabel } from '../../lib/date';
import { useRequireSession } from '../../hooks/useAuth';
import NavBar from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import './index.scss';

const DAYS = 30;

export default function RecordHistoryPage() {
  useRequireSession();
  const today = todayIso();

  const journals = useQuery<DailyJournal[]>({
    queryKey: ['journals', 'recent', DAYS],
    queryFn: () => api.get<DailyJournal[]>(`/journals?days=${DAYS}`),
  });

  const groups = groupJournalsByDay(journals.data ?? [], today);

  return (
    <View className="screen">
      <NavBar title="记录历史" />
      <View className="page-pad">
        <View className="page-head">
          <Text className="page-title">记录</Text>
          <Text className="page-lead">按日回看家庭里真实发生的事。</Text>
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
            <Text className="text-link" onClick={() => void journals.refetch()}>
              重试
            </Text>
          </View>
        ) : groups.length === 0 ? (
          <View className="empty-note">最近 {DAYS} 天还没有记录。写下第一条吧。</View>
        ) : (
          groups.map((group) => (
            <View className="journal-group" key={group.date}>
              <Text className="journal-group__title">{group.label}</Text>
              {group.journals.map((journal) => (
                <View
                  key={journal.id}
                  className="journal-row"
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
