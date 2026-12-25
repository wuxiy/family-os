'use client';

import type { ChildEntryIntensity, ChildGrowthEntryRequest, Sensitivity } from '@family-os/types';
import { Save } from 'lucide-react';
import { FormEvent, useEffect, useState } from 'react';
import { todayIso } from '@/lib/date';

const intensities: Array<{ value: ChildEntryIntensity; label: string }> = [
  { value: 'low', label: '轻' },
  { value: 'medium', label: '中' },
  { value: 'high', label: '高' },
];

const sensitivities: Array<{ value: Sensitivity; label: string }> = [
  { value: 'normal', label: '普通' },
  { value: 'private', label: '私密' },
  { value: 'sensitive', label: '敏感' },
];

function initialState(topicId: number): ChildGrowthEntryRequest {
  return {
    topicId,
    entryDate: todayIso(),
    content: '',
    ruleName: '',
    scene: '',
    childReaction: '',
    parentResponse: '',
    outcome: '',
    nextObservation: '',
    intensity: 'medium',
    aiAllowed: true,
    memoryCandidateAllowed: true,
    sensitivityLevel: 'normal',
  };
}

export function ChildGrowthEntryForm({
  topicId,
  defaultRuleName,
  draftSeed,
  disabled,
  onSubmit,
}: {
  topicId: number;
  defaultRuleName: string;
  draftSeed?: ChildGrowthEntryRequest | null;
  disabled?: boolean;
  onSubmit: (request: ChildGrowthEntryRequest) => Promise<unknown>;
}) {
  const [form, setForm] = useState<ChildGrowthEntryRequest>(() => ({
    ...initialState(topicId),
    ruleName: defaultRuleName,
  }));
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (draftSeed) {
      setForm({
        ...draftSeed,
        topicId,
      });
      return;
    }
    setForm((current) => ({
      ...initialState(topicId),
      entryDate: current.entryDate,
      ruleName: defaultRuleName,
    }));
  }, [defaultRuleName, draftSeed, topicId]);
  const canSubmit =
    form.content.trim().length > 0 &&
    form.ruleName.trim().length > 0 &&
    detailCount(form) >= 2 &&
    !saving &&
    !disabled;

  function update<K extends keyof ChildGrowthEntryRequest>(key: K, value: ChildGrowthEntryRequest[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canSubmit) {
      return;
    }
    setSaving(true);
    try {
      await onSubmit({
        ...form,
        topicId,
        content: form.content.trim(),
        ruleName: form.ruleName.trim(),
        scene: nullable(form.scene),
        childReaction: nullable(form.childReaction),
        parentResponse: nullable(form.parentResponse),
        outcome: nullable(form.outcome),
        nextObservation: nullable(form.nextObservation),
        memoryCandidateAllowed: form.aiAllowed && form.memoryCandidateAllowed,
      });
      setForm({ ...initialState(topicId), ruleName: defaultRuleName });
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="child-entry-form" onSubmit={submit}>
      <div className="form-row">
        <label className="field">
          <span>日期</span>
          <input
            className="input"
            type="date"
            value={form.entryDate}
            max={todayIso()}
            onChange={(event) => update('entryDate', event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>规则</span>
          <input
            className="input"
            value={form.ruleName}
            maxLength={120}
            onChange={(event) => update('ruleName', event.target.value)}
            disabled={saving || disabled}
          />
        </label>
      </div>

      <label className="field">
        <span>原始记录</span>
        <textarea
          className="textarea task-textarea-compact"
          value={form.content}
          maxLength={5000}
          placeholder="写下真实发生的规则事件。"
          onChange={(event) => update('content', event.target.value)}
          disabled={saving || disabled}
        />
      </label>

      <div className="child-entry-grid">
        <label className="field">
          <span>场景</span>
          <textarea
            className="textarea child-mini-textarea"
            value={form.scene ?? ''}
            maxLength={1000}
            onChange={(event) => update('scene', event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>孩子反应</span>
          <textarea
            className="textarea child-mini-textarea"
            value={form.childReaction ?? ''}
            maxLength={1000}
            onChange={(event) => update('childReaction', event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>家长处理</span>
          <textarea
            className="textarea child-mini-textarea"
            value={form.parentResponse ?? ''}
            maxLength={1000}
            onChange={(event) => update('parentResponse', event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>结果</span>
          <textarea
            className="textarea child-mini-textarea"
            value={form.outcome ?? ''}
            maxLength={1000}
            onChange={(event) => update('outcome', event.target.value)}
            disabled={saving || disabled}
          />
        </label>
      </div>

      <label className="field">
        <span>明天继续观察</span>
        <input
          className="input"
          value={form.nextObservation ?? ''}
          maxLength={1000}
          onChange={(event) => update('nextObservation', event.target.value)}
          disabled={saving || disabled}
        />
      </label>

      <div className="child-form-options">
        <div className="field">
          <span>强度</span>
          <div className="chip-row">
            {intensities.map((item) => (
              <button
                key={item.value}
                type="button"
                className={`chip ${form.intensity === item.value ? 'selected' : ''}`}
                aria-pressed={form.intensity === item.value}
                onClick={() => update('intensity', item.value)}
                disabled={saving || disabled}
              >
                {item.label}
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
                aria-pressed={form.sensitivityLevel === item.value}
                onClick={() => update('sensitivityLevel', item.value)}
                disabled={saving || disabled}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      <label className="toggle-row">
        <span>
          <strong>本条 AI 复盘 · {form.aiAllowed ? '已允许' : '未允许'}</strong>
          <br />
          <small className="muted">关闭后，这条记录不会进入模型上下文。</small>
        </span>
        <button
          aria-pressed={form.aiAllowed}
          aria-label="允许 AI 复盘"
          className={`toggle ${form.aiAllowed ? 'on' : ''}`}
          type="button"
          onClick={() => {
            const next = !form.aiAllowed;
            setForm((current) => ({
              ...current,
              aiAllowed: next,
              memoryCandidateAllowed: next ? current.memoryCandidateAllowed : false,
            }));
          }}
          disabled={saving || disabled}
        >
          <span />
        </button>
      </label>

      <div className="button-row">
        <button className="button button-primary" type="submit" disabled={!canSubmit}>
          <Save size={16} />
          {saving ? '保存中' : '保存记录'}
        </button>
        <span className="muted">结构化字段至少填写两项。</span>
      </div>
    </form>
  );
}

function detailCount(form: ChildGrowthEntryRequest) {
  return [form.scene, form.childReaction, form.parentResponse, form.outcome].filter(
    (value) => value != null && value.trim().length > 0,
  ).length;
}

function nullable(value: string | null | undefined) {
  const trimmed = value?.trim();
  return trimmed ? trimmed : null;
}
