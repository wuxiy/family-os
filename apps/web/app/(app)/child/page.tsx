'use client';

import type {
  ChildEntryDraft,
  ChildGrowthEntry,
  ChildGrowthTopic,
  ChildHomeInsight,
  ChildRuleExperiment,
  ChildRuleExperimentRequest,
  ChildRulePlaybook,
  ChildRulePlaybookDraft,
  ChildRulePlaybookRequest,
  ChildRuleReview,
  ChildEveningReviewDraft,
  ChildWeeklyRuleReview,
  ChildWeeklyRuleReviewDraft,
  ChildWeeklyRuleReviewRequest,
  ChildTopicFacts,
  ChildTopicRequest,
  Family,
  FamilyMemory,
  FamilyMember,
  MemoryCandidate,
  TaskDraft,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Archive,
  BookOpen,
  Box,
  CalendarDays,
  CheckCircle2,
  ChevronDown,
  Flag,
  HeartHandshake,
  Lightbulb,
  ListChecks,
  Monitor,
  Moon,
  PauseCircle,
  Plus,
  RefreshCw,
  Send,
  Sparkles,
  Star,
  Target,
  Utensils,
  XCircle,
} from 'lucide-react';
import Link from 'next/link';
import { CloudPermission, useCloudPermission } from '@/components/ui/CloudPermission';
import type { ReactNode } from 'react';
import { useEffect, useMemo, useRef, useState } from 'react';
import { toast } from 'sonner';
import { ChildGrowthEntryForm } from '@/components/child/ChildGrowthEntryForm';
import { ChildDecisionSearchPanel } from '@/components/child/ChildDecisionSearchPanel';
import { EmotionRegulationSection } from '@/components/child/EmotionRegulationSection';
import { TaskDraftConfirmPanel } from '@/components/tasks/TaskDraftConfirmPanel';
import { taskStatusLabel } from '@/components/tasks/task-copy';
import { QueryState } from '@/components/ui/query-state';
import { ApiException, api } from '@/lib/api-client';
import {
  archiveChildTopic,
  archiveChildPlaybook,
  createChildEntry,
  createChildExperiment,
  createChildPlaybook,
  createChildReview,
  createChildTopic,
  createMemoryCandidatesFromChildReview,
  createMemoryCandidatesFromChildPlaybook,
  createMemoryCandidatesFromChildWeeklyReview,
  createChildWeeklyReview,
  draftChildEveningReview,
  draftChildWeeklyReview,
  draftChildPlaybookFromReview,
  draftTaskFromChildReview,
  draftTaskFromChildWeeklyReview,
  draftChildEntryFromText,
  getChildTopicFacts,
  getCurrentChildExperiment,
  getCurrentChildPlaybook,
  getChildHomeInsight,
  getLatestChildReview,
  listChildEntries,
  listChildWeeklyReviews,
  listChildTopics,
  pauseChildExperiment,
  completeChildExperiment,
  updateChildExperiment,
  updateChildPlaybook,
} from '@/lib/child-api';
import { formatAge, todayIsoInZone } from '@/lib/date';
import { createTask } from '@/lib/tasks';

const defaultTopicTitles = ['睡前规则', '玩具收纳', '吃饭规则', '屏幕时间'];

