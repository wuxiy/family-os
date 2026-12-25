'use client';

import type {
  ActionDraft,
  AiSettings,
  ChildHomeInsight,
  AiSuggestion,
  DailyJournal,
  Family,
  FamilyList,
  FamilyListRequest,
  FamilyMember,
  FamilyTask,
  FamilyTrip,
  FeedbackRequest,
  JournalDayStatus,
  MemoryCandidate,
  TaskFeedbackRequest,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ArrowUpRight, CalendarDays, ChevronDown, ClipboardList, Sprout } from 'lucide-react';
import Link from 'next/link';
import type { ReactNode } from 'react';
import { useId, useState } from 'react';
import { toast } from 'sonner';
import { HomePlanPanel } from '@/components/home/HomePlanPanel';
import { TomorrowActionCard } from '@/components/home/TomorrowActionCard';
import { AiInbox } from '@/components/tasks/AiInbox';
import { QueryState } from '@/components/ui/query-state';
import { TaskCard } from '@/components/tasks/TaskCard';
import { createActionDraft } from '@/lib/action-drafts';
import { ApiException, api } from '@/lib/api-client';
import { getChildHomeInsight } from '@/lib/child-api';
import { todayIsoInZone } from '@/lib/date';
import { createFamilyList, listFamilyLists } from '@/lib/family-lists';
import { listFamilyTrips } from '@/lib/family-trips';
import { summarizeDueLists, summarizeTrips } from '@/lib/home-plan';
import { moodLabel } from '@/lib/journal-copy';
import { completeTask, createTask, listTasks, skipTask } from '@/lib/tasks';

