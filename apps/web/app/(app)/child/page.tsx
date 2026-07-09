'use client';

import type {
  AiSettings,
  ChildEntryDraft,
  ChildGrowthEntry,
  ChildGrowthTopic,
  ChildHomeInsight,
  ChildRuleExperiment,
  ChildRuleExperimentRequest,
  ChildRuleReview,
  ChildTopicFacts,
  ChildTopicRequest,
  FamilyMemory,
  FamilyMember,
  MemoryCandidate,
  TaskDraft,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Archive,
  CalendarDays,
  CheckCircle2,
  Cloud,
  Flag,
  Lightbulb,
  PauseCircle,
  Plus,
  RefreshCw,
  Send,
  Sparkles,
  Star,
  Target,
  XCircle,
} from 'lucide-react';
import Link from 'next/link';
import type { ReactNode } from 'react';
import { useEffect, useMemo, useState } from 'react';
import { toast } from 'sonner';
import { ChildGrowthEntryForm } from '@/components/child/ChildGrowthEntryForm';
import { TaskDraftConfirmPanel } from '@/components/tasks/TaskDraftConfirmPanel';
import { ApiException, api } from '@/lib/api-client';
import {
  archiveChildTopic,
  createChildEntry,
  createChildExperiment,
  createChildReview,
  createChildTopic,
  createMemoryCandidatesFromChildReview,
  draftTaskFromChildReview,
  draftChildEntryFromText,
  getChildTopicFacts,
  getCurrentChildExperiment,
  getChildHomeInsight,
  getLatestChildReview,
  listChildEntries,
  listChildTopics,
  pauseChildExperiment,
  completeChildExperiment,
} from '@/lib/child-api';
import { createTask } from '@/lib/tasks';

const defaultTopicTitles = ['睡前规则', '玩具收纳', '吃饭规则', '屏幕时间'];

