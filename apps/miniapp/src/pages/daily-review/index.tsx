import { useState } from 'react';
import Taro, { useRouter } from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import type { SummaryResult, SummaryView, TaskDraft } from '@family-os/types';
import { api, ApiException } from '../../lib/api-client';
import { todayIso } from '../../lib/date';
import { useRequireSession } from '../../hooks/useAuth';
import { CloudPermission, useCloudPermission } from '../../components/CloudPermission';
import NavBar from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import './index.scss';

export default function DailyReviewPage() {
  useRequireSession();
  const router = useRouter();
  const date = /^\d{4}-\d{2}-\d{2}$/.test(router.params.date ?? '') ? (router.params.date as string) : todayIso();
  const queryClient = useQueryClient();

  const view = useQuery<SummaryView>({
    queryKey: ['summary', date],
    queryFn: () => api.get<SummaryView>(`/summaries?date=${date}`),
  });

  const aiStatus = useCloudPermission();
  const canGenerate = aiStatus.isSuccess && !aiStatus.isFetching && aiStatus.data.cloudAllowed === true;
  const today = date === todayIso();
  const title = today ? '今日回顾' : '当天回顾';
  const [generating, setGenerating] = useState(false);
  const [generateError, setGenerateError] = useState('');
  const [confirming, setConfirming] = useState(false);
  const [confirmError, setConfirmError] = useState('');

  async function generate() {
    if (generating || !canGenerate) {
      return;
    }
    setGenerating(true);
    setGenerateError('');
    try {
      await api.post<SummaryResult>('/summaries', { journalDate: date });
      await queryClient.invalidateQueries({ queryKey: ['summary', date] });
    } catch (exception) {
      if (!(exception instanceof ApiException && exception.status === 401)) {
        setGenerateError(
          exception instanceof ApiException
            ? exception.message
            : '生成未完成，请刷新回顾后重试。',
        );
      }
    } finally {
      setGenerating(false);
    }
  }

  /** 确认行动：先草稿（from-suggestion），再由用户确认建任务（FLOW-07）。 */
  async function confirmAction() {
    const suggestion = view.data?.suggestion;
    if (!suggestion || suggestion.status !== 'pending' || view.data?.sourceTaskStatus || confirming) {
      return;
    }
    setConfirming(true);
    setConfirmError('');
    try {
      const draft = await api.post<TaskDraft>(`/task-drafts/from-suggestion/${suggestion.id}`);
      await api.post('/tasks', {
        title: draft.title,
        description: draft.description,
        assignedMemberId: draft.assignedMemberId,
        dueDate: draft.dueDate,
        dueTime: draft.dueTime,
        sourceType: draft.sourceType,
        sourceId: draft.sourceId,
        sensitivityLevel: draft.sensitivityLevel,
      });
      await queryClient.invalidateQueries({ queryKey: ['summary', date] });
      await queryClient.invalidateQueries({ queryKey: ['tasks'] });
      await Taro.showToast({ title: '已加入计划', icon: 'success' });
    } catch (exception) {
      if (!(exception instanceof ApiException && exception.status === 401)) {
        setConfirmError(
          exception instanceof ApiException ? exception.message : '确认失败，请重试。',
        );
      }
    } finally {
      setConfirming(false);
    }
  }

  const summary = view.data?.summary ?? null;
  const meta = view.data?.meta ?? null;
  const suggestion = view.data?.suggestion ?? null;
  const taskStatus = view.data?.sourceTaskStatus;
  const actionStatus = taskStatus ?? suggestion?.status;
  const actionLabel = actionStatus === 'done' ? '已完成'
    : actionStatus === 'skipped' ? '已跳过'
    : actionStatus === 'archived' ? '已归档'
    : taskStatus === 'pending' ? '已加入计划' : '暂无行动建议';
  const pendingCandidates = (view.data?.candidates ?? []).filter((candidate) => candidate.status === 'pending');

  return (
    <View className="screen">
      <NavBar title={title} />
      <View className="page-pad">
        <View className="page-head">
          <Text className="page-head__eyeline">基于 {date} 的家庭记录</Text>
          <Text className="page-title">{title}</Text>
        </View>
        <CloudPermission query={aiStatus} />

        {view.isLoading && view.data === undefined ? (
          <View className="review-skeleton">
            <Skeleton height={80} />
            <Skeleton height={80} />
            <Skeleton height={120} />
          </View>
        ) : view.isError ? (
          <View className="error-block">
            <Text className="error-block__message">回顾加载失败，请稍后重试。</Text>
            <Text className="text-link" aria-role="button" onClick={() => void view.refetch()}>
              重试
            </Text>
          </View>
        ) : summary === null ? (
          <View className="review-generate">
            {generating ? (
              <View className="review-generate__pending">
                <Text className="review-generate__title">生成中…</Text>
                <Text className="review-generate__copy">
                  正在阅读当天的记录并整理回顾，通常需要 10 至 30 秒。
                </Text>
              </View>
            ) : (
              <>
                <Text className="review-generate__copy">{today ? '今天' : '当天'}还没有生成回顾。</Text>
                {generateError !== '' && <Text className="review-generate__error">{generateError}</Text>}
                <Text
                  className={`button button--primary button--wide${canGenerate ? '' : ' button--disabled'}`}
                  aria-role="button"
                  aria-disabled={!canGenerate || generating}
                  onClick={generate}
                >
                  生成{title}
                </Text>
              </>
            )}
          </View>
        ) : (
          <>
            <View className="reflection">
              <Text className="reading-copy__p">{summary.summary}</Text>
              {(summary.attentionPoints ?? []).length > 0 && (
                <Text className="reflection__note">{(summary.attentionPoints ?? []).join('；')}</Text>
              )}
            </View>

            {view.data?.stale && <Text className="empty-note">记录已更新，以下行动来自旧版回顾，请核对后再确认。</Text>}
            {suggestion !== null && suggestion.status === 'pending' && !taskStatus ? (
              <View className="action-draft">
                <Text className="label">{suggestion.forDate} 行动（待确认）</Text>
                <Text className="action-draft__title">{suggestion.title}</Text>
                {suggestion.suggestedWords !== null && suggestion.suggestedWords !== '' && (
                  <Text className="action-draft__copy">{suggestion.suggestedWords}</Text>
                )}
                <Text
                  className={`button button--primary button--wide${confirming ? ' button--disabled' : ''}`}
                  aria-role="button"
                  aria-label={suggestion.suggestedWords !== null && suggestion.suggestedWords !== ''
                    ? `确认行动：${suggestion.title}`
                    : undefined}
                  aria-disabled={confirming}
                  onClick={confirmAction}
                >
                  {confirming ? '确认中' : '确认行动'}
                </Text>
                {confirmError !== '' && <Text className="review-generate__error">{confirmError}</Text>}
              </View>
            ) : (
              <View className="summary-row">
                <Text>{suggestion?.title ?? '家庭行动'}</Text>
                <Text className="summary-row__value">{actionLabel}</Text>
              </View>
            )}

            <View
              className="summary-row"
              aria-role="button"
              onClick={() => Taro.navigateTo({ url: '/pages/memory/index' })}
            >
              <Text>{pendingCandidates.length > 0 ? `${pendingCandidates.length} 条记忆候选` : '记忆候选'}</Text>
              <Text className="summary-row__value">查看 ›</Text>
            </View>

            {meta !== null && (
              <Text className="ai-footnote">
                生成来源：{meta.modelProvider === 'deepseek' ? 'DeepSeek' : meta.modelProvider} · {meta.modelName}
              </Text>
            )}
          </>
        )}
      </View>
    </View>
  );
}
