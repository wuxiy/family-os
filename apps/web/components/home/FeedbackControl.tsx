'use client';

import type { AiSuggestion, FeedbackRequest, SuggestionStatus } from '@family-os/types';
import { CheckCircle2, Save, XCircle } from 'lucide-react';
import { useEffect, useState } from 'react';

const FEEDBACK_NOTE_MAX_LENGTH = 500;

export function FeedbackControl({
  suggestion,
  onSave,
}: {
  suggestion: AiSuggestion;
  onSave: (request: FeedbackRequest) => Promise<AiSuggestion>;
}) {
  const [status, setStatus] = useState<SuggestionStatus>(suggestion.status);
  const [score, setScore] = useState(suggestion.feedbackScore ?? 0);
  const [note, setNote] = useState(suggestion.feedbackNote ?? '');
  const [saving, setSaving] = useState(false);
  const hasActionStatus = status === 'done' || status === 'skipped';
  const canSave = hasActionStatus && score > 0 && !saving;

  useEffect(() => {
    setStatus(suggestion.status);
    setScore(suggestion.feedbackScore ?? 0);
    setNote(suggestion.feedbackNote ?? '');
  }, [suggestion.id, suggestion.status, suggestion.feedbackScore, suggestion.feedbackNote]);

  async function save() {
    setSaving(true);
    try {
      const body: FeedbackRequest = {
        status,
        feedbackScore: score || undefined,
        feedbackNote: note.trim(),
      };
      const updated = await onSave(body);
      setStatus(updated.status);
      setScore(updated.feedbackScore ?? 0);
      setNote(updated.feedbackNote ?? '');
    } catch {
      // Error toast and cache rollback are handled by the page-level mutation.
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="feedback-grid">
      <div className="button-row">
        <button
          className={`button ${status === 'done' ? 'button-soft' : 'button-secondary'}`}
          onClick={() => setStatus('done')}
          type="button"
          disabled={saving}
        >
          <CheckCircle2 size={16} />
          已执行
        </button>
        <button
          className={`button ${status === 'skipped' ? 'button-soft' : 'button-secondary'}`}
          onClick={() => setStatus('skipped')}
          type="button"
          disabled={saving}
        >
          <XCircle size={16} />
          未执行
        </button>
      </div>
      <div className="score-row">
        {[1, 2, 3, 4, 5].map((value) => (
          <button
            key={value}
            className={`score ${value <= score ? 'active' : ''}`}
            onClick={() => setScore(value)}
            type="button"
            aria-label={`有用度 ${value} 分`}
            disabled={saving}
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
        disabled={saving}
      />
      <small className={`field-hint ${note.length >= FEEDBACK_NOTE_MAX_LENGTH * 0.9 ? 'warning' : ''}`.trim()}>
        {note.length}/{FEEDBACK_NOTE_MAX_LENGTH}
      </small>
      {!canSave ? <small className="field-hint">选择执行结果和有用度后保存。</small> : null}
      <button className="button button-secondary" type="button" onClick={save} disabled={!canSave}>
        <Save size={16} />
        {saving ? '保存中' : '保存反馈'}
      </button>
    </div>
  );
}
