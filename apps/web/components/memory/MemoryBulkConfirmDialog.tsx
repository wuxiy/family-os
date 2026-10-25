'use client';

import type { MemoryCandidate } from '@family-os/types';
import { Check } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';

// 两步批量确认：第一步完整列出每条候选（标题+理由+敏感等级），
// 第二步才是显式的"确认全部保存"。仅普通敏感等级候选可进入。
export function MemoryBulkConfirmDialog({
  candidates,
  open,
  running,
  onClose,
  onConfirmAll,
}: {
  candidates: MemoryCandidate[];
  open: boolean;
  running?: boolean;
  onClose: () => void;
  onConfirmAll: () => void;
}) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [armed, setArmed] = useState(false);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      setArmed(false);
      if (typeof dialog.showModal === 'function') {
        dialog.showModal();
      } else {
        dialog.setAttribute('open', '');
      }
    }
    if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={dialogRef}
      className="memory-bulk-dialog"
      aria-labelledby="memory-bulk-title"
      onCancel={onClose}
      onClose={onClose}
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="memory-bulk-body">
        <div>
          <span className="section-label">批量确认</span>
          <h2 id="memory-bulk-title" className="panel-title">
            将保存 {candidates.length} 条记忆候选
          </h2>
          <p className="muted">逐条看过再决定；保存后进入长期家庭记忆。</p>
        </div>
        <ul className="memory-bulk-list">
          {candidates.map((candidate) => (
            <li key={candidate.id} className="memory-bulk-item">
              <div className="candidate-header">
                <div>
                  <h3 className="memory-bulk-item-title">{candidate.title}</h3>
                  <p className="muted">来源日期：{candidate.journalDate}</p>
                </div>
                <span className="chip">{sensitivityLabel(candidate.sensitivityLevel)}</span>
              </div>
              <p>{candidate.content}</p>
              {candidate.reason ? <p className="muted">为什么值得保存：{candidate.reason}</p> : null}
            </li>
          ))}
        </ul>
        <div className="button-row">
          <button className="button button-secondary" type="button" onClick={onClose} disabled={running}>
            取消
          </button>
          {armed ? (
            <button className="button button-primary" type="button" disabled={running} onClick={onConfirmAll}>
              <Check size={16} />
              {running ? '保存中…' : `确认全部保存（${candidates.length} 条）`}
            </button>
          ) : (
            <button className="button button-soft" type="button" onClick={() => setArmed(true)}>
              <Check size={16} />
              我已逐条看过
            </button>
          )}
        </div>
      </div>
    </dialog>
  );
}
