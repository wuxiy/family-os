'use client';

import type {
  AiSettings,
  ChildRegulationEpisode,
  ChildRegulationEpisodeRequest,
  ChildRegulationReview,
  ChildRegulationReviewDraft,
  ChildRegulationReviewRequest,
  FamilyMember,
  TaskDraft,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Cloud, HeartHandshake, RefreshCw, Save, Sparkles } from 'lucide-react';
import { useState } from 'react';
import { toast } from 'sonner';
import { TaskDraftConfirmPanel } from '@/components/tasks/TaskDraftConfirmPanel';
import { ApiException } from '@/lib/api-client';
import {
  createChildRegulationEpisode,
  createChildRegulationReview,
  draftChildRegulationReview,
  draftTaskFromChildRegulationReview,
  listChildRegulationEpisodes,
  listChildRegulationReviews,
} from '@/lib/child-api';
import { todayIso } from '@/lib/date';
import { createTask } from '@/lib/tasks';

type EpisodeForm = Omit<ChildRegulationEpisodeRequest, 'childMemberId'>;

const initialForm: EpisodeForm = {
  episodeDate: null,
  content: '',
  trigger: null,
  observedSignals: [],
  parentFirstResponse: null,
  boundaryUsed: null,
  repairAttempt: null,
  recoveryOutcome: null,
  intensity: 'medium',
  aiAllowed: true,
  memoryCandidateAllowed: false,
  sensitivityLevel: 'normal',
};

