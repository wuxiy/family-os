'use client';

import type { MemoryCandidate } from '@family-os/types';
import { Check, Edit3, Eye, Save, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';

type ConfirmPayload = { id: number; request?: { confirmSensitive?: boolean } };

export function MemoryCandidateItem({
  candidate,
  disabled,
  onConfirm,
  onReject,
  onEdit,
}: {
  candidate: MemoryCandidate;
  disabled?: boolean;
  onConfirm: (payload: ConfirmPayload) => void;
  onReject: (id: number) => void;
  onEdit: (payload: { id: number; title: string; content: string }) => void;
}) {
  const [revealed, setRevealed] = useState(candidate.sensitivityLevel !== 'sensitive');
  const [confirmArmed, setConfirmArmed] = useState(false);
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(candidate.title);
  const [content, setContent] = useState(candidate.content);

  useEffect(() => {
    setRevealed(candidate.sensitivityLevel !== 'sensitive');
    setConfirmArmed(false);
    setEditing(false);
  }, [candidate.id, candidate.sensitivityLevel]);

  useEffect(() => {
    if (!editing) {
      setTitle(candidate.title);
      setContent(candidate.content);
    }
  }, [candidate.title, candidate.content, editing]);

  if (!revealed) {
    return (
      <article className="card candidate-item">
        <div className="candidate-header">
          <div>
            <span className="chip warning">敏感</span>
            <h2 className="panel-title">敏感记忆候选已折叠</h2>
            <p className="muted">来源日期：{candidate.journalDate}</p>
          </div>
          <button className="button button-secondary" type="button" onClick={() => setRevealed(true)}>
            <Eye size={16} />
            查看
          </button>
        </div>
      </article>
    );
  }

  return (
    <article className="card candidate-item">
      <div className="candidate-header">
        <div>
          {editing ? (
            <input className="input" value={title} onChange={(event) => setTitle(event.target.value)} />
          ) : (
            <h2 className="panel-title">{candidate.title}</h2>
          )}
          <p className="muted">来源日期：{candidate.journalDate}</p>
        </div>
        <span className={`chip ${candidate.sensitivityLevel === 'sensitive' ? 'warning' : ''}`}>
          {sensitivityLabel(candidate.sensitivityLevel)}
        </span>
      </div>

      {editing ? (
        <textarea className="textarea" value={content} onChange={(event) => setContent(event.target.value)} />
      ) : (
        <p>{candidate.content}</p>
      )}
      {candidate.reason ? <p className="muted">为什么值得保存：{candidate.reason}</p> : null}

      <div className="button-row">
        {editing ? (
          <button
            className="button button-primary"
            type="button"
            disabled={disabled || !title.trim() || !content.trim()}
            onClick={() => {
              onEdit({ id: candidate.id, title, content });
              setEditing(false);
            }}
          >
            <Save size={16} />
            保存编辑
          </button>
        ) : (
          <button className="button button-secondary" type="button" disabled={disabled} onClick={() => setEditing(true)}>
            <Edit3 size={16} />
            编辑
          </button>
        )}
        <button className="button button-danger" type="button" disabled={disabled} onClick={() => onReject(candidate.id)}>
          <X size={16} />
          暂不保存
        </button>
        <button
          className="button button-soft"
          type="button"
          disabled={disabled}
          onClick={() => {
            if (candidate.sensitivityLevel === 'sensitive' && !confirmArmed) {
              setConfirmArmed(true);
              return;
            }
            onConfirm({
              id: candidate.id,
              request: candidate.sensitivityLevel === 'sensitive' ? { confirmSensitive: true } : undefined,
            });
          }}
        >
          <Check size={16} />
          {candidate.sensitivityLevel === 'sensitive' && !confirmArmed ? '再次点击确认保存' : '确认保存'}
        </button>
      </div>
    </article>
  );
}