export default function ChildPage() {
  const queryClient = useQueryClient();
  const [activeTopicId, setActiveTopicId] = useState<number | null>(null);
  const [showEntryForm, setShowEntryForm] = useState(false);
  const [draft, setDraft] = useState<TaskDraft | null>(null);
  const [entryDraft, setEntryDraft] = useState<ChildEntryDraft | null>(null);
  const [createdCandidates, setCreatedCandidates] = useState<MemoryCandidate[]>([]);

  const { data: members = [] } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const childMember = members.find((member) => member.role === 'child') ?? null;
  const { data: topics = [], isLoading: topicsLoading } = useQuery<ChildGrowthTopic[]>({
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

  const { data: entries = [], isLoading: entriesLoading } = useQuery<ChildGrowthEntry[]>({
    queryKey: ['childEntries', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve([]) : listChildEntries({ topicId: selectedTopicId })),
  });
  const { data: review = null, isLoading: reviewLoading } = useQuery<ChildRuleReview | null>({
    queryKey: ['childReview', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getLatestChildReview(selectedTopicId)),
  });
  const { data: currentExperiment = null } = useQuery<ChildRuleExperiment | null>({
    queryKey: ['childExperiment', selectedTopicId],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getCurrentChildExperiment(selectedTopicId)),
  });
  const { data: facts = null } = useQuery<ChildTopicFacts | null>({
    queryKey: ['childFacts', selectedTopicId, 7],
    queryFn: () => (selectedTopicId == null ? Promise.resolve(null) : getChildTopicFacts(selectedTopicId, 7)),
  });
  const { data: aiSettings } = useQuery<AiSettings>({
    queryKey: ['ai-settings'],
    queryFn: () => api.get<AiSettings>('/ai/settings'),
  });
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
    entryDraftMutation.isPending ||
    reviewMutation.isPending ||
    draftMutation.isPending ||
    createTaskMutation.isPending ||
    memoryMutation.isPending ||
    confirmMemoryMutation.isPending ||
    rejectMemoryMutation.isPending;

  return (
    <div className="child-workbench">
      <header className="child-header">
        <div>
          <h1 className="page-title">小小少年</h1>
          <p className="muted">2 岁 · 规则建立</p>
        </div>
        <div className="header-actions">
          <button
            className="button button-secondary"
            type="button"
            onClick={() => selectedTopicId && reviewMutation.mutate(selectedTopicId)}
            disabled={!selectedTopicId || entries.length === 0 || reviewMutation.isPending}
          >
            <Sparkles size={16} />
            {reviewMutation.isPending ? '复盘中' : '生成复盘'}
          </button>
          <button
            className="button button-primary"
            type="button"
            onClick={() => setShowEntryForm((value) => !value)}
            disabled={!selectedTopicId}
          >
            <Plus size={16} />
            添加记录
          </button>
        </div>
      </header>

      <div className="child-layout">
        <aside className="child-topic-panel">
          <div className="child-section-header">
            <div>
              <span className="section-label">规则主题</span>
              <p className="muted">先聚焦一个规则。</p>
            </div>
          </div>
          {topicsLoading ? <p className="muted">正在读取主题...</p> : null}
          <div className="child-topic-list">
            {topics.map((topic) => (
              <button
                key={topic.id}
                className={`child-topic-item ${activeTopic?.id === topic.id ? 'active' : ''}`}
                type="button"
                onClick={() => {
                  setActiveTopicId(topic.id);
                  setDraft(null);
                  setEntryDraft(null);
                  setCreatedCandidates([]);
                }}
              >
                <span>{topicIcon(topic.title)}</span>
                <span>
                  <strong>{topic.title}</strong>
                  <small>{topic.description || '规则建立'}</small>
                </span>
              </button>
            ))}
          </div>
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
              <span className="section-label">{activeTopic ? `${activeTopic.title} · 今日记录` : '今日记录'}</span>
              <h2 className="panel-title">{entries.length > 0 ? `共 ${entries.length} 条` : '还没有记录'}</h2>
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

          <QuickCapturePanel
            topic={activeTopic}
            disabled={busy}
            isDrafting={entryDraftMutation.isPending}
            draft={entryDraft}
            onDraft={(topicId, text) => entryDraftMutation.mutateAsync({ topicId, text })}
          />

          {showEntryForm && activeTopic ? (
            <ChildGrowthEntryForm
              topicId={activeTopic.id}
              defaultRuleName={activeTopic.title}
              draftSeed={entryDraft?.draft ?? null}
              disabled={busy}
              onSubmit={(request) => createEntryMutation.mutateAsync(request)}
            />
          ) : null}

          <EntryTimeline entries={entries} loading={entriesLoading} />
        </main>

        <aside className="child-ai-panel">
          <ChildFactsPanel facts={facts} />
          <ChildReviewPanel
            activeTopic={activeTopic}
            review={review}
            insight={insight}
            loading={reviewLoading}
            disabled={busy}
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
          <AiPermissionPanel settings={aiSettings} />
        </aside>
      </div>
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
            <span className="section-label">当前规则实验</span>
            <h2 className="panel-title">{experiment.title}</h2>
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

function QuickCapturePanel({
  topic,
  disabled,
  isDrafting,
  draft,
  onDraft,
}: {
  topic: ChildGrowthTopic | null;
  disabled?: boolean;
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
          disabled={!canDraft}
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

function ChildFactsPanel({ facts }: { facts: ChildTopicFacts | null }) {
  return (
    <section className="panel child-facts-panel">
      <div className="child-section-header">
        <div>
          <span className="section-label">关键事实</span>
          <h2 className="panel-title">最近 7 天</h2>
        </div>
        <CheckCircle2 size={18} />
      </div>
      {!facts ? (
        <p className="muted">选择一个规则主题后查看事实。</p>
      ) : (
        <>
          <FactGroup title="近期模式" items={facts.patterns} />
          <FactGroup title="有效做法" items={facts.workedResponses} />
          <FactGroup title="卡点" items={facts.stuckPoints} />
          {facts.taskFeedback.length > 0 ? (
            <div className="child-fact-feedback">
              <strong>任务反馈</strong>
              {facts.taskFeedback.slice(0, 3).map((task) => (
                <span key={task.id}>
                  {task.status} · {task.feedbackScore ?? '-'} 分{task.feedbackNote ? ` · ${task.feedbackNote}` : ''}
                </span>
              ))}
            </div>
          ) : null}
        </>
      )}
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

function EntryTimeline({ entries, loading }: { entries: ChildGrowthEntry[]; loading: boolean }) {
  if (loading) {
    return <div className="task-skeleton-row" />;
  }
  if (entries.length === 0) {
    return (
      <div className="task-empty">
        <Lightbulb size={19} />
        <span>记录一次真实规则事件，晚上再生成复盘。</span>
      </div>
    );
  }
  return (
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
  );
}

function ChildReviewPanel({
  activeTopic,
  review,
  insight,
  loading,
  disabled,
  onCreateReview,
  onDraftTask,
}: {
  activeTopic: ChildGrowthTopic | null;
  review: ChildRuleReview | null;
  insight: ChildHomeInsight | null | undefined;
  loading: boolean;
  disabled?: boolean;
  onCreateReview: () => void;
  onDraftTask: () => void;
}) {
  return (
    <section className="panel child-review-panel">
      <div className="child-section-header">
        <div>
          <span className="section-label">AI 复盘</span>
          <h2 className="panel-title">基于今日记录</h2>
        </div>
        <button className="button button-secondary icon-button" type="button" onClick={onCreateReview} disabled={disabled || !activeTopic}>
          <RefreshCw size={15} />
        </button>
      </div>
      {loading ? <p className="muted">正在读取复盘...</p> : null}
      {!loading && !review ? (
        <div className="task-empty">
          <Sparkles size={18} />
          <span>{insight?.prompt || '保存记录后生成一次规则复盘。'}</span>
        </div>
      ) : null}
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
              <span className="section-label">明日行动</span>
              <h3>{review.tomorrowActionTitle}</h3>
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

function AiPermissionPanel({ settings }: { settings: AiSettings | undefined }) {
  return (
    <section className="child-ai-footnote">
      <Cloud size={15} />
      <span>
        云端 AI {settings?.cloudAllowed ? '已开启' : '已关闭'} · 提供方：
        {settings?.provider === 'deepseek' || !settings?.provider ? 'DeepSeek' : settings.provider}
      </span>
      <Link href="/settings">设置</Link>
    </section>
  );
}

function topicIcon(title: string) {
  if (title.includes('睡')) return '☾';
  if (title.includes('玩具')) return '▣';
  if (title.includes('吃')) return '◌';
  if (title.includes('屏幕')) return '▭';
  return '•';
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

function decisionLabel(decision: ChildRuleReview['decision']) {
  if (decision === 'continue') return '继续';
  if (decision === 'adjust') return '调整';
  if (decision === 'pause') return '暂停';
  return '未定';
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
