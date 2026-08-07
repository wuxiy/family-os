'use client';

import type { ReactNode } from 'react';
import { ApiException } from '@/lib/api-client';

/**
 * Unified query-state renderer: loading skeleton, error card with retry,
 * empty state, or children. Every list view should go through this so a
 * failed query can never masquerade as "no data".
 */
export function QueryState({
  isLoading,
  error,
  isEmpty,
  empty,
  errorTitle = '加载失败',
  onRetry,
  children,
}: {
  isLoading?: boolean;
  error?: unknown;
  isEmpty?: boolean;
  empty: ReactNode;
  errorTitle?: string;
  onRetry?: () => void;
  children: ReactNode;
}) {
  if (isLoading) {
    return (
      <div className="task-empty" role="status">
        加载中…
      </div>
    );
  }
  if (error) {
    return (
      <div className="task-empty" role="alert">
        <p>
          <strong>{errorTitle}</strong>
        </p>
        <p className="muted">{errorMessage(error)}</p>
        {onRetry ? (
          <button className="button button-secondary" type="button" onClick={onRetry}>
            重试
          </button>
        ) : null}
      </div>
    );
  }
  if (isEmpty) {
    return <div className="task-empty">{empty}</div>;
  }
  return <>{children}</>;
}

function errorMessage(error: unknown) {
  if (error instanceof ApiException) {
    return error.error.message;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return '请稍后重试';
}
