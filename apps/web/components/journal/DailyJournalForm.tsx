'use client';

import type { FamilyMember, JournalRequest, Mood, Sensitivity } from '@family-os/types';
import { RefreshCcw, Save, Sparkles } from 'lucide-react';
import { FormEvent, useEffect, useState } from 'react';
import { todayIso } from '@/lib/date';

const tags = ['育儿', '伴侣', '老人', '冲突', '记忆', '健康', '其他'];
const CONTENT_MAX_LENGTH = 5000;
const DETAIL_MAX_LENGTH = 1000;
const moods: Array<{ value: Mood; label: string }> = [
  { value: 'relaxed', label: '放松' },
  { value: 'tired', label: '疲惫' },
  { value: 'anxious', label: '焦虑' },
  { value: 'happy', label: '开心' },
  { value: 'angry', label: '生气' },
  { value: 'sad', label: '难过' },
];
const sensitivities: Array<{ value: Sensitivity; label: string }> = [
  { value: 'normal', label: '普通' },
  { value: 'private', label: '私密' },
  { value: 'sensitive', label: '敏感' },
];

type FormState = JournalRequest;

function initialState(journalDate = todayIso()): FormState {
  return {
    journalDate,
    authorMemberId: null,
    content: '',
    involvedMemberIds: [],
    tags: [],
    mood: null,
    hasConflict: false,
    memorableMoment: '',
    tomorrowAttention: '',
    sensitivityLevel: 'normal',
    aiAllowed: true,
    memoryCandidateAllowed: true,
  };
}

