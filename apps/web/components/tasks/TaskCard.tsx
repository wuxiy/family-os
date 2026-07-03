'use client';

import type { FamilyMember, FamilyTask, TaskFeedbackRequest } from '@family-os/types';
import { Archive, CheckCircle2, Circle, Pencil, XCircle } from 'lucide-react';
import { useState } from 'react';
import { TaskFeedbackDialog } from './TaskFeedbackDialog';
import { assigneeName, formatDue, sensitivityLabel, taskSourceLabel, taskStatusLabel } from './task-copy';

export function TaskCard({
  task,
  members,
  disabled,
  onArchive,
  onComplete,
  onEdit,
  onSkip,
  showManagementActions = true,
}: {
  task: FamilyTask;
  members: FamilyMember[];
  disabled?: boolean;
  onArchive?: (task: FamilyTask) => Promise<unknown>;
  onComplete: (task: FamilyTask, request: TaskFeedbackRequest) => Promise<unknown>;
  onEdit?: (task: FamilyTask) => void;
  onSkip: (task: FamilyTask, request: TaskFeedbackRequest) => Promise<unknown>;
  showManagementActions?: boolean;
}) {
  const [feedbackAction, setFeedbackAction] = useState<'done' | 'skipped' | null>(null);
  const assignee = assigneeName(task, members);
  const canAct = task.status === 'pending';
  const canManage = showManagementActions && onArchive && onEdit;

  async function saveFeedback(request: TaskFeedbackRequest) {
    if (feedbackAction === 'done') {
      await onComplete(task, request);
    }
    if (feedbackAction === 'skipped') {
      await onSkip(task, request);
    }
    setFeedbackAction(null);
  }

  return (
    <article className={`task-row task-row-${task.status}`}>
      <div className="task-status-icon" aria-label={taskStatusLabel(task.status)}>
        {task.status === 'done' ? <CheckCircle2 size={19} /> : <Circle size={19} />}
      </div>
      <div className="task-main">
        <div className="task-title-line">
          <strong>{task.title}</strong>
          <span className="chip">{taskStatusLabel(task.status)}</span>
        </div>
        {task.description ? <p className="muted task-description">{task.description}</p> : null}
        <div className="task-meta-row">
          <span className="chip">{formatDue(task)}</span>
          <span className="chip">{taskSourceLabel(task.sourceType)}</span>
          {assignee ? <span className="chip">{assignee}</span> : null}
          <span className={`chip ${task.sensitivityLevel === 'sensitive' ? 'warning' : ''}`}>
            {sensitivityLabel(task.sensitivityLevel)}
          </span>
          {task.feedbackScore ? <span className="chip">反馈 {task.feedbackScore}/5</span> : null}
        </div>
        {feedbackAction ? (
          <TaskFeedbackDialog
            action={feedbackAction}
            disabled={disabled}
            onCancel={() => setFeedbackAction(null)}
            onSave={saveFeedback}
          />
        ) : null}
      </div>
      <div className="task-row-actions">
        {canAct ? (
          <>
            <button
              className="button button-soft"
              type="button"
              onClick={() => setFeedbackAction('done')}
              disabled={disabled}
            >
              <CheckCircle2 size={16} />
              完成
            </button>
            <button
              className="button button-secondary"
              type="button"
              onClick={() => setFeedbackAction('skipped')}
              disabled={disabled}
            >
              <XCircle size={16} />
              跳过
            </button>
          </>
        ) : null}
        {canManage && (task.status === 'pending' || task.status === 'archived') ? (
          <button className="button button-secondary icon-button" type="button" onClick={() => onEdit?.(task)} aria-label="编辑任务" disabled={disabled}>
            <Pencil size={16} />
          </button>
        ) : null}
        {canManage && task.status !== 'archived' ? (
          <button className="button button-secondary icon-button" type="button" onClick={() => onArchive?.(task)} aria-label="归档任务" disabled={disabled}>
            <Archive size={16} />
          </button>
        ) : null}
      </div>
    </article>
  );
}