export default function HomePage() {
  const queryClient = useQueryClient();
  const [inboxDraft, setInboxDraft] = useState<ActionDraft | null>(null);
  const suggestionQueryKey = ['suggestion', 'family-local-date'];
  const { data: suggestion, isLoading, error: suggestionError, refetch: refetchSuggestion } = useQuery<AiSuggestion | null>({
    queryKey: suggestionQueryKey,
    queryFn: async () => (await api.get<AiSuggestion | null | undefined>('/suggestions')) ?? null,
  });
  const suggestionId = suggestion?.id ?? null;
  const { data: members = [] } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const {
    data: todayTasks = [],
    isLoading: isLoadingTodayTasks,
    error: todayTasksError,
    refetch: refetchTodayTasks,
  } = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'today'],
    queryFn: () => listTasks({ scope: 'today' }),
  });
  const {
    data: overdueTasks = [],
    error: overdueTasksError,
    refetch: refetchOverdueTasks,
  } = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'overdue'],
    queryFn: () => listTasks({ scope: 'overdue' }),
  });
  const { data: childInsight = null } = useQuery<ChildHomeInsight | null>({
    queryKey: ['childInsight'],
    queryFn: () => getChildHomeInsight(),
  });
  const { data: sourceTasks = [] } = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'home-source', suggestionId],
    queryFn: () => listTasks(),
    enabled: suggestionId !== null,
  });
  const sourceTask =
    suggestionId === null
      ? null
      : sourceTasks.find((task) => task.sourceType === 'ai_suggestion' && task.sourceId === suggestionId) ?? null;
  const {
    data: recentJournals = [],
    isLoading: isLoadingRecentJournals,
    error: recentJournalsError,
    refetch: refetchRecentJournals,
  } = useQuery<DailyJournal[]>({
    queryKey: ['journals', 'recent-home', 7],
    queryFn: () => api.get<DailyJournal[]>('/journals?days=7'),
  });
  const {
    data: candidates = [],
    isLoading: isLoadingCandidates,
    error: candidatesError,
    refetch: refetchCandidates,
  } = useQuery<MemoryCandidate[]>({
    queryKey: ['memory-candidates', 'pending'],
    queryFn: () => api.get<MemoryCandidate[]>('/memory-candidates?status=pending'),
  });
  const {
    data: recentDays = [],
    isLoading: isLoadingRecentDays,
    error: recentDaysError,
    refetch: refetchRecentDays,
  } = useQuery<JournalDayStatus[]>({
    queryKey: ['journal-days', 7],
    queryFn: () => api.get<JournalDayStatus[]>('/journals/recent-days?days=7'),
  });
  const {
    data: aiSettings,
    isLoading: isLoadingAiSettings,
    isError: isErrorAiSettings,
    refetch: retryAiSettings,
  } = useQuery<AiSettings>({
    queryKey: ['ai-settings'],
    queryFn: () => api.get<AiSettings>('/ai/settings'),
  });
  const { data: family } = useQuery<Family>({
    queryKey: ['family'],
    queryFn: () => api.get<Family>('/families/me'),
  });
  const activeListsQuery = useQuery<FamilyList[]>({
    queryKey: ['family-lists', 'active'],
    queryFn: () => listFamilyLists('active'),
  });
  const activeTripsQuery = useQuery<FamilyTrip[]>({
    queryKey: ['family-trips', 'active'],
    queryFn: () => listFamilyTrips('active'),
  });
  const planToday = todayIsoInZone(family?.timezone);
  const dueListSummary = activeListsQuery.data ? summarizeDueLists(activeListsQuery.data, planToday) : null;
  const tripBriefs = activeTripsQuery.data ? summarizeTrips(activeTripsQuery.data, planToday) : [];
  const feedback = useMutation({
    mutationFn: ({ suggestion, request }: { suggestion: AiSuggestion; request: FeedbackRequest }) =>
      api.patch<AiSuggestion>(`/suggestions/${suggestion.id}`, request),
    onMutate: async ({ suggestion, request }) => {
      await queryClient.cancelQueries({ queryKey: suggestionQueryKey });
      const previousSuggestion = queryClient.getQueryData<AiSuggestion | null>(suggestionQueryKey);
      queryClient.setQueryData<AiSuggestion | null>(suggestionQueryKey, () => ({
        ...suggestion,
        status: request.status ?? suggestion.status,
        feedbackScore: request.feedbackScore ?? suggestion.feedbackScore,
        feedbackNote: request.feedbackNote?.trim() || null,
      }));
      return { previousSuggestion };
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(suggestionQueryKey, updated);
      queryClient.invalidateQueries({ queryKey: suggestionQueryKey });
      toast.success('反馈已保存');
    },
    onError: (error, _payload, context) => {
      queryClient.setQueryData(suggestionQueryKey, context?.previousSuggestion ?? null);
      toast.error(error instanceof ApiException ? error.error.message : '反馈保存失败');
    },
  });
  const inboxDraftMutation = useMutation({
    mutationFn: ({ input, preferredType }: { input: string; preferredType?: 'task' | 'list' }) =>
      createActionDraft({ input, preferredType }),
    onSuccess: (draft) => setInboxDraft(draft),
  });
  const createTaskMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      setInboxDraft(null);
      toast.success('任务已加入今日任务');
      invalidateHomeTaskQueries(queryClient);
    },
    onError: showTaskError('任务创建失败'),
  });
  const createListMutation = useMutation({
    mutationFn: (request: FamilyListRequest) => createFamilyList(request),
    onSuccess: () => {
      setInboxDraft(null);
      toast.success('清单已加入家庭计划');
      queryClient.invalidateQueries({ queryKey: ['family-lists'] });
    },
    onError: showTaskError('清单创建失败'),
  });
  const completeMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskFeedbackRequest }) =>
      completeTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已完成');
      invalidateHomeTaskQueries(queryClient);
    },
    onError: showTaskError('任务完成失败'),
  });
  const skipMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskFeedbackRequest }) => skipTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已跳过');
      invalidateHomeTaskQueries(queryClient);
    },
    onError: showTaskError('任务跳过失败'),
  });
  const taskActionDisabled = completeMutation.isPending || skipMutation.isPending;
  const inboxErrorMessage = inboxDraftMutation.error
    ? taskErrorMessage(inboxDraftMutation.error, '家庭事务草稿生成失败')
    : null;

  return (
    <div className="page-stack home-page">
      <header className="page-header home-header">
        <div>
          <h1 className="page-title">今日家庭</h1>
          <p className="muted">每天只抓一件真正值得做的事。</p>
        </div>
        <Link href="/journal" className="button button-primary button-with-orbit">
          <span>记录今天</span>
          <span className="button-orbit" aria-hidden="true"><ArrowUpRight size={18} /></span>
        </Link>
      </header>

      <div className="grid-two home-layout">
        <div className="page-stack home-flow">
          <div className="surface-frame home-focus-frame">
            {suggestion ? (
              <TomorrowActionCard
                suggestion={suggestion}
                today={planToday}
                sourceTask={sourceTask}
                onFeedbackSave={(currentSuggestion, request) =>
                  feedback.mutateAsync({ suggestion: currentSuggestion, request })
                }
              />
            ) : (
              <section className="panel action-panel action-empty">
                <QueryState
                  isLoading={isLoading}
                  error={suggestionError}
                  errorTitle="今日建议加载失败"
                  onRetry={() => refetchSuggestion()}
                  empty={null}
                >
                  <h2 className="action-title">从今天的一条<br className="home-title-break" />记录开始</h2>
                  <p className="muted">写下家里发生的事，再到 AI 总结里找到明天值得做的一件事。</p>
                  <Link href="/journal" className="text-link">写下今天 <span className="link-orbit" aria-hidden="true"><ArrowUpRight size={17} /></span></Link>
                </QueryState>
              </section>
            )}
          </div>
          <AiInbox
            draft={inboxDraft}
            members={members}
            providerLabel={formatProvider(aiSettings?.provider)}
            cloudAllowed={isErrorAiSettings ? undefined : aiSettings?.cloudAllowed}
            errorMessage={inboxErrorMessage}
            isDrafting={inboxDraftMutation.isPending}
            isCreating={createTaskMutation.isPending || createListMutation.isPending}
            onCancelDraft={() => setInboxDraft(null)}
            onConfirmList={(request) => createListMutation.mutateAsync(request)}
            onConfirmDraft={(request) => createTaskMutation.mutateAsync(request)}
            onDraft={(input, preferredType) => inboxDraftMutation.mutateAsync({ input, preferredType })}
          />
          <div className="home-support-grid">
            <HomeTaskPanel
              tasks={todayTasks}
              overdueCount={overdueTasks.length}
              members={members}
              isLoading={isLoadingTodayTasks}
              error={todayTasksError}
              overdueError={overdueTasksError}
              disabled={taskActionDisabled}
              onComplete={(task, request) => completeMutation.mutateAsync({ task, request })}
              onSkip={(task, request) => skipMutation.mutateAsync({ task, request })}
              onRetry={() => refetchTodayTasks()}
              onRetryOverdue={() => refetchOverdueTasks()}
            />
            <HomeChildPanel insight={childInsight} />
          </div>
          <HomePlanPanel
            due={dueListSummary}
            trips={tripBriefs}
            listsError={activeListsQuery.error}
            tripsError={activeTripsQuery.error}
            onRetryLists={() => activeListsQuery.refetch()}
            onRetryTrips={() => activeTripsQuery.refetch()}
          />
          <MobileFold summary="最近记录">
            <h2 className="panel-title">最近记录</h2>
            <QueryState
              isLoading={isLoadingRecentJournals}
              error={recentJournalsError}
              isEmpty={recentJournals.length === 0}
              empty={<p className="muted">过去 7 天还没有记录。</p>}
              errorTitle="最近记录加载失败"
              onRetry={() => refetchRecentJournals()}
            >
              {recentJournals[0] ? (
                <div className="page-stack">
                  <div>
                    <time className="muted" dateTime={recentJournals[0].journalDate}>{recentJournals[0].journalDate}</time>
                    <p>{recentJournals[0].content}</p>
                  </div>
                  <div className="chip-row">
                    {(recentJournals[0].tags ?? []).map((tag) => (
                      <span key={tag} className="chip">
                        {tag}
                      </span>
                    ))}
                    {recentJournals[0].mood ? <span className="chip">{moodLabel(recentJournals[0].mood)}</span> : null}
                  </div>
                </div>
              ) : null}
            </QueryState>
          </MobileFold>
          <MobileFold summary="过去 7 天状态">
            <h2 className="panel-title">过去 7 天状态</h2>
            <div className="chip-row" aria-label="记录状态示意">
              <QueryState
                isLoading={isLoadingRecentDays}
                error={recentDaysError}
                empty={null}
                errorTitle="记录状态读取失败"
                onRetry={() => refetchRecentDays()}
              >
                {recentDays.map((day) => (
                  <span key={day.date} className={`chip ${day.recorded ? 'selected' : ''}`}>
                    <CalendarDays size={14} />
                    {formatShortDate(day.date)}
                    {day.recorded ? `${day.journalCount} 条` : '待补'}
                  </span>
                ))}
              </QueryState>
            </div>
          </MobileFold>
        </div>

        <aside className="page-stack home-rail" aria-label="记忆与 AI 状态">
          <MobileFold summary={isLoadingCandidates || candidatesError ? '待确认记忆候选' : `待确认记忆候选 · ${candidates.length}`}>
            <QueryState
              isLoading={isLoadingCandidates}
              error={candidatesError}
              empty={null}
              errorTitle="记忆候选加载失败"
              onRetry={() => refetchCandidates()}
            >
              <Link href="/memory" className="fold-action-link" aria-label="查看记忆候选">
                <span className="section-label">待确认记忆候选</span>
                <div className="home-memory-total"><span className="memory-count">{candidates.length.toString().padStart(2, '0')}</span><span className="home-count-unit">条待确认</span></div>
                <p className="muted">人工确认后才会进入长期家庭记忆。</p>
                <span className="text-link">去整理 <span className="link-orbit" aria-hidden="true"><ArrowUpRight size={17} /></span></span>
              </Link>
            </QueryState>
          </MobileFold>
          <MobileFold summary={isErrorAiSettings ? '云端 AI 许可未知' : !aiSettings ? '正在读取云端 AI 许可…'
            : `${formatProvider(aiSettings.provider)} · 云端 AI ${aiSettings.cloudAllowed ? '已开启' : '已关闭'}`}>
            <h2 className="panel-title">云端 AI：{formatProvider(aiSettings?.provider)}</h2>
            {isLoadingAiSettings ? (
              <p className="muted">权限读取中</p>
            ) : isErrorAiSettings ? (
              <div className="chip-row">
                <button className="button button-secondary" type="button" onClick={() => void retryAiSettings()}>许可未知，重试读取</button>
              </div>
            ) : aiSettings ? (
              <p className="muted">
                {`${aiSettings.modelName} · ${aiSettings.cloudAllowed ? '云模型已允许' : '云模型已禁用'}`}
              </p>
            ) : null}
            {aiSettings && !isErrorAiSettings ? (
              <div className="chip-row">
                <span className={`chip ${aiSettings.apiKeyConfigured ? 'selected' : 'warning'}`}>
                  {aiSettings.apiKeyConfigured ? 'API Key 已配置' : 'API Key 未配置'}
                </span>
                <span className={`chip ${aiSettings.fakeResponseEnabled ? 'warning' : 'selected'}`}>
                  {aiSettings.fakeResponseEnabled ? 'Fake AI 开启' : '真实模型'}
                </span>
              </div>
            ) : null}
          </MobileFold>
        </aside>
      </div>
    </div>
  );
}