export function DailyJournalForm({
  members,
  submitting,
  defaultJournalDate,
  initialValue,
  submitLabel = '保存，再记一条',
  summarizeLabel = '去生成今日总结',
  resetLabel = '清空',
  onSubmit,
  onDone,
  onCancelEdit,
  onDateChange,
}: {
  members: FamilyMember[];
  submitting: boolean;
  defaultJournalDate?: string;
  initialValue?: JournalRequest;
  submitLabel?: string;
  summarizeLabel?: string;
  resetLabel?: string;
  onSubmit: (request: JournalRequest) => Promise<boolean>;
  onDone: (date: string) => void;
  onCancelEdit?: () => void;
  onDateChange?: (date: string) => void;
}) {
  const [form, setForm] = useState<FormState>(() => initialValue ?? initialState(defaultJournalDate));
  const maxDate = todayIso();

  useEffect(() => {
    if (initialValue) {
      setForm(initialValue);
      return;
    }
    setForm(initialState(defaultJournalDate));
  }, [initialValue, defaultJournalDate]);

  function update<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
    if (key === 'journalDate') {
      onDateChange?.(String(value));
    }
  }

  function toggleAiAllowed() {
    setForm((current) => {
      const aiAllowed = !current.aiAllowed;
      return {
        ...current,
        aiAllowed,
        memoryCandidateAllowed: aiAllowed ? current.memoryCandidateAllowed : false,
      };
    });
  }

  function toggleMemoryCandidateAllowed() {
    if (!form.aiAllowed) {
      return;
    }
    update('memoryCandidateAllowed', !form.memoryCandidateAllowed);
  }

  function toggleMember(id: number) {
    const next = form.involvedMemberIds.includes(id)
      ? form.involvedMemberIds.filter((value) => value !== id)
      : [...form.involvedMemberIds, id];
    update('involvedMemberIds', next);
  }

  function toggleTag(tag: string) {
    const next = form.tags.includes(tag)
      ? form.tags.filter((value) => value !== tag)
      : [...form.tags, tag];
    update('tags', next);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const ok = await onSubmit({
      ...form,
      memoryCandidateAllowed: form.aiAllowed && form.memoryCandidateAllowed,
      memorableMoment: form.memorableMoment || null,
      tomorrowAttention: form.tomorrowAttention || null,
    });
    if (ok) {
      setForm(initialState(form.journalDate));
    }
  }

  async function submitAndSummarize() {
    const ok = await onSubmit({
      ...form,
      memoryCandidateAllowed: form.aiAllowed && form.memoryCandidateAllowed,
      memorableMoment: form.memorableMoment || null,
      tomorrowAttention: form.tomorrowAttention || null,
    });
    if (ok) {
      onDone(form.journalDate);
    }
  }

  return (
    <form className="panel form-grid" onSubmit={submit}>
      <div className="form-row">
        <label className="field">
          <span>日期</span>
          <input
            className="input"
            type="date"
            value={form.journalDate}
            max={maxDate}
            onChange={(e) => update('journalDate', e.target.value)}
          />
        </label>
        <label className="field">
          <span>记录人</span>
          <select
            className="select"
            value={form.authorMemberId ?? ''}
            onChange={(e) => update('authorMemberId', e.target.value ? Number(e.target.value) : null)}
          >
            <option value="">不指定</option>
            {members.map((member) => (
              <option key={member.id} value={member.id}>
                {member.displayName}
              </option>
            ))}
          </select>
        </label>
      </div>

      <label className="field">
        <span>今天发生了什么</span>
        <textarea
          className="textarea"
          value={form.content}
          maxLength={CONTENT_MAX_LENGTH}
          onChange={(e) => update('content', e.target.value)}
          placeholder="写真实发生的事，不用整理成报告。"
          required
        />
        <CharacterCount value={form.content} max={CONTENT_MAX_LENGTH} />
      </label>

      <div className="field">
        <span>涉及成员</span>
        <div className="chip-row">
          {members.length === 0 ? <span className="muted">还没有家庭成员，可先在设置里添加。</span> : null}
          {members.map((member) => (
            <button
              key={member.id}
              type="button"
              className={`chip ${form.involvedMemberIds.includes(member.id) ? 'selected' : ''}`}
              onClick={() => toggleMember(member.id)}
            >
              {member.displayName}
            </button>
          ))}
        </div>
      </div>

      <div className="field">
        <span>场景标签</span>
        <div className="chip-row">
          {tags.map((tag) => (
            <button
              key={tag}
              type="button"
              className={`chip ${form.tags.includes(tag) ? 'selected' : ''}`}
              onClick={() => toggleTag(tag)}
            >
              {tag}
            </button>
          ))}
        </div>
      </div>

      <div className="form-row">
        <div className="field">
          <span>情绪状态</span>
          <div className="chip-row">
            {moods.map((mood) => (
              <button
                key={mood.value}
                type="button"
                className={`chip ${form.mood === mood.value ? 'selected' : ''}`}
                onClick={() => update('mood', mood.value)}
              >
                {mood.label}
              </button>
            ))}
          </div>
        </div>
        <div className="field">
          <span>敏感等级</span>
          <div className="chip-row">
            {sensitivities.map((item) => (
              <button
                key={item.value}
                type="button"
                className={`chip ${form.sensitivityLevel === item.value ? 'selected' : ''}`}
                onClick={() => update('sensitivityLevel', item.value)}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      <label className="toggle-row">
        <span>
          <strong>是否有冲突</strong>
          <br />
          <small className="muted">只用于提醒 AI 输出更克制。</small>
        </span>
        <button
          className={`toggle ${form.hasConflict ? 'on' : ''}`}
          type="button"
          onClick={() => update('hasConflict', !form.hasConflict)}
          aria-label="切换是否有冲突"
        >
          <span />
        </button>
      </label>

      <div className="form-row">
        <label className="field">
          <span>值得保存的瞬间</span>
          <textarea
            className="textarea"
            style={{ minHeight: 96 }}
            value={form.memorableMoment ?? ''}
            maxLength={DETAIL_MAX_LENGTH}
            onChange={(e) => update('memorableMoment', e.target.value)}
          />
          <CharacterCount value={form.memorableMoment} max={DETAIL_MAX_LENGTH} />
        </label>
        <label className="field">
          <span>明天需要注意什么</span>
          <textarea
            className="textarea"
            style={{ minHeight: 96 }}
            value={form.tomorrowAttention ?? ''}
            maxLength={DETAIL_MAX_LENGTH}
            onChange={(e) => update('tomorrowAttention', e.target.value)}
          />
          <CharacterCount value={form.tomorrowAttention} max={DETAIL_MAX_LENGTH} />
        </label>
      </div>

      <label className="toggle-row">
        <span>
          <strong>允许 AI 分析</strong>
          <br />
          <small className="muted">关闭后，这条记录不会进入模型上下文。</small>
        </span>
        <button
          className={`toggle ${form.aiAllowed ? 'on' : ''}`}
          type="button"
          onClick={toggleAiAllowed}
          aria-label="切换是否允许 AI 分析"
        >
          <span />
        </button>
      </label>

      <label className="toggle-row">
        <span>
          <strong>允许进入记忆候选</strong>
          <br />
          <small className="muted">关闭后，可总结但不会生成长期记忆候选。</small>
          {!form.aiAllowed ? (
            <>
              <br />
              <small className="field-hint">需先允许 AI 分析。</small>
            </>
          ) : null}
        </span>
        <button
          className={`toggle ${form.aiAllowed && form.memoryCandidateAllowed ? 'on' : ''}`}
          type="button"
          disabled={!form.aiAllowed}
          onClick={toggleMemoryCandidateAllowed}
          aria-label="切换是否允许进入记忆候选"
        >
          <span />
        </button>
      </label>

      <div className="button-row">
        <button className="button button-primary" disabled={submitting || !form.content.trim()} type="submit">
          <Save size={17} />
          {submitLabel}
        </button>
        <button
          className="button button-soft"
          disabled={submitting || !form.content.trim()}
          type="button"
          onClick={submitAndSummarize}
        >
          <Sparkles size={17} />
          {summarizeLabel}
        </button>
        <button
          className="button button-secondary"
          type="button"
          onClick={() => {
            setForm(initialState(form.journalDate));
            onCancelEdit?.();
          }}
        >
          <RefreshCcw size={17} />
          {resetLabel}
        </button>
      </div>
    </form>
  );
}

function CharacterCount({ value, max }: { value: string | null | undefined; max: number }) {
  const count = value?.length ?? 0;
  const className = `field-hint ${count >= max * 0.9 ? 'warning' : ''}`.trim();
  return (
    <small className={className}>
      {count}/{max}
    </small>
  );
}
