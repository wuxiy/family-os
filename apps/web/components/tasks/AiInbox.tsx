'use client';

import type {
  ActionDraft,
  AiSettings,
  FamilyListRequest,
  FamilyMember,
  TaskRequest,
} from '@family-os/types';
import { useQuery } from '@tanstack/react-query';
import { ClipboardList, Sparkles } from 'lucide-react';
import Link from 'next/link';
import type { FormEvent } from 'react';
import { useState } from 'react';
import { ListDraftConfirmPanel } from '@/components/lists/ListDraftConfirmPanel';
import { api } from '@/lib/api-client';
import { TaskDraftConfirmPanel } from './TaskDraftConfirmPanel';

export function AiInbox({
  draft,
  members,
  providerLabel,
  cloudAllowed,
  disabled,
  errorMessage,
  isCreating,
  isDrafting,
  onCancelDraft,
  onConfirmList,
  onConfirmDraft,
  onDraft,
}: {
  draft: ActionDraft | null;
  members: FamilyMember[];
  providerLabel?: string;
  cloudAllowed?: boolean;
  disabled?: boolean;
  errorMessage?: string | null;
  isCreating: boolean;
  isDrafting: boolean;
  onCancelDraft: () => void;
  onConfirmList: (request: FamilyListRequest) => Promise<unknown>;
  onConfirmDraft: (request: TaskRequest) => Promise<unknown>;
  onDraft: (input: string, preferredType?: 'task' | 'list') => Promise<unknown>;
}) {
  const [input, setInput] = useState('');
  const [lastInput, setLastInput] = useState('');
  // 与首页共享 ['ai-settings'] 缓存，只为拿到云权限的读取中/失败状态。
  const cloudPermissionQuery = useQuery<AiSettings>({
    queryKey: ['ai-settings'],
    queryFn: () => api.get<AiSettings>('/ai/settings'),
  });
  const cloudPermissionStatus = cloudPermissionQuery.isLoading
    ? 'loading'
    : cloudPermissionQuery.isError
      ? 'error'
      : 'ready';
  const cloudPermissionLabel =
    cloudPermissionStatus === 'loading'
      ? '云权限读取中'
      : cloudPermissionStatus === 'error'
        ? '云权限读取失败'
        : cloudAllowed === false
          ? '云模型已关闭'
          : '确认后保存';
  const canSubmit =
    input.trim().length > 0 && !disabled && !isDrafting && !isCreating && cloudPermissionStatus === 'ready' && cloudAllowed === true;

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!canSubmit) {
      return;
    }
    try {
      const normalized = input.trim();
      setLastInput(normalized);
      await onDraft(normalized);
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
            <span className="ai-inbox-label">
              <span>AI Inbox</span>
              <small style={cloudPermissionStatus === 'error' ? { color: 'var(--warning)' } : undefined}>
                {providerLabel ?? 'AI Provider'} · {cloudPermissionLabel}
              </small>
            </span>
            <input
              className="input"
              value={input}
              maxLength={240}
              onChange={(event) => setInput(event.target.value)}
              placeholder="交代一件家里的事..."
              disabled={disabled || isDrafting || isCreating || cloudPermissionStatus !== 'ready' || cloudAllowed !== true}
            />
          </label>
          <button className="button button-primary" type="submit" disabled={!canSubmit}>
            <Sparkles size={16} />
            {isDrafting ? '整理中' : '整理为草稿'}
          </button>
        </form>
        {errorMessage ? <div className="notice failed">{errorMessage}</div> : null}
        {cloudAllowed === false ? (
          <Link className="button button-secondary ai-inbox-manual-link" href="/tasks?view=lists&create=1">
            <ClipboardList size={16} />
            手动新建清单
          </Link>
        ) : null}
      </section>
      {draft?.intent === 'task' ? (
        <TaskDraftConfirmPanel
          key={draft.draftKey}
          draft={draft.taskDraft}
          sourceDraftKey={draft.draftKey}
          members={members}
          disabled={disabled || isCreating || isDrafting}
          onCancel={onCancelDraft}
          onConfirm={onConfirmDraft}
        />
      ) : null}
      {draft?.intent === 'list' ? (
        <ListDraftConfirmPanel
          key={draft.draftKey}
          draft={draft.listDraft}
          draftKey={draft.draftKey}
          disabled={disabled || isCreating || isDrafting}
          onCancel={onCancelDraft}
          onConfirm={onConfirmList}
        />
      ) : null}
      {draft?.intent === 'question' ? (
        <section className="panel action-draft-question">
          <h2 className="panel-title">{draft.question}</h2>
          <p className="muted">当前先支持任务和清单，不会自动创建日程、提醒或组合计划。</p>
          <div className="button-row">
            <button
              className="button button-secondary"
              type="button"
              onClick={() => onDraft(lastInput, 'task')}
              disabled={!lastInput || isDrafting || isCreating || cloudPermissionStatus !== 'ready' || !cloudAllowed}
            >
              按任务整理
            </button>
            <button
              className="button button-primary"
              type="button"
              onClick={() => onDraft(lastInput, 'list')}
              disabled={!lastInput || isDrafting || isCreating || cloudPermissionStatus !== 'ready' || !cloudAllowed}
            >
              按清单整理
            </button>
            <button className="button button-secondary" type="button" onClick={onCancelDraft}>
              取消
            </button>
          </div>
        </section>
      ) : null}
    </div>
  );
}
