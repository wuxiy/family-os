'use client';

import type { FamilyMember, TaskDraft, TaskRequest } from '@family-os/types';
import { Sparkles } from 'lucide-react';
import type { FormEvent } from 'react';
import { useState } from 'react';
import { TaskDraftConfirmPanel } from './TaskDraftConfirmPanel';

export function AiInbox({
  draft,
  members,
  disabled,
  errorMessage,
  isCreating,
  isDrafting,
  onCancelDraft,
  onConfirmDraft,
  onDraft,
}: {
  draft: TaskDraft | null;
  members: FamilyMember[];
  disabled?: boolean;
  errorMessage?: string | null;
  isCreating: boolean;
  isDrafting: boolean;
  onCancelDraft: () => void;
  onConfirmDraft: (request: TaskRequest) => Promise<unknown>;
  onDraft: (input: string) => Promise<unknown>;
}) {
  const [input, setInput] = useState('');
  const canSubmit = input.trim().length > 0 && !disabled && !isDrafting && !isCreating;

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canSubmit) {
      return;
    }
    try {
      await onDraft(input.trim());
      setInput('');
    } catch {
      // The page-level mutation owns the visible error state.
    }
  }

  return (
    <div className="page-stack">
      <section className="panel ai-inbox-panel">
        <form className="ai-inbox-form" onSubmit={submit}>
          <label className="field">
            <span>AI Inbox</span>
            <input
              className="input"
              value={input}
              maxLength={240}
              onChange={(event) => setInput(event.target.value)}
              placeholder="交代一件家里的事..."
              disabled={disabled || isDrafting || isCreating}
            />
          </label>
          <button className="button button-primary" type="submit" disabled={!canSubmit}>
            <Sparkles size={16} />
            {isDrafting ? '生成中' : '生成任务草稿'}
          </button>
        </form>
        {errorMessage ? <div className="notice failed">{errorMessage}</div> : null}
      </section>
      {draft ? (
        <TaskDraftConfirmPanel
          draft={draft}
          members={members}
          disabled={disabled || isCreating || isDrafting}
          onCancel={onCancelDraft}
          onConfirm={onConfirmDraft}
        />
      ) : null}
    </div>
  );
}