export default function ChildPage() {
  const queryClient = useQueryClient();
  const [activeTopicId, setActiveTopicId] = useState<number | null>(null);
  const [showEntryForm, setShowEntryForm] = useState(false);
  const [draft, setDraft] = useState<TaskDraft | null>(null);
  const [entryDraft, setEntryDraft] = useState<ChildEntryDraft | null>(null);
  const [playbookDraft, setPlaybookDraft] = useState<ChildRulePlaybookDraft | null>(null);
  const [eveningDraft, setEveningDraft] = useState<ChildEveningReviewDraft | null>(null);
  const [weeklyDraft, setWeeklyDraft] = useState<ChildWeeklyRuleReviewDraft | null>(null);
  const [weeklyWeekStart, setWeeklyWeekStart] = useState<string | null>(null);
  const [createdCandidates, setCreatedCandidates] = useState<MemoryCandidate[]>([]);
  const [mode, setMode] = useState<'rules' | 'regulation'>('rules');

  const { data: members = [], isSuccess: membersLoaded } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const childMember = members.find((member) => member.role === 'child') ?? null;
  const { data: family } = useQuery<Family>({
    queryKey: ['family'],
    queryFn: () => api.get<Family>('/families/me'),
  });
  const {
    data: topics = [],
    isLoading: topicsLoading,
    error: topicsError,
    refetch: refetchTopics,
  } = useQuery<ChildGrowthTopic[]>({
    queryKey: ['childTopics', 'active'],
    queryFn: () => listChildTopics('active'),
  });
  const activeTopic = useMemo(
    () => topics.find((topic) => topic.id === activeTopicId) ?? topics[0] ?? null,
    [topics, activeTopicId],
  );
  const selectedTopicId = activeTopic?.id ?? null;

  useEffect(() => {
    if (activeTopicId == null && topics[0]) {
      setActiveTopicId(topics[0].id);
    }
  }, [activeTopicId, topics]);

  const {
    data: entries = [],
    isLoading: entriesLoading,
    error: entriesError,
    refetch: refetchEntries,
  } = useQuery<ChildGrowthEntry[]>({
    queryKey: ['childEntries', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve([]) : listChildEntries({ topicId: selectedTopicId })),
  });
  const {
    data: review = null,
    isLoading: reviewLoading,
    error: reviewError,
    refetch: refetchReview,
  } = useQuery<ChildRuleReview | null>({
    queryKey: ['childReview', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getLatestChildReview(selectedTopicId)),
  });
  const { data: currentExperiment = null } = useQuery<ChildRuleExperiment | null>({
    queryKey: ['childExperiment', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getCurrentChildExperiment(selectedTopicId)),
  });
  const { data: currentPlaybook = null } = useQuery<ChildRulePlaybook | null>({
    queryKey: ['childPlaybook', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getCurrentChildPlaybook(selectedTopicId)),
  });
  const {
    data: facts = null,
    isLoading: factsLoading,
    error: factsError,
    refetch: refetchFacts,
  } = useQuery<ChildTopicFacts | null>({
    queryKey: ['childFacts', selectedTopicId, 7],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getChildTopicFacts(selectedTopicId, 7)),
  });
  const {
    data: weeklyReviews = [],
    isLoading: weeklyReviewsLoading,
    error: weeklyReviewsError,
    refetch: refetchWeeklyReviews,
  } = useQuery<ChildWeeklyRuleReview[]>({
    queryKey: ['childWeeklyReviews', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve([]) : listChildWeeklyReviews(selectedTopicId)),
  });
  const permission = useCloudPermission();
  const aiSettings = permission.settings;
  const cloudAllowed = aiSettings?.cloudAllowed === true;
  const entryTrigger = useRef<HTMLButtonElement>(null);
  const entryPanel = useRef<HTMLElement>(null);

  useEffect(() => {
    if (mode !== 'rules' || !showEntryForm || !entryPanel.current) return;
    entryPanel.current.scrollIntoView({ block: 'start' });
    entryPanel.current.querySelector('textarea')?.focus({ preventScroll: true });
  }, [showEntryForm, mode, entryDraft]);
  const { data: insight } = useQuery<ChildHomeInsight | null>({
    queryKey: ['childInsight'],
    queryFn: () => getChildHomeInsight(),
  });

  const createTopicMutation = useMutation({
    mutationFn: (request: ChildTopicRequest) => createChildTopic(request),
    onSuccess: (topic) => {
      toast.success('规则主题已创建');
      setActiveTopicId(topic.id);
      queryClient.invalidateQueries({ queryKey: ['childTopics'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则主题创建失败'),
  });
  const archiveTopicMutation = useMutation({
    mutationFn: (topic: ChildGrowthTopic) => archiveChildTopic(topic.id),
    onSuccess: () => {
      toast.success('规则主题已归档');
      setActiveTopicId(null);
      queryClient.invalidateQueries({ queryKey: ['childTopics'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则主题归档失败'),
  });
  const createEntryMutation = useMutation({
    mutationFn: createChildEntry,
    onSuccess: () => {
      toast.success('已保存到记录和小小少年');
      setShowEntryForm(false);
      setEntryDraft(null);
      queryClient.invalidateQueries({ queryKey: ['childEntries'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['journals'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
      queryClient.invalidateQueries({ queryKey: ['childPlaybook'] });
    },
    onError: showError('小小少年记录保存失败'),
  });
  const createExperimentMutation = useMutation({
    mutationFn: ({ topicId, request }: { topicId: number; request: ChildRuleExperimentRequest }) =>
      createChildExperiment(topicId, request),
    onSuccess: () => {
      toast.success('当前规则实验已创建');
      queryClient.invalidateQueries({ queryKey: ['childExperiment'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则实验创建失败'),
  });
  const pauseExperimentMutation = useMutation({
    mutationFn: (experiment: ChildRuleExperiment) => pauseChildExperiment(experiment.id),
    onSuccess: () => {
      toast.success('规则实验已暂停');
      queryClient.invalidateQueries({ queryKey: ['childExperiment'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则实验暂停失败'),
  });
  const completeExperimentMutation = useMutation({
    mutationFn: (experiment: ChildRuleExperiment) => completeChildExperiment(experiment.id),
    onSuccess: () => {
      toast.success('规则实验已完成');
      queryClient.invalidateQueries({ queryKey: ['childExperiment'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则实验完成失败'),
  });
  const updateExperimentMutation = useMutation({
    mutationFn: ({
      topicId,
      experimentId,
      request,
    }: {
      topicId: number;
      experimentId: number | null;
      request: ChildRuleExperimentRequest;
    }) => (experimentId == null ? createChildExperiment(topicId, request) : updateChildExperiment(experimentId, request)),
    onSuccess: () => {
      toast.success('规则实验已保存');
      queryClient.invalidateQueries({ queryKey: ['childExperiment'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则实验保存失败'),
  });
  const playbookDraftMutation = useMutation({
    mutationFn: (topicId: number) =>
      draftChildPlaybookFromReview(topicId, {
        reviewId: review?.id ?? null,
        experimentId: currentExperiment?.id ?? null,
        days: 7,
      }),
    onSuccess: (draftResult) => {
      setPlaybookDraft(draftResult);
      toast.success(draftResult.missingEvidence.length > 0 ? '剧本草稿已生成，请补充证据' : '规则剧本草稿已生成');
    },
    onError: showError('规则剧本草稿生成失败'),
  });
  const savePlaybookMutation = useMutation({
    mutationFn: ({
      topicId,
      playbookId,
      request,
    }: {
      topicId: number;
      playbookId: number | null;
      request: ChildRulePlaybookRequest;
    }) => (playbookId == null ? createChildPlaybook(topicId, request) : updateChildPlaybook(playbookId, request)),
    onSuccess: () => {
      toast.success('规则剧本已保存');
      setPlaybookDraft(null);
      setEveningDraft(null);
      queryClient.invalidateQueries({ queryKey: ['childPlaybook'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则剧本保存失败'),
  });
  const archivePlaybookMutation = useMutation({
    mutationFn: (playbook: ChildRulePlaybook) => archiveChildPlaybook(playbook.id),
    onSuccess: () => {
      toast.success('规则剧本已归档');
      setPlaybookDraft(null);
      queryClient.invalidateQueries({ queryKey: ['childPlaybook'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则剧本归档失败'),
  });
  const eveningDraftMutation = useMutation({
    mutationFn: ({ topicId, text }: { topicId: number; text: string }) =>
      draftChildEveningReview(topicId, { text, entryDate: null }),
    onSuccess: (draftResult) => {
      setEveningDraft(draftResult);
      setEntryDraft(draftResult.entryDraft);
      setShowEntryForm(true);
      toast.success(draftResult.playbookUpdateDraft ? '晚间复盘草稿已生成，可选择更新剧本' : '晚间复盘记录草稿已生成');
    },
    onError: showError('晚间复盘草稿生成失败'),
  });
  const entryDraftMutation = useMutation({
    mutationFn: ({ topicId, text }: { topicId: number; text: string }) =>
      draftChildEntryFromText({ topicId, text, entryDate: null }),
    onSuccess: (draftResult) => {
      setEntryDraft(draftResult);
      setShowEntryForm(true);
      toast.success(draftResult.missingFields.length > 0 ? '草稿已生成，请补充缺失字段' : '结构化草稿已生成');
    },
    onError: showError('记录草稿生成失败'),
  });
  const weeklyDraftMutation = useMutation({
    mutationFn: ({ topicId, weekStart }: { topicId: number; weekStart: string | null }) =>
      draftChildWeeklyReview(topicId, { weekStart }),
    onSuccess: (draftResult) => {
      setWeeklyDraft(draftResult);
      toast.success(draftResult.missingEvidence.length > 0 ? '周度草稿已生成，请注意证据不足' : '周度草稿已生成');
    },
    onError: showError('周度复盘草稿生成失败'),
  });
  const saveWeeklyReviewMutation = useMutation({
    mutationFn: ({ topicId, request }: { topicId: number; request: ChildWeeklyRuleReviewRequest }) =>
      createChildWeeklyReview(topicId, request),
    onSuccess: () => {
      setWeeklyDraft(null);
      toast.success('本周结论已保存');
      queryClient.invalidateQueries({ queryKey: ['childWeeklyReviews'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('本周结论保存失败'),
  });
  const reviewMutation = useMutation({
    mutationFn: (topicId: number) => createChildReview(topicId),
    onSuccess: () => {
      toast.success('规则复盘已生成');
      setCreatedCandidates([]);
      queryClient.invalidateQueries({ queryKey: ['childReview'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('规则复盘生成失败'),
  });
  const draftMutation = useMutation({
    mutationFn: (reviewId: number) => draftTaskFromChildReview(reviewId),
    onSuccess: setDraft,
    onError: showError('明日行动草稿生成失败'),
  });
  const weeklyTaskDraftMutation = useMutation({
    mutationFn: (weeklyReviewId: number) => draftTaskFromChildWeeklyReview(weeklyReviewId),
    onSuccess: setDraft,
    onError: showError('下周行动草稿生成失败'),
  });
  const createTaskMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      toast.success('明日行动已加入任务');
      setDraft(null);
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      queryClient.invalidateQueries({ queryKey: ['childReview'] });
      queryClient.invalidateQueries({ queryKey: ['childFacts'] });
      queryClient.invalidateQueries({ queryKey: ['childInsight'] });
    },
    onError: showError('任务创建失败'),
  });
  const memoryMutation = useMutation({
    mutationFn: (reviewId: number) => createMemoryCandidatesFromChildReview(reviewId),
    onSuccess: (candidates) => {
      setCreatedCandidates(candidates);
      toast.success('成长记忆候选已生成');
      queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    },
    onError: showError('成长记忆候选生成失败'),
  });
  const playbookMemoryMutation = useMutation({
    mutationFn: (playbook: ChildRulePlaybook) => createMemoryCandidatesFromChildPlaybook(playbook.id),
    onSuccess: (candidates) => {
      setCreatedCandidates(candidates);
      toast.success('规则剧本记忆候选已生成');
      queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    },
    onError: showError('规则剧本记忆候选生成失败'),
  });
  const weeklyMemoryMutation = useMutation({
    mutationFn: (weeklyReviewId: number) => createMemoryCandidatesFromChildWeeklyReview(weeklyReviewId),
    onSuccess: (candidates) => {
      setCreatedCandidates(candidates);
      toast.success('周度成长记忆候选已生成');
      queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    },
    onError: showError('周度成长记忆候选生成失败'),
  });
  const confirmMemoryMutation = useMutation({
    mutationFn: (candidate: MemoryCandidate) =>
      api.post<FamilyMemory>(`/memory-candidates/${candidate.id}/confirm`, { confirmSensitive: false }),
    onSuccess: (_memory, candidate) => {
      toast.success('已保存到家庭记忆');
      setCreatedCandidates((current) => current.filter((item) => item.id !== candidate.id));
      queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    },
    onError: showError('成长记忆保存失败'),
  });
  const rejectMemoryMutation = useMutation({
    mutationFn: (candidate: MemoryCandidate) =>
      api.patch<MemoryCandidate>(`/memory-candidates/${candidate.id}`, { status: 'rejected' }),
    onSuccess: (_candidate, requestedCandidate) => {
      toast.success('已暂不记录');
      setCreatedCandidates((current) => current.filter((item) => item.id !== requestedCandidate.id));
      queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    },
    onError: showError('候选处理失败'),
  });

  const busy =
    createTopicMutation.isPending ||
    archiveTopicMutation.isPending ||
    createEntryMutation.isPending ||
    createExperimentMutation.isPending ||
    pauseExperimentMutation.isPending ||
    completeExperimentMutation.isPending ||
    updateExperimentMutation.isPending ||
    playbookDraftMutation.isPending ||
    savePlaybookMutation.isPending ||
    archivePlaybookMutation.isPending ||
    eveningDraftMutation.isPending ||
    entryDraftMutation.isPending ||
    weeklyDraftMutation.isPending ||
    saveWeeklyReviewMutation.isPending ||
    reviewMutation.isPending ||
    draftMutation.isPending ||
    weeklyTaskDraftMutation.isPending ||
    createTaskMutation.isPending ||
    memoryMutation.isPending ||
    playbookMemoryMutation.isPending ||
    weeklyMemoryMutation.isPending ||
    confirmMemoryMutation.isPending ||
    rejectMemoryMutation.isPending;

  const ageLabel = formatAge(childMember?.birthDate);

  return (
    <div className="child-workbench">
      <header className="child-header">
        <div>
          <h1 className="page-title">小小少年</h1>
          <p className="muted">{ageLabel ? `${ageLabel} · ` : ''}{mode === 'rules' ? '规则建立' : '情绪共调'}</p>
        </div>
        <div className="child-header-controls">
          <div className="child-mode-switch" role="group" aria-label="小小少年模式">
            <button className={mode === 'rules' ? 'active' : ''} type="button" onClick={() => setMode('rules')}><ListChecks size={14} />规则建立</button>
            <button className={mode === 'regulation' ? 'active' : ''} type="button" onClick={() => setMode('regulation')}><HeartHandshake size={14} />情绪共调</button>
          </div>
          {mode === 'rules' ? <div className="header-actions">
          <button
            className="button button-secondary"
            type="button"
            onClick={() => selectedTopicId && reviewMutation.mutate(selectedTopicId)}
            disabled={!cloudAllowed || !selectedTopicId || entries.length === 0 || reviewMutation.isPending}
          >
            <Sparkles size={16} />
            {reviewMutation.isPending ? '复盘中' : '生成复盘'}
          </button>
          <button
            className="button button-primary"
            type="button"
            ref={entryTrigger}
            aria-expanded={showEntryForm}
            aria-controls="child-entry"
            onClick={() => setShowEntryForm((value) => !value)}
            disabled={!activeTopic}
          >
            <Plus size={16} />
            {showEntryForm ? '收起记录' : '添加记录'}
          </button>
          </div> : null}
        </div>
      </header>

      {membersLoaded && childMember == null ? (
        <section className="panel child-member-guide">
          <div className="child-section-header">
            <div>
              <h2 className="panel-title">先为小小少年添加孩子成员</h2>
            </div>
          </div>
          <p className="muted">先在家庭成员设置里添加一位孩子成员，再开始记录规则、实验和复盘。</p>
          <Link className="button button-primary" href="/settings">
            前往设置
          </Link>
        </section>
      ) : null}

      {mode === 'rules' && activeTopic ? (
        <section id="child-entry" className="panel form-grid" ref={entryPanel} hidden={!showEntryForm}>
          <div className="child-section-header">
            <h2 className="panel-title">{activeTopic.title} · 添加记录</h2>
            <button type="button" className="button button-secondary" onClick={() => {
              setShowEntryForm(false);
              entryTrigger.current?.focus();
            }}>收起</button>
          </div>
          <ChildGrowthEntryForm
            topicId={activeTopic.id}
            defaultRuleName={activeTopic.title}
            draftSeed={entryDraft?.draft ?? null}
            disabled={busy}
            onSubmit={(request) => createEntryMutation.mutateAsync(request)}
          />
        </section>
      ) : null}
      <div className="child-ai-footnote">
        <CloudPermission permission={permission} />
        <Link href="/settings">设置</Link>
      </div>
      <ChildDecisionSearchPanel childMemberId={childMember?.id ?? null} members={members} aiSettings={aiSettings} />

      {mode === 'rules' ? <div className="child-layout">
        <aside className="child-topic-panel">
          <div className="child-section-header">
            <div>
              <span className="section-label">规则主题</span>
              <p className="muted">先聚焦一个规则。</p>
            </div>
          </div>
          <QueryState
            isLoading={topicsLoading}
            error={topicsError}
            isEmpty={topics.length === 0}
            empty="还没有规则主题，先从下方建议创建一个。"
            errorTitle="主题加载失败"
            onRetry={() => refetchTopics()}
          >
            <div className="child-topic-list">
              {topics.map((topic) => (
                <button
                  key={topic.id}
                  className={`child-topic-item ${activeTopic?.id === topic.id ? 'active' : ''}`}
                  aria-pressed={activeTopic?.id === topic.id}
                  type="button"
                  onClick={() => {
                    setActiveTopicId(topic.id);
                    setDraft(null);
                    setEntryDraft(null);
                    setPlaybookDraft(null);
                    setEveningDraft(null);
                    setWeeklyDraft(null);
                    setWeeklyWeekStart(null);
                    setCreatedCandidates([]);
                  }}
                >
                  <span>
                    <TopicIcon title={topic.title} />
                  </span>
                  <span>
                    <strong>{topic.title}</strong>
                    <small>{topic.description || '规则建立'}</small>
                  </span>
                </button>
              ))}
            </div>
          </QueryState>
          <QuickTopicCreator
            disabled={busy || childMember == null}
            existing={topics}
            onCreate={(title) =>
              createTopicMutation.mutate({
                childMemberId: childMember?.id ?? null,
                title,
                description: '规则建立',
              })
            }
          />
          {activeTopic ? (
            <button
              className="button button-secondary child-archive-button"
              type="button"
              disabled={busy}
              onClick={() => archiveTopicMutation.mutate(activeTopic)}
            >
              <Archive size={15} />
              归档主题
            </button>
          ) : null}
        </aside>

        <main className="child-record-panel">
          <div className="child-section-header">
            <div>
              <h2 className="panel-title">
                {activeTopic ? `${activeTopic.title} · ` : ''}今日记录（{entries.length} 条）
              </h2>
            </div>
            <div className="chip-row">
              <span className="chip selected">
                <CalendarDays size={14} />
                {new Date().toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' })}
              </span>
            </div>
          </div>

          <ExperimentPanel
            topic={activeTopic}
            experiment={currentExperiment}
            review={review}
            disabled={busy}
            onCreate={(topicId, request) => createExperimentMutation.mutate({ topicId, request })}
            onPause={(experiment) => pauseExperimentMutation.mutate(experiment)}
            onComplete={(experiment) => completeExperimentMutation.mutate(experiment)}
          />

          <PlaybookPanel
            topic={activeTopic}
            playbook={currentPlaybook}
            draft={playbookDraft}
            disabled={busy}
            cloudAllowed={cloudAllowed}
            isDrafting={playbookDraftMutation.isPending}
            onDraft={(topicId) => playbookDraftMutation.mutate(topicId)}
            onSave={(request) =>
              activeTopic &&
              savePlaybookMutation.mutate({
                topicId: activeTopic.id,
                playbookId: currentPlaybook?.id ?? null,
                request,
              })
            }
            onArchive={(playbook) => archivePlaybookMutation.mutate(playbook)}
            onCreateTask={(playbook) => createTaskMutation.mutate(playbookTaskRequest(playbook, todayIsoInZone(family?.timezone)))}
            onCreateMemory={(playbook) => playbookMemoryMutation.mutate(playbook)}
          />

          <EveningReviewPanel
            topic={activeTopic}
            draft={eveningDraft}
            disabled={busy}
            cloudAllowed={cloudAllowed}
            isDrafting={eveningDraftMutation.isPending}
            hasEntryDraft={entryDraft != null}
            onDraft={(topicId, text) => eveningDraftMutation.mutateAsync({ topicId, text })}
            onApplyPlaybookUpdate={(request) =>
              activeTopic &&
              savePlaybookMutation.mutate({
                topicId: activeTopic.id,
                playbookId: currentPlaybook?.id ?? null,
                request,
              })
            }
          />

          <details className="child-tool-disclosure">
            <summary>
              <span>
                <strong>每周规则复盘</strong>
                <small>回看一周，决定下周的一个方向</small>
              </span>
              <ChevronDown size={18} aria-hidden="true" />
            </summary>
            <WeeklyReviewPanel
              topic={activeTopic}
              draft={weeklyDraft}
              reviews={weeklyReviews}
              reviewsLoading={weeklyReviewsLoading}
              reviewsError={weeklyReviewsError}
              onRetryReviews={() => refetchWeeklyReviews()}
              weekStart={weeklyWeekStart}
              timeZone={family?.timezone}
              currentPlaybook={currentPlaybook}
              currentExperiment={currentExperiment}
              disabled={busy}
              cloudAllowed={cloudAllowed}
              isDrafting={weeklyDraftMutation.isPending}
              isSaving={saveWeeklyReviewMutation.isPending}
              onWeekStartChange={(value) => {
                setWeeklyWeekStart(value);
                setWeeklyDraft(null);
              }}
              onDraft={(topicId, weekStart) => weeklyDraftMutation.mutate({ topicId, weekStart })}
              onSave={(request) =>
                activeTopic && saveWeeklyReviewMutation.mutate({ topicId: activeTopic.id, request })
              }
              onDraftTask={(weeklyReviewId) => weeklyTaskDraftMutation.mutate(weeklyReviewId)}
              onCreateMemory={(weeklyReviewId) => weeklyMemoryMutation.mutate(weeklyReviewId)}
              onApplyPlaybook={(request) =>
                activeTopic &&
                savePlaybookMutation.mutate({
                  topicId: activeTopic.id,
                  playbookId: currentPlaybook?.id ?? null,
                  request,
                })
              }
              onApplyExperiment={(request) =>
                activeTopic &&
                updateExperimentMutation.mutate({
                  topicId: activeTopic.id,
                  experimentId: currentExperiment?.id ?? null,
                  request,
                })
              }
              onPauseExperiment={(experiment) => pauseExperimentMutation.mutate(experiment)}
              onCompleteExperiment={(experiment) => completeExperimentMutation.mutate(experiment)}
            />
          </details>

          <details className="child-tool-disclosure">
            <summary>
              <span>
                <strong>快速记录</strong>
                <small>先写自然语言，AI 只生成可编辑草稿</small>
              </span>
              <ChevronDown size={18} aria-hidden="true" />
            </summary>
            <QuickCapturePanel
              topic={activeTopic}
              disabled={busy}
              cloudAllowed={cloudAllowed}
              isDrafting={entryDraftMutation.isPending}
              draft={entryDraft}
              onDraft={(topicId, text) => entryDraftMutation.mutateAsync({ topicId, text })}
            />
          </details>

          <EntryTimeline entries={entries} loading={entriesLoading} error={entriesError} onRetry={() => refetchEntries()} />
        </main>

        <aside className="child-ai-panel">
          <ChildFactsPanel facts={facts} loading={factsLoading} error={factsError} onRetry={() => refetchFacts()} />
          <ChildReviewPanel
            activeTopic={activeTopic}
            review={review}
            insight={insight}
            loading={reviewLoading}
            error={reviewError}
            onRetry={() => refetchReview()}
            disabled={busy}
            canReview={cloudAllowed && entries.length > 0}
            onCreateReview={() => selectedTopicId && reviewMutation.mutate(selectedTopicId)}
            onDraftTask={() => review && draftMutation.mutate(review.id)}
          />
          {draft ? (
            <TaskDraftConfirmPanel
              draft={draft}
              members={members}
              disabled={busy}
              onCancel={() => setDraft(null)}
              onConfirm={(request) => createTaskMutation.mutateAsync(request)}
            />
          ) : null}
          <MemoryCandidatePanel
            review={review}
            candidates={createdCandidates}
            disabled={busy}
            onGenerate={() => review && memoryMutation.mutate(review.id)}
            onConfirm={(candidate) => confirmMemoryMutation.mutate(candidate)}
            onReject={(candidate) => rejectMemoryMutation.mutate(candidate)}
          />
        </aside>
      </div> : <EmotionRegulationSection childMember={childMember} members={members} aiSettings={aiSettings} />}
    </div>
  );
}

function QuickTopicCreator({
  existing,
  disabled,
  onCreate,
}: {
  existing: ChildGrowthTopic[];
  disabled?: boolean;
  onCreate: (title: string) => void;
}) {
  const existingTitles = new Set(existing.map((topic) => topic.title));
  const suggestions = defaultTopicTitles.filter((title) => !existingTitles.has(title));
  const [customTitle, setCustomTitle] = useState('');

  return (
    <div className="child-topic-create">
      <div className="chip-row">
        {suggestions.slice(0, 4).map((title) => (
          <button key={title} className="chip" type="button" disabled={disabled} onClick={() => onCreate(title)}>
            <Plus size={13} />
            {title}
          </button>
        ))}
      </div>
      <div className="child-topic-create-row">
        <input
          className="input"
          value={customTitle}
          maxLength={80}
          placeholder="自定义主题"
          onChange={(event) => setCustomTitle(event.target.value)}
          disabled={disabled}
        />
        <button
          className="button button-secondary icon-button"
          type="button"
          disabled={disabled || !customTitle.trim()}
          onClick={() => {
            onCreate(customTitle.trim());
            setCustomTitle('');
          }}
          aria-label="新增主题"
        >
          <Plus size={16} />
        </button>
      </div>
    </div>
  );
}

function ExperimentPanel({
  topic,
  experiment,
  review,
  disabled,
  onCreate,
  onPause,
  onComplete,
}: {
  topic: ChildGrowthTopic | null;
  experiment: ChildRuleExperiment | null;
  review: ChildRuleReview | null;
  disabled?: boolean;
  onCreate: (topicId: number, request: ChildRuleExperimentRequest) => void;
  onPause: (experiment: ChildRuleExperiment) => void;
  onComplete: (experiment: ChildRuleExperiment) => void;
}) {
  const [open, setOpen] = useState(false);
  const [request, setRequest] = useState<ChildRuleExperimentRequest>(() => experimentDefaults(topic, review));

  useEffect(() => {
    setRequest(experimentDefaults(topic, review));
    setOpen(false);
  }, [topic?.id, review?.id]);

  if (!topic) {
    return null;
  }
  if (experiment) {
    return (
      <section className="child-experiment-card">
        <div className="child-section-header">
          <div>
            <h2 className="panel-title">当前规则实验：{experiment.title}</h2>
          </div>
          <Target size={18} />
        </div>
        <p>{experiment.hypothesis}</p>
        <div className="child-fact-list">
          {experiment.strategySteps.map((step) => (
            <span key={step}>{step}</span>
          ))}
        </div>
        <p className="muted">成功信号：{experiment.successSignal}</p>
        <div className="button-row">
          <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onPause(experiment)}>
            <PauseCircle size={16} />
            暂停
          </button>
          <button className="button button-soft" type="button" disabled={disabled} onClick={() => onComplete(experiment)}>
            <Flag size={16} />
            完成
          </button>
        </div>
      </section>
    );
  }

  return (
    <section className="child-experiment-card">
      <div className="child-section-header">
        <div>
          <span className="section-label">当前规则实验</span>
          <p className="muted">把明日行动变成 7 天可观察的小实验。</p>
        </div>
        <button className="button button-secondary" type="button" disabled={disabled} onClick={() => setOpen((value) => !value)}>
          <Plus size={15} />
          创建实验
        </button>
      </div>
      {open ? (
        <div className="child-experiment-form">
          <label className="field">
            <span>实验标题</span>
            <input
              className="input"
              value={request.title}
              maxLength={120}
              onChange={(event) => setRequest((current) => ({ ...current, title: event.target.value }))}
              disabled={disabled}
            />
          </label>
          <label className="field">
            <span>实验假设</span>
            <textarea
              className="textarea child-mini-textarea"
              value={request.hypothesis}
              maxLength={1000}
              onChange={(event) => setRequest((current) => ({ ...current, hypothesis: event.target.value }))}
              disabled={disabled}
            />
          </label>
          <label className="field">
            <span>做法</span>
            <textarea
              className="textarea child-mini-textarea"
              value={request.strategySteps.join('\n')}
              maxLength={1000}
              onChange={(event) =>
                setRequest((current) => ({
                  ...current,
                  strategySteps: event.target.value.split('\n').map((line) => line.trim()).filter(Boolean),
                }))
              }
              disabled={disabled}
            />
          </label>
          <label className="field">
            <span>成功信号</span>
            <input
              className="input"
              value={request.successSignal}
              maxLength={1000}
              onChange={(event) => setRequest((current) => ({ ...current, successSignal: event.target.value }))}
              disabled={disabled}
            />
          </label>
          <button
            className="button button-primary"
            type="button"
            disabled={disabled || !request.title.trim() || !request.hypothesis.trim() || request.strategySteps.length === 0}
            onClick={() => onCreate(topic.id, request)}
          >
            <Target size={16} />
            保存为当前实验
          </button>
        </div>
      ) : null}
    </section>
  );
}

function PlaybookPanel({
  topic,
  playbook,
  draft,
  disabled,
  cloudAllowed,
  isDrafting,
  onDraft,
  onSave,
  onArchive,
  onCreateTask,
  onCreateMemory,
}: {
  topic: ChildGrowthTopic | null;
  playbook: ChildRulePlaybook | null;
  draft: ChildRulePlaybookDraft | null;
  disabled?: boolean;
  cloudAllowed: boolean;
  isDrafting: boolean;
  onDraft: (topicId: number) => void;
  onSave: (request: ChildRulePlaybookRequest) => void;
  onArchive: (playbook: ChildRulePlaybook) => void;
  onCreateTask: (playbook: ChildRulePlaybook) => void;
  onCreateMemory: (playbook: ChildRulePlaybook) => void;
}) {
  if (!topic) {
    return null;
  }

  return (
    <section className="child-playbook-card">
      <div className="child-section-header">
        <div>
          <h2 className="panel-title">当前规则剧本：{playbook?.title ?? '还没有剧本'}</h2>
        </div>
        <BookOpen size={18} />
      </div>

      {playbook ? (
        <>
          <div className="child-playbook-summary">
            <strong>{playbook.goal}</strong>
            {playbook.scenario ? <span>{playbook.scenario}</span> : null}
          </div>
          <FactGroup title="行动步骤" items={playbook.actionSteps} />
          <FactGroup title="可直接说的话" items={playbook.scripts} />
          <FactGroup title="抗拒时 fallback" items={playbook.fallbackSteps} />
          <p className="muted">成功信号：{playbook.successSignal}</p>
          <TonightActionCard playbook={playbook} disabled={disabled} onCreateTask={onCreateTask} />
          <div className="button-row">
            <button className="button button-secondary" type="button" disabled={!cloudAllowed || disabled || isDrafting} onClick={() => onDraft(topic.id)}>
              <Sparkles size={16} />
              {isDrafting ? '生成中' : '生成更新草稿'}
            </button>
            <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onCreateMemory(playbook)}>
              <Star size={16} />
              沉淀记忆候选
            </button>
            <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onArchive(playbook)}>
              <Archive size={16} />
              归档剧本
            </button>
          </div>
        </>
      ) : (
        <div className="task-empty">
          <BookOpen size={18} />
          <span>基于当前实验、记录和复盘生成一个可执行剧本。</span>
        </div>
      )}

      {!playbook ? (
        <button className="button button-primary" type="button" disabled={!cloudAllowed || disabled || isDrafting} onClick={() => onDraft(topic.id)}>
          <Sparkles size={16} />
          {isDrafting ? '生成中' : '生成剧本草稿'}
        </button>
      ) : null}

      <PlaybookDraftEditor draft={draft} disabled={disabled} onSave={onSave} />
    </section>
  );
}

function TonightActionCard({
  playbook,
  disabled,
  onCreateTask,
}: {
  playbook: ChildRulePlaybook;
  disabled?: boolean;
  onCreateTask: (playbook: ChildRulePlaybook) => void;
}) {
  const primaryStep = playbook.actionSteps[0] ?? playbook.title;
  const script = playbook.scripts[0] ?? '按当前剧本执行，保持一句话清晰说明规则。';
  const fallback = playbook.fallbackSteps[0] ?? '先共情，再重复一次规则，不增加新的条件。';

  return (
    <div className="child-tonight-card">
      <div>
        <h3>今晚行动：{primaryStep}</h3>
      </div>
      <div className="child-tonight-grid">
        <span>触发：{playbook.scenario || '规则开始前'}</span>
        <span>话术：{script}</span>
        <span>fallback：{fallback}</span>
      </div>
      <button className="button button-soft" type="button" disabled={disabled} onClick={() => onCreateTask(playbook)}>
        <ListChecks size={16} />
        加入今天任务
      </button>
    </div>
  );
}

function PlaybookDraftEditor({
  draft,
  disabled,
  onSave,
}: {
  draft: ChildRulePlaybookDraft | null;
  disabled?: boolean;
  onSave: (request: ChildRulePlaybookRequest) => void;
}) {
  const [form, setForm] = useState<ChildRulePlaybookRequest | null>(draft?.draft ?? null);

  useEffect(() => {
    setForm(draft?.draft ?? null);
  }, [draft]);

  if (!draft || !form) {
    return null;
  }

  const canSave =
    form.title.trim().length > 0 &&
    form.goal.trim().length > 0 &&
    form.actionSteps.length > 0 &&
    form.fallbackSteps.length > 0 &&
    form.successSignal.trim().length > 0 &&
    !disabled;

  function update<K extends keyof ChildRulePlaybookRequest>(key: K, value: ChildRulePlaybookRequest[K]) {
    setForm((current) => (current ? { ...current, [key]: value } : current));
  }

  return (
    <div className="child-playbook-draft">
      <div className="child-section-header">
        <div>
          <span className="section-label">剧本草稿</span>
          <p className="muted">
            置信度 {Math.round(draft.confidence * 100)}%
            {draft.missingEvidence.length > 0 ? ` · 还需 ${draft.missingEvidence.join('、')}` : ''}
          </p>
        </div>
        <Sparkles size={17} />
      </div>
      <label className="field">
        <span>标题</span>
        <input className="input" value={form.title} maxLength={120} onChange={(event) => update('title', event.target.value)} disabled={disabled} />
      </label>
      <label className="field">
        <span>目标</span>
        <textarea className="textarea child-mini-textarea" value={form.goal} maxLength={1000} onChange={(event) => update('goal', event.target.value)} disabled={disabled} />
      </label>
      <label className="field">
        <span>适用场景</span>
        <input className="input" value={form.scenario ?? ''} maxLength={1000} onChange={(event) => update('scenario', event.target.value)} disabled={disabled} />
      </label>
      <PlaybookListField label="行动步骤" value={form.actionSteps} onChange={(value) => update('actionSteps', value)} disabled={disabled} />
      <PlaybookListField label="可说的话" value={form.scripts} onChange={(value) => update('scripts', value)} disabled={disabled} />
      <PlaybookListField label="避免做法" value={form.avoidances} onChange={(value) => update('avoidances', value)} disabled={disabled} />
      <PlaybookListField label="fallback" value={form.fallbackSteps} onChange={(value) => update('fallbackSteps', value)} disabled={disabled} />
      <label className="field">
        <span>成功信号</span>
        <input className="input" value={form.successSignal} maxLength={1000} onChange={(event) => update('successSignal', event.target.value)} disabled={disabled} />
      </label>
      <label className="field">
        <span>证据摘要</span>
        <textarea className="textarea child-mini-textarea" value={form.evidenceSummary ?? ''} maxLength={2000} onChange={(event) => update('evidenceSummary', event.target.value)} disabled={disabled} />
      </label>
      <TonightDraftCard action={draft.tonightAction} />
      <button className="button button-primary" type="button" disabled={!canSave} onClick={() => onSave(normalizePlaybookRequest(form))}>
        <CheckCircle2 size={16} />
        确认保存剧本
      </button>
    </div>
  );
}

function PlaybookListField({
  label,
  value,
  disabled,
  onChange,
}: {
  label: string;
  value: string[];
  disabled?: boolean;
  onChange: (value: string[]) => void;
}) {
  return (
    <label className="field">
      <span>{label}</span>
      <textarea
        className="textarea child-mini-textarea"
        value={value.join('\n')}
        maxLength={1600}
        onChange={(event) => onChange(lines(event.target.value))}
        disabled={disabled}
      />
    </label>
  );
}

function TonightDraftCard({ action }: { action: ChildRulePlaybookDraft['tonightAction'] }) {
  return (
    <div className="child-tonight-card">
      <h3>今晚行动草稿：{action.title}</h3>
      <div className="child-tonight-grid">
        {action.trigger ? <span>触发：{action.trigger}</span> : null}
        {action.script ? <span>话术：{action.script}</span> : null}
        {action.fallback ? <span>fallback：{action.fallback}</span> : null}
      </div>
    </div>
  );
}

function EveningReviewPanel({
  topic,
  draft,
  disabled,
  cloudAllowed,
  isDrafting,
  hasEntryDraft,
  onDraft,
  onApplyPlaybookUpdate,
}: {
  topic: ChildGrowthTopic | null;
  draft: ChildEveningReviewDraft | null;
  disabled?: boolean;
  cloudAllowed: boolean;
  isDrafting: boolean;
  hasEntryDraft: boolean;
  onDraft: (topicId: number, text: string) => Promise<unknown>;
  onApplyPlaybookUpdate: (request: ChildRulePlaybookRequest) => void;
}) {
  const [text, setText] = useState('');
  const canDraft = topic != null && text.trim().length > 0 && !disabled && !isDrafting;

  return (
    <section className="child-evening-card">
      <div className="child-section-header">
        <div>
          <span className="section-label">晚间 3 问</span>
          <p className="muted">发生了什么？什么有效？明天继续、调整还是暂停？</p>
        </div>
        <ListChecks size={18} />
      </div>
      <textarea
        className="textarea child-mini-textarea"
        value={text}
        maxLength={3000}
        placeholder="例如：今天提前 10 分钟说最后一本，孩子开始还是哭，但选择自己关灯后更快平复，明天继续。"
        onChange={(event) => setText(event.target.value)}
        disabled={disabled || isDrafting || !topic}
      />
      <div className="button-row">
        <button
          className="button button-secondary"
          type="button"
          disabled={!cloudAllowed || !canDraft}
          onClick={async () => {
            if (!topic) return;
            await onDraft(topic.id, text.trim());
          }}
        >
          <Send size={16} />
          {isDrafting ? '整理中' : '生成复盘草稿'}
        </button>
        {hasEntryDraft ? <span className="muted">记录草稿已放入上方表单。</span> : null}
      </div>
      {draft ? (
        <div className="child-evening-result">
          <span className="chip selected">{decisionLabel(draft.decisionSuggestion)}</span>
          {draft.tonightActionFeedbackPrompt ? <p className="muted">{draft.tonightActionFeedbackPrompt}</p> : null}
          {draft.playbookUpdateDraft ? (
            <div className="child-action-draft">
              <div>
                <h3>剧本更新草稿：{draft.playbookUpdateDraft.title}</h3>
                <p className="muted">{draft.playbookUpdateDraft.evidenceSummary || draft.playbookUpdateDraft.goal}</p>
              </div>
              <button className="button button-primary" type="button" disabled={disabled} onClick={() => onApplyPlaybookUpdate(draft.playbookUpdateDraft!)}>
                应用到剧本
              </button>
            </div>
          ) : null}
        </div>
      ) : null}
    </section>
  );
}

function WeeklyReviewPanel({
  topic,
  draft,
  reviews,
  reviewsLoading,
  reviewsError,
  onRetryReviews,
  weekStart,
  timeZone,
  currentPlaybook,
  currentExperiment,
  disabled,
  cloudAllowed,
  isDrafting,
  isSaving,
  onWeekStartChange,
  onDraft,
  onSave,
  onDraftTask,
  onCreateMemory,
  onApplyPlaybook,
  onApplyExperiment,
  onPauseExperiment,
  onCompleteExperiment,
}: {
  topic: ChildGrowthTopic | null;
  draft: ChildWeeklyRuleReviewDraft | null;
  reviews: ChildWeeklyRuleReview[];
  reviewsLoading: boolean;
  reviewsError: unknown;
  onRetryReviews: () => void;
  weekStart: string | null;
  timeZone: string | null | undefined;
  currentPlaybook: ChildRulePlaybook | null;
  currentExperiment: ChildRuleExperiment | null;
  disabled?: boolean;
  cloudAllowed: boolean;
  isDrafting: boolean;
  isSaving: boolean;
  onWeekStartChange: (weekStart: string | null) => void;
  onDraft: (topicId: number, weekStart: string | null) => void;
  onSave: (request: ChildWeeklyRuleReviewRequest) => void;
  onDraftTask: (weeklyReviewId: number) => void;
  onCreateMemory: (weeklyReviewId: number) => void;
  onApplyPlaybook: (request: ChildRulePlaybookRequest) => void;
  onApplyExperiment: (request: ChildRuleExperimentRequest) => void;
  onPauseExperiment: (experiment: ChildRuleExperiment) => void;
  onCompleteExperiment: (experiment: ChildRuleExperiment) => void;
}) {
  const [form, setForm] = useState<ChildWeeklyRuleReviewRequest | null>(null);

  useEffect(() => {
    if (!draft) {
      setForm(null);
      return;
    }
    setForm({
      weekStart: draft.weekStart,
      summary: draft.summary,
      observedPatterns: draft.observedPatterns,
      whatWorked: draft.whatWorked,
      stuckPoints: draft.stuckPoints,
      possibleReasons: draft.possibleReasons,
      decision: draft.decision,
      decisionReason: draft.decisionReason,
      nextWeekFocus: draft.nextWeekFocus,
      nextActionTitle: draft.nextActionTitle,
      nextActionSteps: draft.nextActionSteps,
      playbookUpdateDraft: draft.playbookUpdateDraft,
      experimentUpdateDraft: draft.experimentUpdateDraft,
    });
  }, [draft]);

  const canSave =
    form != null &&
    form.summary.trim().length > 0 &&
    form.nextWeekFocus.trim().length > 0 &&
    form.nextActionTitle.trim().length > 0 &&
    form.nextActionSteps.length > 0 &&
    !disabled &&
    !isSaving;

  function update<K extends keyof ChildWeeklyRuleReviewRequest>(key: K, value: ChildWeeklyRuleReviewRequest[K]) {
    setForm((current) => (current ? { ...current, [key]: value } : current));
  }

  return (
    <section className="child-weekly-card">
      <div className="child-section-header">
        <div>
          <h2 className="panel-title">每周规则复盘</h2>
        </div>
        <CalendarDays size={18} />
      </div>
      <p className="muted">只复盘完整自然周。AI 只整理草稿，保存结论和每一个后续动作都由你确认。</p>
      <label className="field child-weekly-period-select">
        <span>复盘周期</span>
        <select
          className="select"
          value={weekStart ?? ''}
          disabled={disabled || isDrafting}
          onChange={(event) => onWeekStartChange(event.target.value || null)}
        >
          <option value="">最近完整周</option>
          {completedWeekStarts(timeZone).slice(1).map((value) => (
            <option key={value} value={value}>
              {formatWeekRange(value, addDays(value, 6))}
            </option>
          ))}
        </select>
      </label>
      {!draft ? (
        <button
          className="button button-secondary"
          type="button"
          disabled={!cloudAllowed || !topic || disabled || isDrafting}
          onClick={() => topic && onDraft(topic.id, weekStart)}
        >
          <Sparkles size={16} />
          {isDrafting ? '整理本周证据中' : '生成最近完整周草稿'}
        </button>
      ) : null}

      {draft && form ? (
        <div className="child-weekly-draft">
          <div className="child-weekly-period">
            <span>{formatWeekRange(draft.weekStart, draft.weekEnd)}</span>
            <span className="chip selected">置信度 {Math.round(draft.confidence * 100)}%</span>
          </div>
          <div className="child-evidence-row">
            <span>{draft.evidenceCoverage.entryCount} 条记录</span>
            <span>{draft.evidenceCoverage.taskFeedbackCount} 条任务反馈</span>
            <span>{draft.evidenceCoverage.dailyReviewCount} 次日常复盘</span>
          </div>
          {draft.missingEvidence.length > 0 ? (
            <p className="child-weekly-warning">证据不足：{draft.missingEvidence.join('；')}</p>
          ) : null}
          <label className="field">
            <span>本周事实</span>
            <textarea
              className="textarea child-mini-textarea"
              value={form.summary}
              maxLength={2000}
              onChange={(event) => update('summary', event.target.value)}
              disabled={disabled}
            />
          </label>
          <WeeklyListField label="观察到的模式" value={form.observedPatterns} disabled={disabled} onChange={(value) => update('observedPatterns', value)} />
          <WeeklyListField label="有效做法" value={form.whatWorked} disabled={disabled} onChange={(value) => update('whatWorked', value)} />
          <WeeklyListField label="仍卡住的地方" value={form.stuckPoints} disabled={disabled} onChange={(value) => update('stuckPoints', value)} />
          <div className="child-weekly-decision-grid">
            <label className="field">
              <span>本周决定</span>
              <select className="select" value={form.decision} disabled={disabled} onChange={(event) => update('decision', event.target.value as ChildWeeklyRuleReviewRequest['decision'])}>
                <option value="continue">继续观察</option>
                <option value="adjust">调整做法</option>
                <option value="pause">暂停实验</option>
                <option value="stabilize">稳定沉淀</option>
              </select>
            </label>
            <label className="field">
              <span>决定原因</span>
              <input className="input" value={form.decisionReason ?? ''} maxLength={1000} onChange={(event) => update('decisionReason', nullableText(event.target.value))} disabled={disabled} />
            </label>
          </div>
          <label className="field">
            <span>下周焦点</span>
            <textarea className="textarea child-mini-textarea" value={form.nextWeekFocus} maxLength={1000} onChange={(event) => update('nextWeekFocus', event.target.value)} disabled={disabled} />
          </label>
          <label className="field">
            <span>下周第一个行动</span>
            <input className="input" value={form.nextActionTitle} maxLength={120} onChange={(event) => update('nextActionTitle', event.target.value)} disabled={disabled} />
          </label>
          <WeeklyListField label="行动步骤" value={form.nextActionSteps} disabled={disabled} onChange={(value) => update('nextActionSteps', value)} />
          <button className="button button-primary" type="button" disabled={!canSave} onClick={() => onSave(normalizeWeeklyReviewRequest(form))}>
            <CheckCircle2 size={16} />
            {isSaving ? '保存中' : '保存本周结论'}
          </button>
        </div>
      ) : null}

      {reviewsLoading || reviewsError ? (
        <QueryState
          isLoading={reviewsLoading}
          error={reviewsError}
          isEmpty={false}
          empty={null}
          errorTitle="周度结论加载失败"
          onRetry={onRetryReviews}
        >
          {null}
        </QueryState>
      ) : null}
      {reviews.length > 0 ? (
        <div className="child-weekly-history">
          <span className="section-label">已确认结论</span>
          {reviews.map((review, index) => {
            const isLatest = index === 0;
            const canApplyPlaybook = isLatest && matchesCurrentPlaybook(review, currentPlaybook);
            const canApplyExperiment = isLatest && matchesCurrentExperiment(review, currentExperiment);
            const hasStaleUpdate =
              (review.playbookUpdateDraft != null && !canApplyPlaybook) ||
              (review.experimentUpdateDraft != null && !canApplyExperiment) ||
              ((review.decision === 'pause' || review.decision === 'stabilize') && review.experimentId != null && !canApplyExperiment);
            const canPause = review.decision === 'pause' && canApplyExperiment && currentExperiment != null;
            const canComplete = review.decision === 'stabilize' && canApplyExperiment && currentExperiment != null;
            return (
            <article key={review.id} className="child-weekly-history-row">
              <details>
                <summary>
                <div className="child-weekly-period">
                  <strong>{formatWeekRange(review.weekStart, review.weekEnd)}</strong>
                  <span className={'chip child-decision-' + review.decision}>{decisionLabel(review.decision)}</span>
                </div>
                <p>{review.summary}</p>
                <p className="muted">下周先做：{review.nextActionTitle}</p>
                <span className="child-weekly-expand-hint">查看保存快照 <ChevronDown size={15} /></span>
                </summary>
                <div className="child-weekly-snapshot">
                  <WeeklySnapshotList label="观察到的模式" values={review.observedPatterns} />
                  <WeeklySnapshotList label="有效做法" values={review.whatWorked} />
                  <WeeklySnapshotList label="仍卡住的地方" values={review.stuckPoints} />
                  <WeeklySnapshotList label="可能原因" values={review.possibleReasons} />
                  <p><strong>下周焦点：</strong>{review.nextWeekFocus}</p>
                  <WeeklySnapshotList label="下周行动步骤" values={review.nextActionSteps} />
                  {review.decisionReason ? <p className="muted">决定原因：{review.decisionReason}</p> : null}
                  {hasStaleUpdate ? <p className="child-weekly-warning">这份历史草稿基于旧版本剧本或实验，只供回看，不会覆盖当前做法。</p> : null}
                  <div className="child-weekly-actions">
                    {review.taskId ? <Link className="button button-soft" href="/tasks">查看任务</Link> : <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onDraftTask(review.id)}>确认为任务</button>}
                    {review.playbookUpdateDraft && canApplyPlaybook ? (
                      <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onApplyPlaybook(review.playbookUpdateDraft!)}>
                        应用剧本草稿
                      </button>
                    ) : null}
                    {review.experimentUpdateDraft && canApplyExperiment ? (
                      <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onApplyExperiment(review.experimentUpdateDraft!)}>
                        应用实验草稿
                      </button>
                    ) : null}
                    {canPause && currentExperiment ? (
                      <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onPauseExperiment(currentExperiment)}>
                        确认暂停当前实验
                      </button>
                    ) : null}
                    {canComplete && currentExperiment ? (
                      <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onCompleteExperiment(currentExperiment)}>
                        确认完成当前实验
                      </button>
                    ) : null}
                    {review.decision === 'stabilize' ? (
                      <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onCreateMemory(review.id)}>
                        沉淀记忆候选
                      </button>
                    ) : null}
                  </div>
                </div>
              </details>
            </article>
            );
          })}
        </div>
      ) : null}
    </section>
  );
}

function WeeklySnapshotList({ label, values }: { label: string; values: string[] }) {
  if (values.length === 0) {
    return null;
  }
  return (
    <div className="child-weekly-snapshot-list">
      <strong>{label}</strong>
      <ul className="list">
        {values.map((value) => <li key={value}>{value}</li>)}
      </ul>
    </div>
  );
}

function matchesCurrentPlaybook(review: ChildWeeklyRuleReview, current: ChildRulePlaybook | null) {
  if (!review.playbookUpdateDraft) {
    return false;
  }
  if (review.playbookId === null) {
    return current === null;
  }
  return current?.id === review.playbookId && current.version === review.playbookVersion;
}

function matchesCurrentExperiment(review: ChildWeeklyRuleReview, current: ChildRuleExperiment | null) {
  if (!review.experimentUpdateDraft && review.decision !== 'pause' && review.decision !== 'stabilize') {
    return false;
  }
  if (review.experimentId === null) {
    return current === null;
  }
  return current?.id === review.experimentId && sameInstant(current.updatedAt, review.experimentUpdatedAt);
}

function sameInstant(left: string, right: string | null) {
  return right !== null && new Date(left).getTime() === new Date(right).getTime();
}

function WeeklyListField({
  label,
  value,
  disabled,
  onChange,
}: {
  label: string;
  value: string[];
  disabled?: boolean;
  onChange: (value: string[]) => void;
}) {
  return (
    <label className="field">
      <span>{label}</span>
      <textarea
        className="textarea child-mini-textarea"
        value={value.join('\n')}
        maxLength={1600}
        onChange={(event) => onChange(lines(event.target.value))}
        disabled={disabled}
      />
    </label>
  );
}

function QuickCapturePanel({
  topic,
  disabled,
  cloudAllowed,
  isDrafting,
  draft,
  onDraft,
}: {
  topic: ChildGrowthTopic | null;
  disabled?: boolean;
  cloudAllowed: boolean;
  isDrafting: boolean;
  draft: ChildEntryDraft | null;
  onDraft: (topicId: number, text: string) => Promise<unknown>;
}) {
  const [text, setText] = useState('');
  const canDraft = topic != null && text.trim().length > 0 && !disabled && !isDrafting;

  return (
    <section className="child-quick-capture">
      <div className="child-section-header">
        <div>
          <span className="section-label">快速记录</span>
          <p className="muted">先写自然语言，AI 只生成可编辑草稿。</p>
        </div>
        <Sparkles size={18} />
      </div>
      <textarea
        className="textarea child-mini-textarea"
        value={text}
        maxLength={3000}
        placeholder="例如：今晚读完第二本后还是哭了，但给他选择自己关灯以后，大概 2 分钟就好了。"
        onChange={(event) => setText(event.target.value)}
        disabled={disabled || isDrafting || !topic}
      />
      <div className="button-row">
        <button
          className="button button-secondary"
          type="button"
          disabled={!cloudAllowed || !canDraft}
          onClick={async () => {
            if (!topic) return;
            await onDraft(topic.id, text.trim());
          }}
        >
          <Send size={16} />
          {isDrafting ? '整理中' : '生成结构化草稿'}
        </button>
        {draft ? <span className="muted">置信度 {Math.round(draft.confidence * 100)}%</span> : null}
      </div>
      {draft?.missingFields.length ? (
        <p className="muted">还需补充：{draft.missingFields.join('、')}</p>
      ) : null}
    </section>
  );
}

function ChildFactsPanel({
  facts,
  loading,
  error,
  onRetry,
}: {
  facts: ChildTopicFacts | null;
  loading: boolean;
  error: unknown;
  onRetry: () => void;
}) {
  return (
    <section className="panel child-facts-panel">
      <div className="child-section-header">
        <div>
          <h2 className="panel-title">最近 7 天的关键事实</h2>
        </div>
        <CheckCircle2 size={18} />
      </div>
      <QueryState
        isLoading={loading}
        error={error}
        isEmpty={!facts}
        empty="选择一个规则主题后查看事实。"
        errorTitle="关键事实加载失败"
        onRetry={onRetry}
      >
        {facts ? (
          <>
            <FactGroup title="近期模式" items={facts.patterns} />
            <FactGroup title="有效做法" items={facts.workedResponses} />
            <FactGroup title="卡点" items={facts.stuckPoints} />
            {facts.taskFeedback.length > 0 ? (
              <div className="child-fact-feedback">
                <strong>任务反馈</strong>
                {facts.taskFeedback.slice(0, 3).map((task) => (
                  <span key={task.id}>
                    {taskStatusLabel(task.status)} · {task.feedbackScore ?? '-'} 分{task.feedbackNote ? ` · ${task.feedbackNote}` : ''}
                  </span>
                ))}
              </div>
            ) : null}
          </>
        ) : null}
      </QueryState>
    </section>
  );
}

function FactGroup({ title, items }: { title: string; items: string[] }) {
  return (
    <div className="child-fact-group">
      <strong>{title}</strong>
      {items.length === 0 ? <span className="muted">暂无足够事实。</span> : null}
      {items.map((item) => (
        <span key={item}>{item}</span>
      ))}
    </div>
  );
}

function EntryTimeline({
  entries,
  loading,
  error,
  onRetry,
}: {
  entries: ChildGrowthEntry[];
  loading: boolean;
  error: unknown;
  onRetry: () => void;
}) {
  return (
    <QueryState
      isLoading={loading}
      error={error}
      isEmpty={entries.length === 0}
      empty={
        <>
          <Lightbulb size={19} />
          <span>记录一次真实规则事件，晚上再生成复盘。</span>
        </>
      }
      errorTitle="记录加载失败"
      onRetry={onRetry}
    >
      <div className="child-timeline">
        {entries.map((entry) => (
          <article key={entry.id} className="child-entry-row">
            <time>{shortTime(entry.createdAt)}</time>
            <span className="child-timeline-dot" />
            <div className="child-entry-card">
              <div className="child-entry-field">
                <span>场景</span>
                <strong>{entry.scene || '未记录'}</strong>
              </div>
              <div className="child-entry-field">
                <span>孩子反应</span>
                <strong>{entry.childReaction || '未记录'}</strong>
              </div>
              <div className="child-entry-field">
                <span>家长处理</span>
                <strong>{entry.parentResponse || '未记录'}</strong>
              </div>
              <div className="child-entry-field">
                <span>结果</span>
                <strong>{entry.outcome || '未记录'}</strong>
              </div>
            </div>
          </article>
        ))}
      </div>
    </QueryState>
  );
}

function ChildReviewPanel({
  activeTopic,
  review,
  insight,
  loading,
  error,
  onRetry,
  disabled,
  canReview,
  onCreateReview,
  onDraftTask,
}: {
  activeTopic: ChildGrowthTopic | null;
  review: ChildRuleReview | null;
  insight: ChildHomeInsight | null | undefined;
  loading: boolean;
  error: unknown;
  onRetry: () => void;
  disabled?: boolean;
  canReview: boolean;
  onCreateReview: () => void;
  onDraftTask: () => void;
}) {
  return (
    <section className="panel child-review-panel">
      <div className="child-section-header">
        <div>
          <h2 className="panel-title">今日记录的 AI 复盘</h2>
        </div>
        <button className="button button-secondary icon-button" type="button" aria-label="刷新复盘" onClick={onCreateReview} disabled={!canReview || disabled || !activeTopic}>
          <RefreshCw size={15} />
        </button>
      </div>
      <QueryState
        isLoading={loading}
        error={error}
        isEmpty={!review}
        empty={
          <>
            <Sparkles size={18} />
            <span>{insight?.prompt || '保存记录后生成一次规则复盘。'}</span>
          </>
        }
        errorTitle="复盘加载失败"
        onRetry={onRetry}
      >
        {review ? (
          <>
            {review.decision ? (
              <div className={`child-decision child-decision-${review.decision}`}>
                <strong>{decisionLabel(review.decision)}</strong>
                <span>{review.decisionReason || '基于近期事实和当前实验。'}</span>
              </div>
            ) : null}
            <ReviewBlock icon={<Lightbulb size={16} />} title="可能原因" items={review.possibleReasons} />
            <ReviewBlock icon={<CheckCircle2 size={16} />} title="有效做法" items={review.whatWorked} />
            <ReviewBlock icon={<Sparkles size={16} />} title="明天一个行动" items={[review.tomorrowActionTitle, ...review.tomorrowActionSteps]} />
            <div className="child-action-draft">
              <div>
                <h3>明日行动：{review.tomorrowActionTitle}</h3>
                <p className="muted">{review.taskId ? '已确认到任务系统。' : 'AI 生成，确认后才会成为任务。'}</p>
              </div>
              {review.taskId ? (
                <Link href="/tasks" className="button button-soft">
                  查看任务
                </Link>
              ) : (
                <button className="button button-primary" type="button" onClick={onDraftTask} disabled={disabled}>
                  确认为任务
                </button>
              )}
            </div>
          </>
        ) : null}
      </QueryState>
    </section>
  );
}

function ReviewBlock({ icon, title, items }: { icon: ReactNode; title: string; items: string[] }) {
  return (
    <div className="child-review-block">
      <span className="child-review-icon">{icon}</span>
      <div>
        <strong>{title}</strong>
        <ul className="list">
          {items.length === 0 ? <li>暂无明确结论。</li> : null}
          {items.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
      </div>
    </div>
  );
}

function MemoryCandidatePanel({
  review,
  candidates,
  disabled,
  onGenerate,
  onConfirm,
  onReject,
}: {
  review: ChildRuleReview | null;
  candidates: MemoryCandidate[];
  disabled?: boolean;
  onGenerate: () => void;
  onConfirm: (candidate: MemoryCandidate) => void;
  onReject: (candidate: MemoryCandidate) => void;
}) {
  return (
    <section className="panel child-memory-panel">
      <div className="child-section-header">
        <div>
          <span className="section-label">成长记忆候选</span>
          <p className="muted">确认后才进入长期家庭记忆。</p>
        </div>
        <Star size={18} />
      </div>
      {candidates.length === 0 ? (
        <button className="button button-secondary" type="button" onClick={onGenerate} disabled={disabled || !review}>
          生成候选
        </button>
      ) : null}
      {candidates.map((candidate) => (
        <article key={candidate.id} className="child-memory-candidate">
          <strong>{candidate.title}</strong>
          <p>{candidate.content}</p>
          <div className="button-row">
            <button className="button button-primary" type="button" onClick={() => onConfirm(candidate)} disabled={disabled}>
              <CheckCircle2 size={16} />
              确认记录
            </button>
            <button className="button button-secondary" type="button" onClick={() => onReject(candidate)} disabled={disabled}>
              <XCircle size={16} />
              不记录
            </button>
          </div>
        </article>
      ))}
    </section>
  );
}

function TopicIcon({ title }: { title: string }) {
  if (title.includes('睡')) return <Moon size={17} aria-hidden="true" />;
  if (title.includes('玩具')) return <Box size={17} aria-hidden="true" />;
  if (title.includes('吃')) return <Utensils size={17} aria-hidden="true" />;
  if (title.includes('屏幕')) return <Monitor size={17} aria-hidden="true" />;
  return <Flag size={17} aria-hidden="true" />;
}

function experimentDefaults(
  topic: ChildGrowthTopic | null,
  review: ChildRuleReview | null,
): ChildRuleExperimentRequest {
  const title = review?.tomorrowActionTitle ?? (topic ? `尝试：${topic.title}` : '');
  return {
    title,
    hypothesis: review?.summary ?? (topic ? `如果把“${topic.title}”做成稳定、可预期的小步骤，孩子会更容易接受。` : ''),
    strategySteps: review?.tomorrowActionSteps.length
      ? review.tomorrowActionSteps
      : topic
        ? [`提前说明 ${topic.title}`, '给出两个可接受选择', '完成后立即确认结果']
        : [],
    successSignal: topic ? '孩子抵触时间缩短，或能在提醒后完成规则。' : '',
    startDate: null,
    endDate: null,
    createdFromReviewId: review?.id ?? null,
  };
}

function normalizePlaybookRequest(request: ChildRulePlaybookRequest): ChildRulePlaybookRequest {
  return {
    ...request,
    title: request.title.trim(),
    goal: request.goal.trim(),
    scenario: nullableText(request.scenario),
    actionSteps: request.actionSteps.map((item) => item.trim()).filter(Boolean),
    scripts: request.scripts.map((item) => item.trim()).filter(Boolean),
    avoidances: request.avoidances.map((item) => item.trim()).filter(Boolean),
    fallbackSteps: request.fallbackSteps.map((item) => item.trim()).filter(Boolean),
    successSignal: request.successSignal.trim(),
    evidenceSummary: nullableText(request.evidenceSummary),
  };
}

function normalizeWeeklyReviewRequest(request: ChildWeeklyRuleReviewRequest): ChildWeeklyRuleReviewRequest {
  return {
    ...request,
    summary: request.summary.trim(),
    observedPatterns: request.observedPatterns.map((item) => item.trim()).filter(Boolean),
    whatWorked: request.whatWorked.map((item) => item.trim()).filter(Boolean),
    stuckPoints: request.stuckPoints.map((item) => item.trim()).filter(Boolean),
    possibleReasons: request.possibleReasons.map((item) => item.trim()).filter(Boolean),
    decisionReason: nullableText(request.decisionReason),
    nextWeekFocus: request.nextWeekFocus.trim(),
    nextActionTitle: request.nextActionTitle.trim(),
    nextActionSteps: request.nextActionSteps.map((item) => item.trim()).filter(Boolean),
  };
}

function playbookTaskRequest(playbook: ChildRulePlaybook, today: string): TaskRequest {
  return {
    title: `今晚：${playbook.actionSteps[0] ?? playbook.title}`,
    description: [
      `来自小小少年规则剧本：${playbook.title}`,
      `目标：${playbook.goal}`,
      playbook.scenario ? `触发：${playbook.scenario}` : null,
      playbook.scripts[0] ? `话术：${playbook.scripts[0]}` : null,
      playbook.fallbackSteps[0] ? `fallback：${playbook.fallbackSteps[0]}` : null,
      `成功信号：${playbook.successSignal}`,
    ]
      .filter(Boolean)
      .join('\n'),
    assignedMemberId: null,
    dueDate: today,
    dueTime: null,
    sourceType: 'manual',
    sourceId: null,
    sensitivityLevel: 'normal',
  };
}

function lines(value: string) {
  return value
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean);
}

function nullableText(value: string | null | undefined) {
  const trimmed = value?.trim();
  return trimmed ? trimmed : null;
}

function decisionLabel(decision: ChildRuleReview['decision']) {
  if (decision === 'continue') return '继续';
  if (decision === 'adjust') return '调整';
  if (decision === 'pause') return '暂停';
  if (decision === 'stabilize') return '稳定沉淀';
  return '未定';
}

function formatWeekRange(weekStart: string, weekEnd: string) {
  const start = weekStart.slice(5).replace('-', '/');
  const end = weekEnd.slice(5).replace('-', '/');
  return start + ' - ' + end;
}

function completedWeekStarts(timeZone: string | null | undefined) {
  const today = todayIsoInZone(timeZone);
  const [year, month, day] = today.split('-').map(Number);
  const localToday = new Date(year, month - 1, day);
  const daysSinceMonday = (localToday.getDay() + 6) % 7;
  localToday.setDate(localToday.getDate() - daysSinceMonday - 7);
  return Array.from({ length: 8 }, (_, index) => {
    const weekStart = new Date(localToday);
    weekStart.setDate(weekStart.getDate() - index * 7);
    return localDateIso(weekStart);
  });
}

function addDays(value: string, days: number) {
  const [year, month, day] = value.split('-').map(Number);
  return localDateIso(new Date(year, month - 1, day + days));
}

function localDateIso(value: Date) {
  const year = value.getFullYear();
  const month = String(value.getMonth() + 1).padStart(2, '0');
  const day = String(value.getDate()).padStart(2, '0');
  return year + '-' + month + '-' + day;
}

function shortTime(value: string) {
  try {
    return new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false }).format(
      new Date(value),
    );
  } catch {
    return '';
  }
}

function showError(fallback: string) {
  return (error: unknown) => {
    toast.error(error instanceof ApiException ? error.error.message : fallback);
  };
}