function HomeChildPanel({ insight }: { insight: ChildHomeInsight | null }) {
  return (
    <section className="panel child-home-panel">
      <div className="page-header">
        <div>
          <h2 className="panel-title">小小少年：{insight?.topic?.title ?? '规则建立'}</h2>
        </div>
        <Sprout size={19} />
      </div>
      <p>{insight?.prompt ?? '记录一次孩子规则事件，晚上再复盘。'}</p>
      {insight?.currentExperiment ? (
        <p className="muted">当前实验：{insight.currentExperiment.title}</p>
      ) : null}
      {insight?.latestReview ? (
        <p className="muted">最近 {insight.recentEntryCount} 条相关记录 · 最新行动：{insight.latestReview.tomorrowActionTitle}</p>
      ) : (
        <p className="muted">先聚焦一个规则主题，不做泛育儿问答。</p>
      )}
      {insight?.weeklyReviewDue ? (
          <Link href="/child" className="child-home-weekly-link">
          本周规则复盘待完成：收束有效做法和下周一个行动。{insight.weeklyReviewDueCount > 1 ? `另有 ${insight.weeklyReviewDueCount - 1} 个主题待复盘。` : ''}
          </Link>
      ) : null}
      <div className="button-row">
        <Link href="/child" className="button button-soft">
          去复盘
        </Link>
      </div>
    </section>
  );
}