export function EmotionRegulationSection({
  childMember,
  members,
  aiSettings,
}: {
  childMember: FamilyMember | null;
  members: FamilyMember[];
  aiSettings: AiSettings | undefined;
}) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState<EpisodeForm>(initialForm);
  const [draft, setDraft] = useState<ChildRegulationReviewDraft | null>(null);
  const [factsText, setFactsText] = useState('');
  const [triggersText, setTriggersText] = useState('');
  const [connectionScript, setConnectionScript] = useState('');
  const [boundaryScript, setBoundaryScript] = useState('');
  const [repairAction, setRepairAction] = useState('');
  const [nextObservation, setNextObservation] = useState('');
  const [supportNote, setSupportNote] = useState('');
  const [taskDraft, setTaskDraft] = useState<TaskDraft | null>(null);

  const childMemberId = childMember?.id ?? null;
  const { data: episodes = [] } = useQuery<ChildRegulationEpisode[]>({
    queryKey: ['childRegulationEpisodes', childMemberId],
    queryFn: () => (childMemberId == null ? Promise.resolve([]) : listChildRegulationEpisodes({ childMemberId })),
  });
  const { data: reviews = [] } = useQuery<ChildRegulationReview[]>({
    queryKey: ['childRegulationReviews', childMemberId],
    queryFn: () => (childMemberId == null ? Promise.resolve([]) : listChildRegulationReviews(childMemberId)),
  });

  const saveEpisode = useMutation({
    mutationFn: (request: ChildRegulationEpisodeRequest) => createChildRegulationEpisode(request),
    onSuccess: () => {
      toast.success('情绪事件已保存');
      setForm(initialForm);
      queryClient.invalidateQueries({ queryKey: ['childRegulationEpisodes'] });
      queryClient.invalidateQueries({ queryKey: ['journals'] });
    },
    onError: (error) => toast.error(errorMessage(error, '情绪事件保存失败')),
  });
  const draftReview = useMutation({
    mutationFn: () => draftChildRegulationReview({ childMemberId, days: 14 }),
    onSuccess: (result) => {
      setDraft(result);
      fillDraft(result);
      toast.success(result.missingEvidence.length ? '共调草稿已生成，请留意证据不足' : '共调草稿已生成');
    },
    onError: (error) => toast.error(errorMessage(error, '共调草稿生成失败')),
  });
  const saveReview = useMutation({
    mutationFn: (request: ChildRegulationReviewRequest) => createChildRegulationReview(request),
    onSuccess: (review) => {
      toast.success('共调复盘已确认');
      setDraft(null);
      queryClient.invalidateQueries({ queryKey: ['childRegulationReviews'] });
      draftTask.mutate(review.id);
    },
    onError: (error) => toast.error(errorMessage(error, '共调复盘保存失败')),
  });
  const draftTask = useMutation({
    mutationFn: (reviewId: number) => draftTaskFromChildRegulationReview(reviewId),
    onSuccess: (result) => setTaskDraft(result),
    onError: (error) => toast.error(errorMessage(error, '任务草稿生成失败')),
  });
  const confirmTask = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      toast.success('下一次行动已加入清单');
      setTaskDraft(null);
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
      queryClient.invalidateQueries({ queryKey: ['childRegulationReviews'] });
    },
    onError: (error) => toast.error(errorMessage(error, '任务创建失败')),
  });

  function fillDraft(value: ChildRegulationReviewDraft) {
    setFactsText(value.facts.join('\n'));
    setTriggersText(value.possibleTriggers.join('\n'));
    setConnectionScript(value.connectionScript);
    setBoundaryScript(value.boundaryScript);
    setRepairAction(value.repairAction);
    setNextObservation(value.nextObservation);
    setSupportNote(value.supportNote ?? '');
  }

  if (childMemberId == null) {
    return <section className="child-regulation-empty">请先在设置中添加孩子成员，再开始记录共调过程。</section>;
  }

  const saving = saveEpisode.isPending || saveReview.isPending || confirmTask.isPending;
  return (
    <div className="child-regulation-layout">
      <section className="child-regulation-capture" aria-labelledby="regulation-capture-title">
        <header className="child-section-header">
          <div>
            <span className="section-label">当下记录</span>
            <h2 id="regulation-capture-title" className="panel-title">先记发生了什么，再慢慢复盘。</h2>
          </div>
          <HeartHandshake size={20} aria-hidden="true" />
        </header>
        <label className="field">
          <span>发生了什么</span>
          <textarea
            className="textarea child-regulation-content"
            value={form.content}
            maxLength={5000}
            placeholder="例如：从游乐场离开时大哭，抱住腿不愿走。"
            onChange={(event) => setForm((current) => ({ ...current, content: event.target.value }))}
            disabled={saving}
          />
        </label>
        <div className="child-regulation-fields">
          <label className="field">
            <span>触发场景</span>
            <input className="input" value={form.trigger ?? ''} onChange={(event) => setForm((current) => ({ ...current, trigger: nullable(event.target.value) }))} disabled={saving} />
          </label>
          <label className="field">
            <span>观察到的信号</span>
            <input className="input" value={form.observedSignals.join('、')} placeholder="哭、躲开、跺脚" onChange={(event) => setForm((current) => ({ ...current, observedSignals: splitItems(event.target.value) }))} disabled={saving} />
          </label>
          <label className="field">
            <span>我先怎么回应</span>
            <input className="input" value={form.parentFirstResponse ?? ''} onChange={(event) => setForm((current) => ({ ...current, parentFirstResponse: nullable(event.target.value) }))} disabled={saving} />
          </label>
          <label className="field">
            <span>边界或结果</span>
            <input className="input" value={form.boundaryUsed ?? ''} onChange={(event) => setForm((current) => ({ ...current, boundaryUsed: nullable(event.target.value) }))} disabled={saving} />
          </label>
        </div>
        <div className="child-regulation-options">
          <label className="field">
            <span>强度</span>
            <select className="select" value={form.intensity} onChange={(event) => setForm((current) => ({ ...current, intensity: event.target.value as EpisodeForm['intensity'] }))} disabled={saving}>
              <option value="low">轻微</option><option value="medium">中等</option><option value="high">强烈</option>
            </select>
          </label>
          <label className="check-row"><input type="checkbox" checked={form.aiAllowed} onChange={(event) => setForm((current) => ({ ...current, aiAllowed: event.target.checked }))} disabled={saving} /><span>允许用于云端 AI 共调复盘</span></label>
        </div>
        <button className="button button-primary" type="button" disabled={saving || !form.content.trim()} onClick={() => saveEpisode.mutate({ ...form, childMemberId, episodeDate: form.episodeDate ?? todayIso() })}>
          <Save size={16} />{saveEpisode.isPending ? '保存中' : '保存事件'}
        </button>
        <div className="child-regulation-events" aria-live="polite">
          <span className="section-label">最近 14 天</span>
          {episodes.length ? episodes.map((episode) => <article key={episode.id} className="child-regulation-event"><time>{episode.episodeDate}</time><strong>{episode.trigger || '未补充触发场景'}</strong><span>{episode.observedSignals.join('、') || episode.recoveryOutcome || '已记录'}</span></article>) : <p className="muted">还没有事件。一次简短记录就足够开始。</p>}
        </div>
      </section>

      <section className="child-regulation-review" aria-labelledby="regulation-review-title">
        <header className="child-section-header">
          <div><span className="section-label">14 天共调复盘</span><h2 id="regulation-review-title" className="panel-title">把下一次先说什么，变成一件小事。</h2></div>
          <button className="button button-secondary icon-button" type="button" title="生成共调草稿" aria-label="生成共调草稿" onClick={() => draftReview.mutate()} disabled={draftReview.isPending || !aiSettings?.cloudAllowed}><Sparkles size={17} /></button>
        </header>
        <p className="child-regulation-permission"><Cloud size={15} />云端 AI {aiSettings?.cloudAllowed ? '已开启' : '已关闭'} · 提供方：{aiSettings?.provider || 'DeepSeek'}</p>
        {draft ? <div className="child-regulation-draft">
          {draft.missingEvidence.length ? <p className="notice">{draft.missingEvidence.join('；')}</p> : null}
          <label className="field"><span>观察到的事实</span><textarea className="textarea" value={factsText} onChange={(event) => setFactsText(event.target.value)} disabled={saving} /></label>
          <label className="field"><span>可能诱因</span><textarea className="textarea" value={triggersText} onChange={(event) => setTriggersText(event.target.value)} disabled={saving} /></label>
          <label className="field"><span>连接话术</span><textarea className="textarea" value={connectionScript} onChange={(event) => setConnectionScript(event.target.value)} disabled={saving} /></label>
          <label className="field"><span>边界话术</span><textarea className="textarea" value={boundaryScript} onChange={(event) => setBoundaryScript(event.target.value)} disabled={saving} /></label>
          <label className="field"><span>修复动作</span><textarea className="textarea" value={repairAction} onChange={(event) => setRepairAction(event.target.value)} disabled={saving} /></label>
          <label className="field"><span>下一次观察</span><textarea className="textarea" value={nextObservation} onChange={(event) => setNextObservation(event.target.value)} disabled={saving} /></label>
          {supportNote ? <p className="muted">{supportNote}</p> : null}
          <button className="button button-primary" type="button" disabled={saving} onClick={() => saveReview.mutate({ childMemberId, windowStart: draft.windowStart, facts: splitLines(factsText), possibleTriggers: splitLines(triggersText), connectionScript, boundaryScript, repairAction, nextObservation, supportNote: nullable(supportNote), confidence: draft.confidence })}><Save size={16} />确认复盘并准备任务草稿</button>
        </div> : <div className="child-regulation-review-empty"><RefreshCw size={18} /><p>生成草稿后，你可以逐项修改，再确认保存。</p></div>}
      </section>

      <section className="child-regulation-history" aria-labelledby="regulation-history-title">
        <header className="child-section-header"><div><span className="section-label">已确认复盘</span><h2 id="regulation-history-title" className="panel-title">行动会在下次复盘里留下证据。</h2></div></header>
        {reviews.length ? reviews.map((review) => <article key={review.id} className="child-regulation-history-item"><time>{review.windowStart} 至 {review.windowEnd}</time><strong>{review.nextObservation}</strong><span>{review.taskId ? '已转为任务' : '尚未转为任务'}</span>{!review.taskId ? <button className="button button-secondary" type="button" onClick={() => draftTask.mutate(review.id)} disabled={draftTask.isPending}>生成任务</button> : null}</article>) : <p className="muted">确认的复盘会保留在这里。</p>}
      </section>
      {taskDraft ? <TaskDraftConfirmPanel draft={taskDraft} members={members} disabled={saving} onCancel={() => setTaskDraft(null)} onConfirm={(request) => confirmTask.mutateAsync(request)} /> : null}
    </div>
  );
}

function splitItems(value: string) { return value.split(/[、,，]/).map((item) => item.trim()).filter(Boolean).slice(0, 6); }
function splitLines(value: string) { return value.split('\n').map((item) => item.trim()).filter(Boolean); }
function nullable(value: string) { const normalized = value.trim(); return normalized || null; }
function errorMessage(error: unknown, fallback: string) { return error instanceof ApiException ? error.message : fallback; }
