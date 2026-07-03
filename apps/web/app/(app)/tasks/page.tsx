'use client';

import type {
  FamilyMember,
  FamilyTask,
  TaskFeedbackRequest,
  TaskPatchRequest,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ClipboardList, Plus } from 'lucide-react';
import { useState } from 'react';
import type { ReactNode } from 'react';
import { toast } from 'sonner';
import { TaskEditor } from '@/components/tasks/TaskEditor';
import { TaskSection } from '@/components/tasks/TaskSection';
import { ApiException, api } from '@/lib/api-client';
import { archiveTask, completeTask, createTask, listTasks, skipTask, updateTask } from '@/lib/tasks';

type TaskTab = 'today' | 'overdue' | 'pending' | 'completed';

const TASK_TABS: Array<{ value: TaskTab; label: string }> = [
  { value: 'today', label: '今天' },
  { value: 'overdue', label: '逾期' },
  { value: 'pending', label: '待处理' },
  { value: 'completed', label: '已完成' },
];

export default function TasksPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState<TaskTab>('today');
  const [showCreate, setShowCreate] = useState(false);
  const [editingTask, setEditingTask] = useState<FamilyTask | null>(null);

  const { data: members = [] } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const todayQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'today'],
    queryFn: () => listTasks({ scope: 'today' }),
  });
  const overdueQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'overdue'],
    queryFn: () => listTasks({ scope: 'overdue' }),
  });
  const pendingQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'pending'],
    queryFn: () => listTasks({ scope: 'pending' }),
  });
  const completedQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'completed'],
    queryFn: () => listTasks({ scope: 'completed' }),
  });

  const createMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      toast.success('任务已创建');
      setShowCreate(false);
      invalidateTasks(queryClient);
    },
    onError: showTaskError('任务创建失败'),
  });
  const updateMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskPatchRequest }) => updateTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已更新');
      setEditingTask(null);
      invalidateTasks(queryClient);
    },
    onError: showTaskError('任务更新失败'),
  });
  const completeMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskFeedbackRequest }) =>
      completeTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已完成');
      invalidateTasks(queryClient);
      invalidateSuggestions(queryClient);
    },
    onError: showTaskError('任务完成失败'),
  });
  const skipMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskFeedbackRequest }) => skipTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已跳过');
      invalidateTasks(queryClient);
      invalidateSuggestions(queryClient);
    },
    onError: showTaskError('任务跳过失败'),
  });
  const archiveMutation = useMutation({
    mutationFn: (task: FamilyTask) => archiveTask(task.id),
    onSuccess: () => {
      toast.success('任务已归档');
      invalidateTasks(queryClient);
    },
    onError: showTaskError('任务归档失败'),
  });

  const current = currentTaskData(activeTab, {
    today: todayQuery.data ?? [],
    overdue: overdueQuery.data ?? [],
    pending: pendingQuery.data ?? [],
    completed: completedQuery.data ?? [],
  });
  const disabled =
    createMutation.isPending ||
    updateMutation.isPending ||
    completeMutation.isPending ||
    skipMutation.isPending ||
    archiveMutation.isPending;

  return (
    <div className="page-stack">
      <header className="page-header">
        <div>
          <h1 className="page-title">任务</h1>
          <p className="muted">把 AI 建议和家里的事务变成今天能跟进的行动。</p>
        </div>
        <button className="button button-primary" type="button" onClick={() => setShowCreate(true)}>
          <Plus size={17} />
          新建任务
        </button>
      </header>

      <div className="task-tabs" role="tablist" aria-label="任务范围">
        {TASK_TABS.map((tab) => (
          <button
            key={tab.value}
            className={`task-tab ${activeTab === tab.value ? 'active' : ''}`}
            type="button"
            onClick={() => setActiveTab(tab.value)}
            role="tab"
            aria-selected={activeTab === tab.value}
          >
            {tab.label}
            <span>{tabCount(tab.value, todayQuery.data, overdueQuery.data, pendingQuery.data, completedQuery.data)}</span>
          </button>
        ))}
      </div>

      {showCreate ? (
        <TaskEditor members={members} disabled={disabled} onSubmit={(request) => createMutation.mutateAsync(request as TaskRequest)} onCancel={() => setShowCreate(false)} />
      ) : null}

      {editingTask ? (
        <TaskEditor
          task={editingTask}
          members={members}
          disabled={disabled}
          onSubmit={(request) =>
            updateMutation.mutateAsync({ task: editingTask, request: request as TaskPatchRequest })
          }
          onCancel={() => setEditingTask(null)}
        />
      ) : null}

      <TaskSection
        title={sectionTitle(activeTab)}
        description={sectionDescription(activeTab)}
        empty={emptyState(activeTab)}
        tasks={current}
        members={members}
        disabled={disabled}
        onArchive={(task) => archiveMutation.mutateAsync(task)}
        onComplete={(task, request) => completeMutation.mutateAsync({ task, request })}
        onEdit={setEditingTask}
        onSkip={(task, request) => skipMutation.mutateAsync({ task, request })}
      />
    </div>
  );
}

function currentTaskData(
  tab: TaskTab,
  data: Record<TaskTab, FamilyTask[]>,
) {
  return data[tab];
}

function tabCount(
  tab: TaskTab,
  today: FamilyTask[] | undefined,
  overdue: FamilyTask[] | undefined,
  pending: FamilyTask[] | undefined,
  completed: FamilyTask[] | undefined,
) {
  const source: Record<TaskTab, FamilyTask[] | undefined> = { today, overdue, pending, completed };
  return source[tab]?.length ?? 0;
}

function sectionTitle(tab: TaskTab) {
  const titles: Record<TaskTab, string> = {
    today: '今日任务',
    overdue: '逾期任务',
    pending: '待处理任务',
    completed: '已完成 / 已跳过',
  };
  return titles[tab];
}

function sectionDescription(tab: TaskTab) {
  const descriptions: Record<TaskTab, string> = {
    today: '今天最需要跟进的家庭行动。',
    overdue: '已经过期但还未处理的任务。',
    pending: '所有待处理任务，包括未设日期的事项。',
    completed: '已完成和已跳过的任务会保留反馈。',
  };
  return descriptions[tab];
}

function emptyState(tab: TaskTab) {
  const states: Record<TaskTab, ReactNode> = {
    today: (
      <>
        <ClipboardList size={20} />
        <span>今天还没有任务。可以从 AI 建议转入，或交代一件家里的事。</span>
      </>
    ),
    overdue: <span>没有逾期任务。</span>,
    pending: <span>没有待处理任务。</span>,
    completed: <span>还没有完成或跳过的任务。</span>,
  };
  return states[tab];
}

function showTaskError(fallback: string) {
  return (error: unknown) => {
    toast.error(error instanceof ApiException ? error.error.message : fallback);
  };
}

function invalidateTasks(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['tasks'] });
}

function invalidateSuggestions(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['suggestion'] });
  queryClient.invalidateQueries({ queryKey: ['summary'] });
}