function formatShortDate(value: string) {
  const [, month, day] = value.split('-');
  return `${month}/${day}`;
}

function formatProvider(value: string | undefined) {
  if (!value) {
    return 'DeepSeek';
  }
  return value === 'deepseek' ? 'DeepSeek' : value;
}

function HomeTaskPanel({
  tasks,
  overdueCount,
  members,
  isLoading,
  error,
  overdueError,
  disabled,
  onComplete,
  onSkip,
  onRetry,
  onRetryOverdue,
}: {
  tasks: FamilyTask[];
  overdueCount: number;
  members: FamilyMember[];
  isLoading: boolean;
  error?: unknown;
  overdueError?: unknown;
  disabled?: boolean;
  onComplete: (task: FamilyTask, request: TaskFeedbackRequest) => Promise<unknown>;
  onSkip: (task: FamilyTask, request: TaskFeedbackRequest) => Promise<unknown>;
  onRetry?: () => void;
  onRetryOverdue?: () => void;
}) {
  const visibleTasks = tasks.slice(0, 5);

  return (
    <section className="panel task-section">
      <div className="page-header">
        <div>
          <span className="section-label">今日任务</span>
          <p className="muted">今天需要真正跟进的家庭行动。</p>
        </div>
        <Link className="button button-secondary" href="/tasks">
          查看全部
        </Link>
      </div>
      {overdueError ? (
        <div className="notice">
          <AlertTriangle size={17} />
          <span>逾期任务读取失败。</span>
          <button className="button button-secondary" type="button" onClick={onRetryOverdue}>
            重试
          </button>
        </div>
      ) : overdueCount > 0 ? (
        <div className="notice">
          <AlertTriangle size={17} />
          <span>{overdueCount} 个逾期任务待处理。</span>
          <Link className="button button-secondary" href="/tasks">
            查看
          </Link>
        </div>
      ) : null}
      <div className="task-list">
        <QueryState
          isLoading={isLoading}
          error={error}
          isEmpty={visibleTasks.length === 0}
          empty={
            <>
              <ClipboardList size={20} />
              <span>今天还没有任务。可以从 AI 建议转入，或交代一件家里的事。</span>
            </>
          }
          errorTitle="今日任务加载失败"
          onRetry={onRetry}
        >
          {visibleTasks.map((task) => (
            <TaskCard
              key={task.id}
              task={task}
              members={members}
              disabled={disabled}
              showManagementActions={false}
              onComplete={onComplete}
              onSkip={onSkip}
            />
          ))}
        </QueryState>
      </div>
    </section>
  );
}

function showTaskError(fallback: string) {
  return (error: unknown) => {
    toast.error(taskErrorMessage(error, fallback));
  };
}

function taskErrorMessage(error: unknown, fallback: string) {
  return error instanceof ApiException ? error.error.message : fallback;
}

function invalidateHomeTaskQueries(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['tasks'] });
  queryClient.invalidateQueries({ queryKey: ['suggestion'] });
  queryClient.invalidateQueries({ queryKey: ['summary'] });
}

function MobileFold({ summary, children }: { summary: ReactNode; children: ReactNode }) {
  const id = useId();
  const [expanded, setExpanded] = useState(false);

  return (
    <section className={`panel mobile-fold ${expanded ? 'is-open' : ''}`}>
      <button type="button" className="mobile-fold-summary" aria-expanded={expanded} aria-controls={id} onClick={() => setExpanded((value) => !value)}>
        <span>{summary}</span>
        <ChevronDown size={16} />
      </button>
      <div id={id} className="mobile-fold-content">{children}</div>
    </section>
  );
}
