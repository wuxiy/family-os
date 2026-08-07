'use client';

import type { FamilyMember, FamilyTask, TaskFeedbackRequest } from '@family-os/types';
import type { ReactNode } from 'react';
import { QueryState } from '@/components/ui/query-state';
import { TaskCard } from './TaskCard';

export function TaskSection({
  title,
  description,
  empty,
  tasks,
  members,
  disabled,
  isLoading,
  error,
  onRetry,
  onArchive,
  onComplete,
  onEdit,
  onSkip,
}: {
  title: string;
  description?: string;
  empty: ReactNode;
  tasks: FamilyTask[];
  members: FamilyMember[];
  disabled?: boolean;
  isLoading?: boolean;
  error?: unknown;
  onRetry?: () => void;
  onArchive: (task: FamilyTask) => Promise<unknown>;
  onComplete: (task: FamilyTask, request: TaskFeedbackRequest) => Promise<unknown>;
  onEdit: (task: FamilyTask) => void;
  onSkip: (task: FamilyTask, request: TaskFeedbackRequest) => Promise<unknown>;
}) {
  return (
    <section className="panel task-section">
      <div>
        <span className="section-label">{title}</span>
        {description ? <p className="muted">{description}</p> : null}
      </div>
      <div className="task-list">
        <QueryState isLoading={isLoading} error={error} isEmpty={tasks.length === 0} empty={empty} onRetry={onRetry}>
          {tasks.map((task) => (
            <TaskCard
              key={task.id}
              task={task}
              members={members}
              disabled={disabled}
              onArchive={onArchive}
              onComplete={onComplete}
              onEdit={onEdit}
              onSkip={onSkip}
            />
          ))}
        </QueryState>
      </div>
    </section>
  );
}
