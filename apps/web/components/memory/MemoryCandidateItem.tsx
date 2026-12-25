'use client';

import type { MemoryCandidate } from '@family-os/types';
import { Check, Edit3, Eye, Save, X } from 'lucide-react';
import { KeyboardEvent, useEffect, useRef, useState } from 'react';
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
  const card = useRef<HTMLElement>(null);
  useEffect(() => {
    if (revealed && candidate.sensitivityLevel === 'sensitive') card.current?.focus();
  }, [revealed, candidate.sensitivityLevel]);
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

  function confirmCandidate() {
    onConfirm({
      id: candidate.id,
      request: candidate.sensitivityLevel === 'sensitive' ? { confirmSensitive: true } : undefined,
    });
  }

  function requestConfirm() {
    if (candidate.sensitivityLevel === 'sensitive' && !confirmArmed) {
      setConfirmArmed(true);
      return;
    }
    confirmCandidate();
  }

  // 键盘顺序审阅：卡片聚焦时 Enter 确认（敏感候选沿用两步）、退格跳过。
  // 仅响应落在卡片本身的按键，不拦截输入框/按钮内的键入。
  function handleCardKeyDown(event: KeyboardEvent<HTMLElement>) {
    if (event.target !== event.currentTarget || editing || disabled) {
      return;
    }
    if (event.key === 'Enter') {
      event.preventDefault();
      if (!revealed) {
        setRevealed(true);
        return;
      }
      requestConfirm();
      return;
    }
    if (event.key === 'Backspace') {
      event.preventDefault();
      onReject(candidate.id);
    }
  }

  if (!revealed) {
    return (
      <article
        className="card candidate-item candidate-review"
        tabIndex={0}
        aria-keyshortcuts="Enter"
        onKeyDown={handleCardKeyDown}
      >
        <div className="candidate-header">
          <div>
            <h2 className="panel-title"><span className="chip warning">敏感</span> 记忆候选已折叠</h2>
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
    <article
      ref={card}
      className="card candidate-item candidate-review"
      tabIndex={0}
      aria-keyshortcuts="Enter Backspace"
      onKeyDown={handleCardKeyDown}
    >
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
          <button className="button button-secondary" type="button" disabled={disabled} onClick={() => { setConfirmArmed(false); setEditing(true); }}>
            <Edit3 size={16} />
            编辑
          </button>
        )}
        <button className="button button-secondary" type="button" disabled={disabled} onClick={() => onReject(candidate.id)}>
          <X size={16} />
          暂不保存
        </button>
        <button className="button button-primary" type="button" disabled={disabled || editing} onClick={requestConfirm}>
          <Check size={16} />
          {candidate.sensitivityLevel === 'sensitive' && confirmArmed ? '再次点击确认保存' : '确认保存'}
        </button>
      </div>
      <p className="candidate-keyboard-hint muted">聚焦卡片后：Enter {candidate.sensitivityLevel === 'sensitive' ? '查看并两步确认' : '确认保存'} · 退格 暂不保存</p>
    </article>
  );
}
