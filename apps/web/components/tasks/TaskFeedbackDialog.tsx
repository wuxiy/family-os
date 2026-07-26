'use client';

import type {
  TaskAdjustmentReason,
  TaskChildResponse,
  TaskFeedbackRequest,
  TaskHelpfulness,
  TaskOutcomeFeedback,
  TaskParentJudgment,
} from '@family-os/types';
import { Save } from 'lucide-react';
import { useEffect, useState } from 'react';

const FEEDBACK_NOTE_MAX_LENGTH = 500;

const helpfulnessOptions: { value: TaskHelpfulness; label: string }[] = [
  { value: 'helpful', label: '有帮助' },
  { value: 'partly_helpful', label: '部分有帮助' },
  { value: 'not_helpful', label: '没帮助' },
];

const childResponseOptions: { value: TaskChildResponse; label: string }[] = [
  { value: 'positive', label: '孩子反应更平稳' },
  { value: 'mixed', label: '有好有坏' },
  { value: 'no_change', label: '没有明显变化' },
  { value: 'worse', label: '反应更强烈' },
  { value: 'not_observed', label: '没有观察到' },
];

const parentJudgmentOptions: { value: TaskParentJudgment; label: string }[] = [
  { value: 'sustainable', label: '可以持续' },
  { value: 'needs_adjustment', label: '需要调整' },
  { value: 'not_sustainable', label: '难以持续' },
  { value: 'not_sure', label: '还不确定' },
];

const adjustmentReasonOptions: { value: TaskAdjustmentReason; label: string }[] = [
  { value: 'child_response', label: '孩子反应和预期不同' },
  { value: 'parent_sustainability', label: '家长难以持续执行' },
  { value: 'timing', label: '时机不合适' },
  { value: 'too_complex', label: '步骤太复杂' },
  { value: 'new_context', label: '出现了新情况' },
  { value: 'not_executed', label: '这次没有执行' },
  { value: 'other', label: '其他原因' },
];

export function TaskFeedbackDialog({
  action,
  initialFeedback,
  disabled,
  onCancel,
  onSave,
}: {
  action: 'done' | 'skipped';
  initialFeedback?: TaskOutcomeFeedback | null;
  disabled?: boolean;
  onCancel: () => void;
  onSave: (request: TaskFeedbackRequest) => Promise<unknown>;
}) {
  const [helpfulness, setHelpfulness] = useState<TaskHelpfulness | ''>('');
  const [childResponse, setChildResponse] = useState<TaskChildResponse | ''>('');
  const [parentJudgment, setParentJudgment] = useState<TaskParentJudgment | ''>('');
  const [adjustmentReason, setAdjustmentReason] = useState<TaskAdjustmentReason | ''>('');
  const [observation, setObservation] = useState('');
  const [saving, setSaving] = useState(false);
  const needsAdjustmentReason = helpfulness === 'partly_helpful' || helpfulness === 'not_helpful';
  const doneReady = action === 'done'
    && helpfulness !== ''
    && childResponse !== ''
    && parentJudgment !== ''
    && (!needsAdjustmentReason || adjustmentReason !== '');
  const skippedReady = action === 'skipped' && adjustmentReason !== '';
  const canSave = (doneReady || skippedReady) && !saving && !disabled;

  useEffect(() => {
    setHelpfulness(action === 'done' ? initialFeedback?.helpfulness ?? '' : '');
    setChildResponse(action === 'done' ? initialFeedback?.childResponse ?? '' : '');
    setParentJudgment(action === 'done' ? initialFeedback?.parentJudgment ?? '' : '');
    setAdjustmentReason(initialFeedback?.adjustmentReason ?? (action === 'skipped' ? 'not_executed' : ''));
    setObservation(initialFeedback?.observation ?? '');
  }, [action, initialFeedback]);

  async function save() {
    if (!canSave) return;
    setSaving(true);
    try {
      await onSave({
        feedbackNote: observation.trim() || null,
        outcomeFeedback: {
          helpfulness: action === 'done' ? helpfulness || null : null,
          childResponse: action === 'done' ? childResponse || null : null,
          parentJudgment: action === 'done' ? parentJudgment || null : null,
          adjustmentReason: adjustmentReason || null,
          observation: observation.trim() || null,
        },
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="task-feedback-panel">
      <div>
        <strong>{action === 'done' ? '记录这次结果' : '记录为什么没有执行'}</strong>
        <p className="muted">
          {action === 'done' ? '分别看孩子当下反应，以及这个方法对家长是否可持续。' : '未执行不代表方法无效。'}
        </p>
      </div>
      {action === 'done' ? (
        <>
          <div className="task-feedback-choice" role="radiogroup" aria-label="帮助程度">
            {helpfulnessOptions.map((option) => (
              <button
                key={option.value}
                className={`button ${helpfulness === option.value ? 'button-soft selected' : 'button-secondary'}`}
                onClick={() => {
                  setHelpfulness(option.value);
                  if (option.value === 'helpful') setAdjustmentReason('');
                }}
                type="button"
                aria-checked={helpfulness === option.value}
                role="radio"
                disabled={saving || disabled}
              >
                {option.label}
              </button>
            ))}
          </div>
          <div className="form-row task-feedback-fields">
            <label className="field">
              <span>孩子当下反应</span>
              <select className="select" value={childResponse} onChange={(event) => setChildResponse(event.target.value as TaskChildResponse | '')}>
                <option value="">请选择</option>
                {childResponseOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
            <label className="field">
              <span>家长可持续性判断</span>
              <select className="select" value={parentJudgment} onChange={(event) => setParentJudgment(event.target.value as TaskParentJudgment | '')}>
                <option value="">请选择</option>
                {parentJudgmentOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
          </div>
        </>
      ) : null}
      {action === 'skipped' || needsAdjustmentReason ? (
        <label className="field">
          <span>{action === 'skipped' ? '未执行原因' : '需要调整的原因'}</span>
          <select className="select" value={adjustmentReason} onChange={(event) => setAdjustmentReason(event.target.value as TaskAdjustmentReason | '')}>
            <option value="">请选择</option>
            {adjustmentReasonOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </select>
        </label>
      ) : null}
      <label className="field">
        <span>补充一句观察（可选）</span>
        <input
          className="input"
          value={observation}
          maxLength={FEEDBACK_NOTE_MAX_LENGTH}
          onChange={(event) => setObservation(event.target.value)}
          placeholder={action === 'done' ? '例如：先连接后恢复得更快，但连续执行有点累' : '例如：今天回家太晚，没有进入这个场景'}
          disabled={saving || disabled}
        />
      </label>
      <div className="task-row-actions">
        <small className={`field-hint ${observation.length >= FEEDBACK_NOTE_MAX_LENGTH * 0.9 ? 'warning' : ''}`.trim()}>
          {observation.length}/{FEEDBACK_NOTE_MAX_LENGTH}
        </small>
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          取消
        </button>
        <button className="button button-primary" type="button" onClick={save} disabled={!canSave}>
          <Save size={16} />
          {saving ? '保存中' : '保存反馈'}
        </button>
      </div>
      {!canSave ? <small className="field-hint">{action === 'done' ? '请选择帮助程度、孩子反应和家长判断。' : '请选择未执行原因。'}</small> : null}
    </div>
  );
}
