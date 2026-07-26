'use client';

import type {
  AiSettings,
  ChildDecisionContext,
  ChildDecisionDraft,
  ChildDecisionDraftRequest,
  ChildDecisionReplay,
  ChildDecisionSource,
  FamilyMember,
  TaskAdjustmentReason,
  TaskRequest,
} from '@family-os/types';
import { BookOpenCheck, Brain, CheckSquare2, HeartHandshake, Search, SlidersHorizontal, Sparkles } from 'lucide-react';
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

const adjustmentReasonLabels: Record<TaskAdjustmentReason, string> = {
  child_response: '孩子反应和预期不同',
  parent_sustainability: '家长难以持续执行',
  timing: '时机需要调整',
  too_complex: '行动步骤太复杂',
  new_context: '这次出现了新情况',
  not_executed: '上次没有执行',
  other: '其他原因',
};

const helpfulnessLabels = {
  helpful: '有帮助',
  partly_helpful: '部分有帮助',
  not_helpful: '没帮助',
} as const;

const childResponseLabels = {
  positive: '孩子反应更平稳',
  mixed: '孩子反应有好有坏',
  no_change: '暂时没有明显变化',
  worse: '孩子反应更强烈',
  not_observed: '没有观察到',
} as const;

const parentJudgmentLabels = {
  sustainable: '家长觉得可以持续',
  needs_adjustment: '家长觉得需要调整',
  not_sustainable: '家长觉得难以持续',
  not_sure: '家长还不确定',
} as const;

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
  const [adjustingSessionId, setAdjustingSessionId] = useState<number | null>(null);
  const [adjustmentReason, setAdjustmentReason] = useState<TaskAdjustmentReason | ''>('');
  const [adjustmentObservation, setAdjustmentObservation] = useState('');

  const searchMutation = useMutation({
    mutationFn: (value: string) => getChildDecisionContext(childMemberId, value),
    onSuccess: (result) => {
      setContext(result);
      setDraft(null);
      resetAdjustment();
    },
    onError: showError('查找家庭经验失败'),
  });
  const draftMutation = useMutation({
    mutationFn: (request: ChildDecisionDraftRequest) => draftChildDecision(request),
    onSuccess: (result) => {
      setDraft(result);
      resetAdjustment();
    },
    onError: showError('决策草稿生成失败'),
  });
  const taskMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      toast.success('下一步行动已加入任务清单');
      setDraft(null);
      if (context) searchMutation.mutate(context.query);
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
    },
    onError: showError('行动保存失败'),
  });

  function resetAdjustment() {
    setAdjustingSessionId(null);
    setAdjustmentReason('');
    setAdjustmentObservation('');
  }

  function search() {
    const value = query.trim();
    if (!value || childMemberId == null) return;
    searchMutation.mutate(value);
  }

  function requestDraft(
    decisionMode: 'continue' | 'adjust',
    previousDecisionSessionId: number | null = null,
  ) {
    if (!context) return;
    draftMutation.mutate({
      childMemberId,
      query: context.query,
      decisionMode,
      previousDecisionSessionId,
      adjustmentReason: decisionMode === 'adjust' ? adjustmentReason || null : null,
      adjustmentObservation: decisionMode === 'adjust' ? adjustmentObservation.trim() || null : null,
    });
  }

  const busy = searchMutation.isPending || draftMutation.isPending || taskMutation.isPending;
  const canDraft = context != null && aiSettings?.cloudAllowed === true;
  const isReplayDraft = draft?.taskDraft.decisionContext?.previousDecisionSessionId != null;

  return (
    <section className="child-decision-search" aria-labelledby="child-decision-search-title">
      <div className="child-decision-search-header">
        <div>
          <span className="section-label">关键时刻，找回经验</span>
          <h2 id="child-decision-search-title" className="panel-title">遇到类似情况？查找过去的方法</h2>
          <p className="muted">先看家庭自己的记录和上次结果，再决定这次继续还是调整。</p>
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
            if (context && event.target.value.trim() !== context.query) {
              setContext(null);
              setDraft(null);
              resetAdjustment();
            }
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
            <span className="section-label">最接近的方法</span>
            <span className="muted">
              {context.sources.length > 0 ? `${context.sources.length} 条来源` : '暂时没有匹配来源'}
              {context.hasMore ? ' · 已显示最相关的 8 条' : ''}
            </span>
          </div>
          {context.sources.length > 0 ? (
            <div className="child-decision-source-list">
              {context.sources.map((source) => <DecisionSourceRow key={`${source.sourceType}-${source.sourceId}`} source={source} />)}
            </div>
          ) : <p className="child-decision-empty">还没有找到相近记录。你仍可以基于这次描述生成一个证据有限的新行动草稿。</p>}

          <div className="child-decision-replay-section">
            <div className="child-decision-results-header">
              <span className="section-label">上次行动</span>
              <span className="muted">最多显示 3 条相似经验</span>
            </div>
            {context.previousDecisions.length > 0 ? (
              <div className="child-decision-replay-list">
                {context.previousDecisions.map((replay) => (
                  <DecisionReplayRow
                    key={replay.decisionSessionId}
                    replay={replay}
                    busy={busy}
                    adjusting={adjustingSessionId === replay.decisionSessionId}
                    adjustmentReason={adjustmentReason}
                    adjustmentObservation={adjustmentObservation}
                    onContinue={() => requestDraft('continue', replay.decisionSessionId)}
                    onStartAdjust={() => {
                      setAdjustingSessionId(replay.decisionSessionId);
                      setAdjustmentReason(replay.actionStatus === 'skipped' ? 'not_executed' : '');
                      setAdjustmentObservation('');
                    }}
                    onCancelAdjust={resetAdjustment}
                    onReasonChange={setAdjustmentReason}
                    onObservationChange={setAdjustmentObservation}
                    onAdjust={() => requestDraft('adjust', replay.decisionSessionId)}
                  />
                ))}
              </div>
            ) : <p className="child-decision-empty">还没有可回放的历史行动。确认这次任务并留下反馈后，下次会在这里看到结果。</p>}
          </div>

          <div className="child-decision-actions">
            <button className="button button-primary" type="button" onClick={() => requestDraft('continue')} disabled={busy || !canDraft}>
              <Sparkles size={16} />
              {draftMutation.isPending ? '整理决策中' : '生成新的行动草稿'}
            </button>
            {!canDraft && aiSettings?.cloudAllowed !== false ? <span className="muted">正在读取云模型权限...</span> : null}
          </div>
        </div>
      ) : null}
      {draft ? (
        <div className="child-decision-draft">
          <div className="child-decision-draft-header">
            <div>
              <span className="section-label">
                {isReplayDraft ? '基于上次行动重新整理' : `基于 ${draft.sources.length} 条来源`}
              </span>
              <h3>{isReplayDraft && draft.taskDraft.decisionContext?.decisionMode === 'adjust' ? '基于上次行动调整' : '这次可以先这样做'}</h3>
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

function DecisionReplayRow({
  replay,
  busy,
  adjusting,
  adjustmentReason,
  adjustmentObservation,
  onContinue,
  onStartAdjust,
  onCancelAdjust,
  onReasonChange,
  onObservationChange,
  onAdjust,
}: {
  replay: ChildDecisionReplay;
  busy: boolean;
  adjusting: boolean;
  adjustmentReason: TaskAdjustmentReason | '';
  adjustmentObservation: string;
  onContinue: () => void;
  onStartAdjust: () => void;
  onCancelAdjust: () => void;
  onReasonChange: (value: TaskAdjustmentReason | '') => void;
  onObservationChange: (value: string) => void;
  onAdjust: () => void;
}) {
  const outcome = replay.outcomeFeedback;
  const statusLabel = replay.actionStatus === 'skipped' ? '上次未执行' : replay.actionStatus === 'done' ? '已执行' : '待执行';
  return (
    <article className="child-decision-replay">
      <div className="child-decision-replay-heading">
        <div>
          <span className="section-label">{replay.occurredDate ?? '未标记日期'} · {replay.matchedReason}</span>
          <strong>{replay.actionTitle}</strong>
        </div>
        <span className={`chip ${replay.actionStatus === 'skipped' ? 'warning' : 'selected'}`}>{statusLabel}</span>
      </div>
      <div className="child-decision-outcome">
        {outcome?.helpfulness ? <span><b>结果</b>{helpfulnessLabels[outcome.helpfulness]}</span> : null}
        {outcome?.childResponse ? <span><b>孩子反应</b>{childResponseLabels[outcome.childResponse]}</span> : null}
        {outcome?.parentJudgment ? <span><b>家长判断</b>{parentJudgmentLabels[outcome.parentJudgment]}</span> : null}
        {replay.feedbackNote ? <span><b>反馈</b>{replay.feedbackNote}</span> : null}
        {!outcome && !replay.feedbackNote ? <span><b>结果</b>{replay.actionStatus === 'skipped' ? '未执行，不能判断方法是否有效' : replay.feedbackScore ? `旧反馈 ${replay.feedbackScore}/5` : '还没有结果反馈'}</span> : null}
      </div>
      <details className="child-decision-evidence">
        <summary>查看 {replay.sources.length} 条支撑来源</summary>
        <div className="child-decision-source-list">
          {replay.sources.map((source) => <DecisionSourceRow key={`${source.sourceType}-${source.sourceId}`} source={source} />)}
        </div>
      </details>
      <div className="child-decision-replay-actions">
        <button className="button button-soft" type="button" onClick={onContinue} disabled={busy}>
          <Sparkles size={15} />
          继续使用
        </button>
        <button className="button button-secondary" type="button" onClick={onStartAdjust} disabled={busy}>
          <SlidersHorizontal size={15} />
          基于新情况调整
        </button>
      </div>
      {adjusting ? (
        <div className="child-decision-adjustment">
          <label className="field">
            <span>为什么需要调整</span>
            <select className="select" value={adjustmentReason} onChange={(event) => onReasonChange(event.target.value as TaskAdjustmentReason | '')}>
              <option value="">请选择原因</option>
              {(Object.entries(adjustmentReasonLabels) as [TaskAdjustmentReason, string][]).map(([value, label]) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>补充一句新观察（可选）</span>
            <input
              className="input"
              value={adjustmentObservation}
              maxLength={500}
              placeholder="例如：今天是在晚饭后，孩子已经很累"
              onChange={(event) => onObservationChange(event.target.value)}
            />
          </label>
          <div className="child-decision-replay-actions">
            <button className="button button-secondary" type="button" onClick={onCancelAdjust}>取消</button>
            <button className="button button-primary" type="button" onClick={onAdjust} disabled={busy || !adjustmentReason}>
              生成调整草稿
            </button>
          </div>
        </div>
      ) : null}
    </article>
  );
}

function DecisionSourceRow({ source }: { source: ChildDecisionSource }) {
  const Icon = source.sourceType === 'regulation_review' ? HeartHandshake
    : source.sourceType === 'family_memory' ? BookOpenCheck
      : source.sourceType === 'task_feedback' ? CheckSquare2 : Brain;
  return (
    <details className="child-decision-source">
      <summary>
        <span className="child-decision-source-icon"><Icon size={16} aria-hidden="true" /></span>
        <span>
          <span className="child-decision-source-title">
            <strong>{source.title}</strong>
            <span className="chip">{sourceLabels[source.sourceType]}</span>
            <span className="chip">{sensitivityLabel(source.sensitivityLevel)}</span>
          </span>
          <small>{source.occurredDate ?? '未标记日期'} · {source.matchedReason}</small>
        </span>
      </summary>
      <p>{source.excerpt || '这条记录没有摘要。'}</p>
    </details>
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
