'use client';

import type {
  AiSuggestion,
  AiSummaryMeta,
  ApiError,
  DailySummaryOutput,
  FamilyMember,
  FamilyTask,
  MemoryCandidate,
  SummaryView,
  TaskDraft,
  TaskRequest,
} from '@family-os/types';
import { AlertTriangle, CheckCircle2, ClipboardList, Copy, PenLine, RefreshCw, Sparkles } from 'lucide-react';
import Link from 'next/link';
import { toast } from 'sonner';
import { TaskDraftConfirmPanel } from '@/components/tasks/TaskDraftConfirmPanel';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { ApiException } from '@/lib/api-client';

type PanelState =
  | { kind: 'empty' }
  | { kind: 'loading' }
  | { kind: 'failed'; title: string; error: ApiError }
  | { kind: 'stale'; view: SummaryView; output: DailySummaryOutput }
  | { kind: 'ready'; view: SummaryView; output: DailySummaryOutput };

function deriveState(
  view: SummaryView | undefined,
  readError: unknown,
  generationError: unknown,
  isGenerating: boolean,
): PanelState {
  if (isGenerating && !view?.summary) {
    return { kind: 'loading' };
  }
  if (readError) {
    return {
      kind: 'failed',
      title: '读取失败',
      error: toApiError(readError, '读取失败'),
    };
  }
  if (!view?.summary) {
    if (generationError) {
      return {
        kind: 'failed',
        title: '生成失败',
        error: toApiError(generationError, '生成失败'),
      };
    }
    return { kind: 'empty' };
  }
  return view.stale
    ? { kind: 'stale', view, output: view.summary }
    : { kind: 'ready', view, output: view.summary };
}

export function AiSummaryPanel({
  reading,
  onRead,
  onRetryJournals,
  canGenerate,
  view,
  error,
  generationError,
  isGenerating,
  isLoadingJournals,
  journalCount,
  aiEligibleJournalCount,
  journalDate,
  onGenerate,
  members,
  sourceTask,
  taskDraft,
  isDraftingTask,
  isCreatingTask,
  onDraftTask,
  onCancelTaskDraft,
  onConfirmTaskDraft,
}: {
  reading: boolean;
  onRead: () => void;
  onRetryJournals: () => void;
  canGenerate: boolean;
  view: SummaryView | undefined;
  error: unknown;
  generationError?: unknown;
  isGenerating: boolean;
  isLoadingJournals?: boolean;
  journalCount?: number;
  aiEligibleJournalCount?: number;
  journalDate: string;
  onGenerate: () => void;
  members: FamilyMember[];
  sourceTask: FamilyTask | null;
  taskDraft: TaskDraft | null;
  isDraftingTask: boolean;
  isCreatingTask: boolean;
  onDraftTask: (suggestionId: number) => void;
  onCancelTaskDraft: () => void;
  onConfirmTaskDraft: (request: TaskRequest) => Promise<unknown>;
}) {
  const state = deriveState(view, error, generationError, isGenerating);
  const generationApiError = generationError && view?.summary && !isGenerating ? toApiError(generationError, '生成失败') : null;

  if (reading) return <section className="panel" role="status">正在读取总结…</section>;
  if (!isLoadingJournals && journalCount === undefined && !error && !view?.summary) {
    return <section className="panel state-box">记录读取失败
      <button className="button button-secondary" type="button" onClick={onRetryJournals}>重试读取记录</button>
    </section>;
  }

  if (state.kind === 'loading') {
    return (
      <section className="panel state-box">
        <Sparkles size={24} />
        <p>正在生成总结，通常需要 10-30 秒。</p>
      </section>
    );
  }

  if (state.kind === 'failed') {
    return (
      <section className="panel state-box failed">
        <AlertTriangle size={24} />
        <p>
          {state.title}：{state.error.message}
        </p>
        {state.error.retryable ? (
          <button className="button button-secondary" type="button" onClick={error ? onRead : onGenerate} disabled={!error && !canGenerate}>
            <RefreshCw size={16} />
            {error ? '重试' : '重新生成'}
          </button>
        ) : null}
      </section>
    );
  }

  if (state.kind === 'empty') {
    if (isLoadingJournals) {
      return (
        <section className="panel state-box">
          <Sparkles size={24} />
          <p>正在检查这一天是否已有记录…</p>
        </section>
      );
    }
    if (journalCount === 0) {
      return (
        <section className="panel state-box">
          <PenLine size={24} />
          <p>这一天还没有记录。先写一条记录，再回来生成总结。</p>
          <Link className="button button-primary" href={`/journal?date=${journalDate}`}>
            <PenLine size={17} />
            去记录
          </Link>
        </section>
      );
    }
    if (journalCount && aiEligibleJournalCount === 0) {
      return (
        <section className="panel state-box">
          <AlertTriangle size={24} />
          <p>这一天的记录都未允许 AI 分析。可以回到记录页调整权限，或保留为仅记录。</p>
          <Link className="button button-secondary" href={`/journal?date=${journalDate}`}>
            <PenLine size={17} />
            去记录页
          </Link>
        </section>
      );
    }
    return (
      <section className="panel state-box">
        <Sparkles size={24} />
        <p>这一天已有 {journalCount} 条记录。</p>
        <button className="button button-primary" type="button" onClick={onGenerate} disabled={!canGenerate}>
          <Sparkles size={17} />
          生成总结
        </button>
      </section>
    );
  }

  return (
    <div className="page-stack">
      {generationApiError ? (
        <div className="notice failed">
          <AlertTriangle size={17} />
          <span>重新生成失败：{generationApiError.message}</span>
        </div>
      ) : null}
      {isGenerating ? (
        <div className="notice">
          <Sparkles size={17} />
          <span>正在重新生成，当前页面先保留上一版总结。</span>
        </div>
      ) : null}
      {state.kind === 'stale' ? (
        <div className="notice">
          <AlertTriangle size={17} />
          <span>记录已更新，建议重新生成。</span>
        </div>
      ) : null}
      <SummaryBody
        stale={state.kind === 'stale'}
        output={state.output}
        meta={state.view.meta}
        candidates={state.view.candidates}
        suggestion={state.view.suggestion}
        members={members}
        sourceTask={sourceTask}
        taskDraft={taskDraft}
        canGenerate={canGenerate && generationApiError?.retryable !== false}
        onGenerate={onGenerate}
        isGenerating={isGenerating}
        isDraftingTask={isDraftingTask}
        isCreatingTask={isCreatingTask}
        onDraftTask={onDraftTask}
        onCancelTaskDraft={onCancelTaskDraft}
        onConfirmTaskDraft={onConfirmTaskDraft}
      />
    </div>
  );
}

