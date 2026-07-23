'use client';

import type {
  AiSettings,
  ChildDecisionContext,
  ChildDecisionDraft,
  ChildDecisionSource,
  FamilyMember,
  TaskRequest,
} from '@family-os/types';
import { BookOpenCheck, Brain, CheckSquare2, HeartHandshake, Search, Sparkles } from 'lucide-react';
import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { TaskDraftConfirmPanel } from '@/components/tasks/TaskDraftConfirmPanel';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { ApiException } from '@/lib/api-client';
import { draftChildDecision, getChildDecisionContext } from '@/lib/child-api';
import { createTask } from '@/lib/tasks';

const sourceLabels: Record<ChildDecisionSource['sourceType'], string> = {
  rule_playbook: '规则剧本',
  rule_review: '规则复盘',
  regulation_review: '情绪共调',
  family_memory: '家庭记忆',
  task_feedback: '行动反馈',
};

export function ChildDecisionSearchPanel({
  childMemberId,
  members,
  aiSettings,
}: {
  childMemberId: number | null;
  members: FamilyMember[];
  aiSettings: AiSettings | undefined;
}) {
  const queryClient = useQueryClient();
  const [query, setQuery] = useState('');
  const [context, setContext] = useState<ChildDecisionContext | null>(null);
  const [draft, setDraft] = useState<ChildDecisionDraft | null>(null);

  const searchMutation = useMutation({
    mutationFn: (value: string) => getChildDecisionContext(childMemberId, value),
    onSuccess: (result) => {
      setContext(result);
      setDraft(null);
    },
    onError: showError('查找家庭经验失败'),
  });
  const draftMutation = useMutation({
    mutationFn: () => draftChildDecision({ childMemberId, query: context?.query ?? query.trim() }),
    onSuccess: setDraft,
    onError: showError('决策草稿生成失败'),
  });
  const taskMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      toast.success('下一步行动已加入任务清单');
      setDraft(null);
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
    },
    onError: showError('行动保存失败'),
  });

  function search() {
    const value = query.trim();
    if (!value || childMemberId == null) return;
    searchMutation.mutate(value);
  }

  const busy = searchMutation.isPending || draftMutation.isPending || taskMutation.isPending;
  const canDraft = context != null && context.sources.length > 0 && aiSettings?.cloudAllowed === true;

  return (
    <section className="child-decision-search" aria-labelledby="child-decision-search-title">
      <div className="child-decision-search-header">
        <div>
          <span className="section-label">关键时刻，找回经验</span>
          <h2 id="child-decision-search-title" className="panel-title">遇到类似情况？查找过去的方法</h2>
          <p className="muted">先看家庭自己的记录，再决定这次先做什么。</p>
        </div>
        <Brain size={20} aria-hidden="true" />
      </div>
      <div className="child-decision-search-row">
        <input
          className="input"
          value={query}
          maxLength={240}
          placeholder="例如：收玩具时又哭了，下一次先怎么做？"
          onChange={(event) => {
            setQuery(event.target.value);
            if (context && event.target.value.trim() !== context.query) setContext(null);
          }}
          onKeyDown={(event) => {
            if (event.key === 'Enter') search();
          }}
          disabled={busy || childMemberId == null}
        />
        <button className="button button-secondary" type="button" onClick={search} disabled={busy || !query.trim() || childMemberId == null}>
          <Search size={16} />
          {searchMutation.isPending ? '查找中' : '查找'}
        </button>
      </div>
      {aiSettings?.cloudAllowed === false ? <p className="child-decision-permission">云模型已关闭，仍可查看本地家庭经验；生成 AI 决策草稿前请在设置中开启。</p> : null}
      {context ? (
        <div className="child-decision-results">
          <div className="child-decision-results-header">
            <span className="section-label">找到 {context.sources.length} 条相关经验</span>
            {context.hasMore ? <span className="muted">已显示最相关的 8 条</span> : null}
          </div>
          {context.sources.length === 0 ? <p className="muted">还没有找到相近记录，可以换一种说法，或先记录这次发生了什么。</p> : null}
          {context.sources.length > 0 ? (
            <div className="child-decision-source-list">
              {context.sources.map((source) => <DecisionSourceRow key={`${source.sourceType}-${source.sourceId}`} source={source} />)}
            </div>
          ) : null}
          <div className="child-decision-actions">
            <button className="button button-primary" type="button" onClick={() => draftMutation.mutate()} disabled={busy || !canDraft}>
              <Sparkles size={16} />
              {draftMutation.isPending ? '整理决策中' : '生成下一步草稿'}
            </button>
            {!canDraft && context.sources.length > 0 && aiSettings?.cloudAllowed !== false ? <span className="muted">正在读取云模型权限...</span> : null}
          </div>
        </div>
      ) : null}
      {draft ? (
        <div className="child-decision-draft">
          <div className="child-decision-draft-header">
            <div>
              <span className="section-label">基于 {draft.sources.length} 条来源</span>
              <h3>这次可以先这样做</h3>
            </div>
            <span className="chip selected">置信度 {Math.round(draft.confidence * 100)}%</span>
          </div>
          <div className="child-decision-draft-grid">
            <DecisionList title="观察到的事实" items={draft.facts} />
            <DecisionList title="可能原因" items={draft.possibleReasons} />
          </div>
          <div className="child-decision-action-copy">
            <strong>{draft.taskDraft.title}</strong>
            <p>{draft.nextActionDescription}</p>
            <p><span>可以说：</span>{draft.suggestedWords}</p>
            <p><span>观察：</span>{draft.observation}</p>
          </div>
          {draft.clarificationQuestion ? <p className="notice">还需要补充：{draft.clarificationQuestion}</p> : null}
          <TaskDraftConfirmPanel
            draft={draft.taskDraft}
            members={members}
            disabled={busy}
            onCancel={() => setDraft(null)}
            onConfirm={(request) => taskMutation.mutateAsync(request)}
          />
        </div>
      ) : null}
    </section>
  );
}

function DecisionSourceRow({ source }: { source: ChildDecisionSource }) {
  const Icon = source.sourceType === 'regulation_review' ? HeartHandshake
    : source.sourceType === 'family_memory' ? BookOpenCheck
      : source.sourceType === 'task_feedback' ? CheckSquare2 : Brain;
  return (
    <article className="child-decision-source">
      <div className="child-decision-source-icon"><Icon size={16} aria-hidden="true" /></div>
      <div>
        <div className="child-decision-source-title">
          <strong>{source.title}</strong>
          <span className="chip">{sourceLabels[source.sourceType]}</span>
          <span className="chip">{sensitivityLabel(source.sensitivityLevel)}</span>
        </div>
        <p>{source.excerpt || '这条记录没有摘要。'}</p>
        <small>{source.occurredDate ?? '未标记日期'} · {source.matchedReason}</small>
      </div>
    </article>
  );
}

function DecisionList({ title, items }: { title: string; items: string[] }) {
  return (
    <div className="child-decision-list">
      <span className="section-label">{title}</span>
      {items.length > 0 ? <ul>{items.map((item) => <li key={item}>{item}</li>)}</ul> : <p className="muted">暂时没有足够信息。</p>}
    </div>
  );
}

function showError(fallback: string) {
  return (error: unknown) => {
    const message = error instanceof ApiException ? error.message : fallback;
    toast.error(message);
  };
}
