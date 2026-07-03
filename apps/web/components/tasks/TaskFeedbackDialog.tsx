'use client';

import type { TaskFeedbackRequest } from '@family-os/types';
import { Save } from 'lucide-react';
import { useEffect, useState } from 'react';

const FEEDBACK_NOTE_MAX_LENGTH = 500;

export function TaskFeedbackDialog({
  action,
  disabled,
  onCancel,
  onSave,
}: {
  action: 'done' | 'skipped';
  disabled?: boolean;
  onCancel: () => void;
  onSave: (request: TaskFeedbackRequest) => Promise<unknown>;
}) {
  const [score, setScore] = useState(0);
  const [note, setNote] = useState('');
  const [saving, setSaving] = useState(false);
  const canSave = score > 0 && !saving && !disabled;

  useEffect(() => {
    setScore(0);
    setNote('');
  }, [action]);

  async function save() {
    if (!canSave) {
      return;
    }
    setSaving(true);
    try {
      await onSave({ feedbackScore: score, feedbackNote: note.trim() || null });
      setScore(0);
      setNote('');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="task-feedback-panel">
      <div>
        <strong>{action === 'done' ? '完成反馈' : '跳过反馈'}</strong>
        <p className="muted">这件事执行后有帮助吗？</p>
      </div>
      <div className="score-row" role="radiogroup" aria-label="任务有用度">
        {[1, 2, 3, 4, 5].map((value) => (
          <button
            key={value}
            className={`score ${value <= score ? 'active' : ''}`}
            onClick={() => setScore(value)}
            type="button"
            aria-label={`有用度 ${value} 分`}
            aria-checked={score === value}
            role="radio"
            disabled={saving || disabled}
          >
            {value}
          </button>
        ))}
        <span className="small-label">有用度</span>
      </div>
      <input
        className="input"
        value={note}
        maxLength={FEEDBACK_NOTE_MAX_LENGTH}
        onChange={(event) => setNote(event.target.value)}
        placeholder="一句话反馈"
        disabled={saving || disabled}
      />
      <div className="task-row-actions">
        <small className={`field-hint ${note.length >= FEEDBACK_NOTE_MAX_LENGTH * 0.9 ? 'warning' : ''}`.trim()}>
          {note.length}/{FEEDBACK_NOTE_MAX_LENGTH}
        </small>
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          取消
        </button>
        <button className="button button-primary" type="button" onClick={save} disabled={!canSave}>
          <Save size={16} />
          {saving ? '保存中' : '保存反馈'}
        </button>
      </div>
      {!canSave ? <small className="field-hint">请选择 1-5 分有用度后保存。</small> : null}
    </div>
  );
}
