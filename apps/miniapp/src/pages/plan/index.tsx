import { useState } from 'react';
import Taro, { useDidShow } from '@tarojs/taro';
import { Text, View } from '@tarojs/components';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import type { FamilyTask } from '@family-os/types';
import { api, ApiException } from '../../lib/api-client';
import { formatChineseDate, todayIso } from '../../lib/date';
import { mergeTaskGroups, taskRowCaption } from '../../lib/tasks';
import { useRequireSession } from '../../hooks/useAuth';
import { SafeTop } from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import FeedbackSheet, { type FeedbackAction } from '../../components/FeedbackSheet';
import './index.scss';

type PendingAction = { task: FamilyTask };

export default function PlanPage() {
  useRequireSession();
  const today = todayIso();
  const queryClient = useQueryClient();

  // AUTH 白名单：today 与 overdue 必须是两次独立请求（FLOW-08）。
  const todayTasks = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'today'],
    queryFn: () => api.get<FamilyTask[]>('/tasks?scope=today'),
  });
  const overdueTasks = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'overdue'],
    queryFn: () => api.get<FamilyTask[]>('/tasks?scope=overdue'),
  });

  useDidShow(() => {
    void todayTasks.refetch();
    void overdueTasks.refetch();
  });

  const [pendingAction, setPendingAction] = useState<PendingAction | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [busyTaskId, setBusyTaskId] = useState<number | null>(null);

  const groups = mergeTaskGroups(todayTasks.data ?? [], overdueTasks.data ?? []);
  const overduePending = groups.pending.filter(
    (task) => task.dueDate !== null && task.dueDate < today,
  );
  const todayPending = groups.pending.filter(
    (task) => task.dueDate === null || task.dueDate >= today,
  );

  // FLOW-08 + CEND-UI-011：完成与跳过共用同一份反馈输入，动作在
  // sheet 内决定；列表行不再常驻「跳过」。
  async function submitFeedback(
    feedback: { feedbackScore: number; feedbackNote: string | null },
    action: FeedbackAction,
  ) {
    if (pendingAction === null || submitting) {
      return;
    }
    setSubmitting(true);
    setBusyTaskId(pendingAction.task.id);
    try {
      await api.post<FamilyTask>(`/tasks/${pendingAction.task.id}/${action}`, feedback);
      setPendingAction(null);
      await Taro.showToast({
        title: action === 'complete' ? '已完成' : '已跳过',
        icon: 'none',
      });
      await queryClient.invalidateQueries({ queryKey: ['tasks'] });
    } catch (exception) {
      if (!(exception instanceof ApiException && exception.status === 401)) {
        await Taro.showToast({
          title: exception instanceof ApiException ? exception.message : '操作失败，请重试',
          icon: 'none',
        });
      }
    } finally {
      setSubmitting(false);
      setBusyTaskId(null);
    }
  }

  function renderRow(task: FamilyTask) {
    const busy = busyTaskId === task.id;
    return (
      <View key={task.id} className="task-row-lite">
        <Text
          className={`check-control${busy ? ' check-control--disabled' : ''}`}
          aria-role="button"
          aria-label={`完成任务：${task.title}`}
          aria-disabled={busy}
          onClick={() => {
            if (busy) {
              return;
            }
            setPendingAction({ task });
          }}
        >
          ○
        </Text>
        <View className="task-row__copy">
          <Text className="task-row__title">{task.title}</Text>
          <Text className="task-row__small">{taskRowCaption(task, today)}</Text>
        </View>
      </View>
    );
  }

  return (
    <View className="screen screen--tab">
      <SafeTop />
      <View className="page-pad">
        <View className="page-head">
          <Text className="page-head__eyeline">{formatChineseDate(today)}</Text>
          <Text className="page-title">今天</Text>
          <Text className="page-lead">只保留今天需要执行的事项。</Text>
        </View>

        <View className="plan-section">
          <Text className="section-title">逾期{overdueTasks.isSuccess ? ` · ${overduePending.length}` : ''}</Text>
          {overdueTasks.isLoading && overdueTasks.data === undefined ? (
            <View className="plan-skeleton">
              <Skeleton height={48} />
              <Skeleton height={48} />
            </View>
          ) : overdueTasks.isError ? (
            <View className="error-block">
              <Text className="error-block__message">逾期任务加载失败。</Text>
              <Text className="text-link" aria-role="button" onClick={() => void overdueTasks.refetch()}>
                重试
              </Text>
            </View>
          ) : overduePending.length === 0 ? (
            <View className="empty-note">没有逾期任务。</View>
          ) : (
            overduePending.map(renderRow)
          )}
        </View>

        <View className="plan-section">
          <Text className="section-title">今天{todayTasks.isSuccess ? ` · ${todayPending.length} 项待执行` : ''}</Text>
          {todayTasks.isLoading && todayTasks.data === undefined ? (
            <View className="plan-skeleton">
              <Skeleton height={48} />
              <Skeleton height={48} />
              <Skeleton height={48} />
            </View>
          ) : todayTasks.isError ? (
            <View className="error-block">
              <Text className="error-block__message">今日任务加载失败。</Text>
              <Text className="text-link" aria-role="button" onClick={() => void todayTasks.refetch()}>
                重试
              </Text>
            </View>
          ) : todayPending.length === 0 ? (
            <View className="empty-note">
              今天没有待执行任务。
              <Text className="text-link" aria-role="button" onClick={() => Taro.navigateTo({ url: '/pages/daily-review/index' })}>
                查看今日回顾
              </Text>
            </View>
          ) : (
            <View className="task-list">{todayPending.map(renderRow)}</View>
          )}
        </View>
      </View>

      {pendingAction !== null && (
        <FeedbackSheet
          title="这项行动完成得如何？"
          taskTitle={pendingAction.task.title}
          primaryLabel="完成任务"
          secondaryLabel="跳过任务"
          submitting={submitting}
          onSubmit={submitFeedback}
          onCancel={() => setPendingAction(null)}
        />
      )}
    </View>
  );
}
