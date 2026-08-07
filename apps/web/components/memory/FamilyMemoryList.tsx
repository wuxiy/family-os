'use client';

import type { FamilyMemory, MemoryUpdateRequest, Sensitivity } from '@family-os/types';
import { Edit3, Save, Trash2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { todayIso } from '@/lib/date';

export function FamilyMemoryList({
  memories,
  isLoading,
  disabled,
  onEdit,
  onDelete,
}: {
  memories: FamilyMemory[];
  isLoading: boolean;
  disabled?: boolean;
  onEdit: (payload: { id: number; request: MemoryUpdateRequest }) => void;
  onDelete: (id: number) => void;
}) {
  if (isLoading) {
    return <section className="panel state-box">正在读取已保存记忆...</section>;
  }

  if (memories.length === 0) {
    return <section className="panel state-box">还没有已保存的家庭记忆。</section>;
  }

  return (
    <div className="candidate-list">
      {memories.map((memory) => (
        <FamilyMemoryItem key={memory.id} memory={memory} disabled={disabled} onEdit={onEdit} onDelete={onDelete} />
      ))}
    </div>
  );
}

function FamilyMemoryItem({
  memory,
  disabled,
  onEdit,
  onDelete,
}: {
  memory: FamilyMemory;
  disabled?: boolean;
  onEdit: (payload: { id: number; request: MemoryUpdateRequest }) => void;
  onDelete: (id: number) => void;
}) {
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(memory.title);
  const [content, setContent] = useState(memory.content);
  const [occurredDate, setOccurredDate] = useState(memory.occurredDate);
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(memory.sensitivityLevel);
  const [tagsText, setTagsText] = useState((memory.tags ?? []).join('、'));
  const maxDate = todayIso();

  useEffect(() => {
    if (!editing) {
      setTitle(memory.title);
      setContent(memory.content);
      setOccurredDate(memory.occurredDate);
      setSensitivityLevel(memory.sensitivityLevel);
      setTagsText((memory.tags ?? []).join('、'));
    }
  }, [memory.title, memory.content, memory.occurredDate, memory.sensitivityLevel, memory.tags, editing]);

  if (editing) {
    return (
      <article className="card candidate-item">
        <div className="form-row">
          <input className="input" value={title} onChange={(event) => setTitle(event.target.value)} />
          <input
            className="input"
            type="date"
            value={occurredDate}
            max={maxDate}
            onChange={(event) => setOccurredDate(event.target.value)}
          />
        </div>
        <textarea className="textarea" value={content} onChange={(event) => setContent(event.target.value)} />
        <div className="form-row">
          <input
            className="input"
            placeholder="标签，用顿号或逗号分隔"
            value={tagsText}
            onChange={(event) => setTagsText(event.target.value)}
          />
          <select
            className="select"
            value={sensitivityLevel}
            onChange={(event) => setSensitivityLevel(event.target.value as Sensitivity)}
          >
            <option value="normal">normal</option>
            <option value="private">private</option>
            <option value="sensitive">sensitive</option>
          </select>
        </div>
        <div className="button-row">
          <button
            className="button button-primary"
            type="button"
            disabled={disabled || !title.trim() || !content.trim()}
            onClick={() => {
              onEdit({
                id: memory.id,
                request: {
                  title,
                  content,
                  occurredDate,
                  sensitivityLevel,
                  tags: parseTags(tagsText),
                },
              });
              setEditing(false);
            }}
          >
            <Save size={16} />
            保存编辑
          </button>
          <button className="button button-secondary" type="button" disabled={disabled} onClick={() => setEditing(false)}>
            取消
          </button>
        </div>
      </article>
    );
  }

  return (
    <article className="card candidate-item">
      <div className="candidate-header">
        <div>
          <h2 className="panel-title">{memory.title}</h2>
          <p className="muted">发生日期：{memory.occurredDate}</p>
        </div>
        <span className={`chip ${memory.sensitivityLevel === 'sensitive' ? 'warning' : 'selected'}`}>
          {sensitivityLabel(memory.sensitivityLevel)}
        </span>
      </div>
      <p>{memory.content}</p>
      {(memory.tags ?? []).length > 0 ? (
        <div className="chip-row">
          {(memory.tags ?? []).map((tag) => (
            <span key={tag} className="chip">
              {tag}
            </span>
          ))}
        </div>
      ) : null}
      <div className="button-row">
        <button className="button button-secondary" type="button" disabled={disabled} onClick={() => setEditing(true)}>
          <Edit3 size={16} />
          编辑
        </button>
        <button className="button button-danger" type="button" disabled={disabled} onClick={() => onDelete(memory.id)}>
          <Trash2 size={16} />
          删除
        </button>
      </div>
    </article>
  );
}

function parseTags(value: string) {
  return value
    .split(/[、,，]/)
    .map((tag) => tag.trim())
    .filter(Boolean);
}
