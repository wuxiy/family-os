'use client';

import type { FamilyMember, FamilyTask, Sensitivity, TaskPatchRequest, TaskRequest } from '@family-os/types';
import { Save } from 'lucide-react';
import { useEffect, useId, useState } from 'react';
import { AssigneeSelect } from './AssigneeSelect';
import { sensitivityLabel } from './task-copy';

type TaskEditorSubmit = TaskRequest | TaskPatchRequest;

export function TaskEditor({
  task,
  members,
  disabled,
  onSubmit,
  onCancel,
}: {
  task?: FamilyTask;
  members: FamilyMember[];
  disabled?: boolean;
  onSubmit: (request: TaskEditorSubmit) => Promise<unknown>;
  onCancel?: () => void;
}) {
  const titleId = useId();
  const [title, setTitle] = useState(task?.title ?? '');
  const [description, setDescription] = useState(task?.description ?? '');
  const [assignedMemberId, setAssignedMemberId] = useState(task?.assignedMemberId?.toString() ?? '');
  const [dueDate, setDueDate] = useState(task?.dueDate ?? '');
  const [dueTime, setDueTime] = useState(task?.dueTime?.slice(0, 5) ?? '');
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(task?.sensitivityLevel ?? 'normal');
  const [saving, setSaving] = useState(false);
  const canSave = title.trim().length > 0 && !saving && !disabled;

  useEffect(() => {
    setTitle(task?.title ?? '');
    setDescription(task?.description ?? '');
    setAssignedMemberId(task?.assignedMemberId?.toString() ?? '');
    setDueDate(task?.dueDate ?? '');
    setDueTime(task?.dueTime?.slice(0, 5) ?? '');
    setSensitivityLevel(task?.sensitivityLevel ?? 'normal');
  }, [task?.id, task?.title, task?.description, task?.assignedMemberId, task?.dueDate, task?.dueTime, task?.sensitivityLevel]);

  async function submit() {
    if (!canSave) {
      return;
    }
    setSaving(true);
    try {
      const payload = {
        title: title.trim(),
        description: description.trim() || null,
        assignedMemberId: assignedMemberId ? Number(assignedMemberId) : null,
        dueDate: dueDate || null,
        dueTime: dueTime || null,
        sensitivityLevel,
        ...(task ? {} : { sourceType: 'manual' as const, sourceId: null }),
      };
      await onSubmit(payload);
      if (!task) {
        setTitle('');
        setDescription('');
        setAssignedMemberId('');
        setDueDate('');
        setDueTime('');
        setSensitivityLevel('normal');
      }
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="panel task-editor-panel">
      <div>
        <span className="section-label">{task ? '编辑任务' : '手动新建任务'}</span>
        <h2 className="panel-title">{task ? task.title : '交代一件需要跟进的事'}</h2>
      </div>
      <div className="form-grid">
        <label className="field" htmlFor={titleId}>
          <span>标题</span>
          <input
            id={titleId}
            className="input"
            value={title}
            maxLength={120}
            onChange={(event) => setTitle(event.target.value)}
            placeholder="例如：今晚 8 点开始睡前流程"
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
            placeholder="补充执行细节，可留空"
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
        {onCancel ? (
          <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
            取消
          </button>
        ) : null}
        <button className="button button-primary" type="button" onClick={submit} disabled={!canSave}>
          <Save size={16} />
          {saving ? '保存中' : task ? '保存修改' : '创建任务'}
        </button>
      </div>
    </section>
  );
}
