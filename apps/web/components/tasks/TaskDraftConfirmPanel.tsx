'use client';

import type { FamilyMember, Sensitivity, TaskDraft, TaskRequest } from '@family-os/types';
import { CheckCircle2 } from 'lucide-react';
import { useEffect, useId, useRef, useState } from 'react';
import { AssigneeSelect } from './AssigneeSelect';
import { sensitivityLabel } from './task-copy';

export function TaskDraftConfirmPanel({
  draft,
  sourceDraftKey,
  members,
  disabled,
  onCancel,
  onConfirm,
}: {
  draft: TaskDraft;
  sourceDraftKey?: string | null;
  members: FamilyMember[];
  disabled?: boolean;
  onCancel: () => void;
  onConfirm: (request: TaskRequest) => Promise<unknown>;
}) {
  const titleId = useId();
  const titleInput = useRef<HTMLInputElement>(null);
  const [title, setTitle] = useState(draft.title);
  const [description, setDescription] = useState(draft.description ?? '');
  const [assignedMemberId, setAssignedMemberId] = useState(draft.assignedMemberId?.toString() ?? '');
  const [dueDate, setDueDate] = useState(draft.dueDate ?? '');
  const [dueTime, setDueTime] = useState(draft.dueTime?.slice(0, 5) ?? '');
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(draft.sensitivityLevel);
  const [saving, setSaving] = useState(false);
  const canSave = title.trim().length > 0 && !saving && !disabled;

  useEffect(() => {
    setTitle(draft.title);
    setDescription(draft.description ?? '');
    setAssignedMemberId(draft.assignedMemberId?.toString() ?? '');
    setDueDate(draft.dueDate ?? '');
    setDueTime(draft.dueTime?.slice(0, 5) ?? '');
    setSensitivityLevel(draft.sensitivityLevel);
    window.requestAnimationFrame(() => titleInput.current?.focus());
  }, [draft]);

  async function confirm() {
    if (!canSave) {
      return;
    }
    setSaving(true);
    try {
      await onConfirm({
        title: title.trim(),
        description: description.trim() || null,
        assignedMemberId: assignedMemberId ? Number(assignedMemberId) : null,
        dueDate: dueDate || null,
        dueTime: dueTime || null,
        sourceType: draft.sourceType,
        sourceId: draft.sourceId,
        sensitivityLevel,
        sourceDraftKey: sourceDraftKey ?? null,
        decisionContext: draft.decisionContext,
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="panel task-draft-panel">
      <div>
        <span className="section-label">确认任务草稿</span>
        <h2 className="panel-title">AI 已整理为任务，确认后才会保存。</h2>
      </div>
      {draft.confidence < 0.7 ? (
        <div className="notice">
          <span>AI 不确定细节，请确认后再创建。</span>
        </div>
      ) : null}
      {draft.clarificationQuestion ? <p className="muted">{draft.clarificationQuestion}</p> : null}
      <div className="form-grid">
        <label className="field" htmlFor={titleId}>
          <span>标题</span>
          <input
            id={titleId}
            ref={titleInput}
            className="input"
            value={title}
            maxLength={120}
            onChange={(event) => setTitle(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>描述</span>
          <textarea
            className="textarea task-textarea-compact"
            value={description}
            maxLength={2000}
            onChange={(event) => setDescription(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <div className="form-row">
          <AssigneeSelect
            members={members}
            value={assignedMemberId}
            disabled={saving || disabled}
            onChange={setAssignedMemberId}
          />
          <label className="field">
            <span>敏感等级</span>
            <select
              className="select"
              value={sensitivityLevel}
              onChange={(event) => setSensitivityLevel(event.target.value as Sensitivity)}
              disabled={saving || disabled}
            >
              {(['normal', 'private', 'sensitive'] as const).map((value) => (
                <option key={value} value={value}>
                  {sensitivityLabel(value)}
                </option>
              ))}
            </select>
          </label>
        </div>
        <div className="form-row">
          <label className="field">
            <span>日期</span>
            <input
              className="input"
              type="date"
              value={dueDate}
              onChange={(event) => setDueDate(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
          <label className="field">
            <span>时间</span>
            <input
              className="input"
              type="time"
              value={dueTime}
              onChange={(event) => setDueTime(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
        </div>
      </div>
      <div className="button-row">
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          稍后
        </button>
        <button className="button button-primary" type="button" onClick={confirm} disabled={!canSave}>
          <CheckCircle2 size={16} />
          {saving ? '创建中' : '确认任务'}
        </button>
      </div>
    </section>
  );
}