function toApiError(error: unknown, fallbackMessage: string): ApiError {
  return error instanceof ApiException
    ? error.error
    : { code: 'UNKNOWN', message: fallbackMessage, retryable: true };
}

function SummaryBody({
  stale,
  output,
  meta,
  candidates,
  suggestion,
  members,
  sourceTask,
  taskDraft,
  canGenerate,
  onGenerate,
  isGenerating,
  isDraftingTask,
  isCreatingTask,
  onDraftTask,
  onCancelTaskDraft,
  onConfirmTaskDraft,
}: {
  stale: boolean;
  output: DailySummaryOutput;
  meta: AiSummaryMeta | null;
  candidates: MemoryCandidate[];
  suggestion: AiSuggestion | null;
  members: FamilyMember[];
  sourceTask: FamilyTask | null;
  taskDraft: TaskDraft | null;
  canGenerate: boolean;
  onGenerate: () => void;
  isGenerating: boolean;
  isDraftingTask: boolean;
  isCreatingTask: boolean;
  onDraftTask: (suggestionId: number) => void;
  onCancelTaskDraft: () => void;
  onConfirmTaskDraft: (request: TaskRequest) => Promise<unknown>;
}) {
  const steps = output.tomorrowAction.steps ?? [];
  const positiveSignals = output.positiveSignals ?? [];
  const attentionPoints = output.attentionPoints ?? [];
  const riskFlags = output.riskFlags ?? [];
  const safeCandidates = candidates ?? [];
  const canDraftTask = suggestion !== null && !sourceTask;

  async function copyWords() {
    if (!output.tomorrowAction.suggestedWords) {
      return;
    }
    await navigator.clipboard.writeText(output.tomorrowAction.suggestedWords);
    toast.success('话术已复制');
  }

  return (
    <div className="grid-two">
      <div className="page-stack">
        <section className="panel action-panel">
          <div className="page-header">
            <span className="section-label">明日一个行动</span>
            <div className="button-row">
              {canDraftTask ? (
                <button
                  className="button button-soft"
                  type="button"
                  onClick={() => onDraftTask(suggestion.id)}
                  disabled={isGenerating || isDraftingTask || isCreatingTask || taskDraft !== null}
                >
                  <ClipboardList size={16} />
                  {isDraftingTask ? '整理中' : '转为今日任务'}
                </button>
              ) : null}
              <button className="button button-secondary" type="button" onClick={onGenerate} disabled={isGenerating || !canGenerate}>
                <RefreshCw size={16} />
                {isGenerating ? '生成中' : '重新生成'}
              </button>
            </div>
          </div>
          <h2 className="action-title">{output.tomorrowAction.title}</h2>
          {output.tomorrowAction.reason ? <p>{output.tomorrowAction.reason}</p> : null}
          {steps.length > 0 ? (
            <ul className="list">
              {steps.map((step, index) => (
                <li key={`${step}-${index}`}>{step}</li>
              ))}
            </ul>
          ) : null}
          {output.tomorrowAction.suggestedWords ? (
            <div className="quote">
              「{output.tomorrowAction.suggestedWords}」
              <button className="button button-secondary" type="button" onClick={copyWords}>
                <Copy size={16} />
                复制话术
              </button>
            </div>
          ) : null}
          {sourceTask ? (
            <div className="notice success">
              <CheckCircle2 size={17} />
              <span>已转为任务：{sourceTask.title}</span>
              <Link className="button button-secondary" href="/tasks">
                查看任务
              </Link>
            </div>
          ) : null}
        </section>

        {taskDraft ? (
          <TaskDraftConfirmPanel
            draft={taskDraft}
            members={members}
            disabled={isCreatingTask || isDraftingTask}
            onCancel={onCancelTaskDraft}
            onConfirm={onConfirmTaskDraft}
          />
        ) : null}

        <section className="panel">
          <h2 className="panel-title">家庭总结</h2>
          <p>{output.summary}</p>
          <ListBlock title="值得肯定" items={positiveSignals} positive />
          <ListBlock title="需要注意" items={attentionPoints} />
        </section>

        {riskFlags.length > 0 ? (
          <section className="panel" style={{ borderColor: 'rgba(159, 106, 19, 0.32)' }}>
            <h2 className="panel-title" style={{ color: 'var(--warning)' }}>
              风险提醒
            </h2>
            {riskFlags.map((risk, index) => (
              <p key={`${risk.message}-${index}`}>
                {risk.message} <span className="muted">（{risk.boundary}）</span>
              </p>
            ))}
          </section>
        ) : null}
      </div>

      <aside className="page-stack">
        <section className="panel">
          <h2 className="panel-title">{safeCandidates.length} 条记忆候选待确认</h2>
          <div className="candidate-list">
            {safeCandidates.length === 0 ? <p className="muted">没有新的记忆候选。</p> : null}
            {safeCandidates.slice(0, 3).map((candidate) => (
              <div key={candidate.id} className="card">
                {candidate.sensitivityLevel === 'sensitive' ? (
                  <Link href="/memory">敏感内容已折叠，前往审阅</Link>
                ) : (
                  <>
                    <strong>{candidate.title}</strong>
                    <p className="muted">{candidate.reason}</p>
                  </>
                )}
                <span className={`chip ${candidate.sensitivityLevel === 'sensitive' ? 'warning' : ''}`}>
                  {sensitivityLabel(candidate.sensitivityLevel)}
                </span>
              </div>
            ))}
          </div>
        </section>
        <section className="panel">
          <span className="section-label">状态</span>
          <p>
            {stale ? '这份总结基于更新前的记录。' : <><CheckCircle2 size={16} color="var(--primary)" /> 已按当前记录生成。</>}
          </p>
          {meta ? (
            <div className="meta-list" aria-label="AI 总结生成信息">
              <MetaRow label="模型" value={`${formatProvider(meta.modelProvider)} · ${meta.modelName}`} />
              <MetaRow label="Prompt" value={meta.promptVersion} />
              <MetaRow label="更新" value={formatDateTime(meta.updatedAt)} />
            </div>
          ) : null}
        </section>
      </aside>
    </div>
  );
}

function MetaRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="meta-row">
      <span>{label}</span>
      <strong>{value}</strong>
    </div>
  );
}

function formatProvider(value: string) {
  return value === 'deepseek' ? 'DeepSeek' : value;
}

function formatDateTime(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value));
}

function ListBlock({ title, items, positive }: { title: string; items: string[]; positive?: boolean }) {
  const safeItems = items ?? [];
  if (safeItems.length === 0) {
    return null;
  }
  return (
    <div style={{ marginTop: 14 }}>
      <span className="section-label" style={{ color: positive ? 'var(--accent)' : undefined }}>
        {title}
      </span>
      <ul className="list">
        {safeItems.map((item, index) => (
          <li key={`${item}-${index}`}>{item}</li>
        ))}
      </ul>
    </div>
  );
}
