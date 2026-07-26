'use client';

import type {
  FamilyList,
  FamilyListItem,
  FamilyListItemPatchRequest,
  FamilyListPatchRequest,
  FamilyListRequest,
  FamilyListStatus,
  FamilyMember,
  FamilyTask,
  TaskFeedbackRequest,
  TaskPatchRequest,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ClipboardList, ListChecks, Plus } from 'lucide-react';
import type { ReactNode } from 'react';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { FamilyListCard } from '@/components/lists/FamilyListCard';
import { FamilyListEditor } from '@/components/lists/FamilyListEditor';
import { TaskEditor } from '@/components/tasks/TaskEditor';
import { TaskSection } from '@/components/tasks/TaskSection';
import { ApiException, api } from '@/lib/api-client';
import {
  addFamilyListItem,
  archiveFamilyList,
  createFamilyList,
  deleteFamilyListItem,
  listFamilyLists,
  reopenFamilyList,
  updateFamilyList,
  updateFamilyListItem,
} from '@/lib/family-lists';
import { archiveTask, completeTask, createTask, listTasks, skipTask, updateTask } from '@/lib/tasks';

type PlanView = 'tasks' | 'lists';
type TaskTab = 'today' | 'overdue' | 'pending' | 'completed';
type ListTab = Extract<FamilyListStatus, 'active' | 'completed'>;

const TASK_TABS: Array<{ value: TaskTab; label: string }> = [
  { value: 'today', label: '今天' },
  { value: 'overdue', label: '逾期' },
  { value: 'pending', label: '待处理' },
  { value: 'completed', label: '已完成' },
];

const LIST_TABS: Array<{ value: ListTab; label: string }> = [
  { value: 'active', label: '使用中' },
  { value: 'completed', label: '已完成' },
];

export default function TasksPage() {
  const queryClient = useQueryClient();
  const [activeView, setActiveView] = useState<PlanView>('tasks');
  const [activeTaskTab, setActiveTaskTab] = useState<TaskTab>('today');
  const [activeListTab, setActiveListTab] = useState<ListTab>('active');
  const [showCreateTask, setShowCreateTask] = useState(false);
  const [showCreateList, setShowCreateList] = useState(false);
  const [editingTask, setEditingTask] = useState<FamilyTask | null>(null);
  const [editingList, setEditingList] = useState<FamilyList | null>(null);

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    if (params.get('view') === 'lists') {
      setActiveView('lists');
    }
    if (params.get('create') === '1') {
      setActiveView('lists');
      setShowCreateList(true);
    }
  }, []);

  const { data: members = [] } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
    enabled: activeView === 'tasks',
  });
  const todayQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'today'],
    queryFn: () => listTasks({ scope: 'today' }),
    enabled: activeView === 'tasks',
  });
  const overdueQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'overdue'],
    queryFn: () => listTasks({ scope: 'overdue' }),
    enabled: activeView === 'tasks',
  });
  const pendingQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'pending'],
    queryFn: () => listTasks({ scope: 'pending' }),
    enabled: activeView === 'tasks',
  });
  const completedQuery = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'completed'],
    queryFn: () => listTasks({ scope: 'completed' }),
    enabled: activeView === 'tasks',
  });
  const activeListsQuery = useQuery<FamilyList[]>({
    queryKey: ['family-lists', 'active'],
    queryFn: () => listFamilyLists('active'),
    enabled: activeView === 'lists',
  });
  const completedListsQuery = useQuery<FamilyList[]>({
    queryKey: ['family-lists', 'completed'],
    queryFn: () => listFamilyLists('completed'),
    enabled: activeView === 'lists',
  });

  const createTaskMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      toast.success('任务已创建');
      setShowCreateTask(false);
      invalidateTasks(queryClient);
    },
    onError: showError('任务创建失败'),
  });
  const updateTaskMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskPatchRequest }) => updateTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已更新');
      setEditingTask(null);
      invalidateTasks(queryClient);
    },
    onError: showError('任务更新失败'),
  });
  const completeTaskMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskFeedbackRequest }) =>
      completeTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已完成');
      invalidateTasks(queryClient);
      invalidateSuggestions(queryClient);
    },
    onError: showError('任务完成失败'),
  });
  const skipTaskMutation = useMutation({
    mutationFn: ({ task, request }: { task: FamilyTask; request: TaskFeedbackRequest }) =>
      skipTask(task.id, request),
    onSuccess: () => {
      toast.success('任务已跳过');
      invalidateTasks(queryClient);
      invalidateSuggestions(queryClient);
    },
    onError: showError('任务跳过失败'),
  });
  const archiveTaskMutation = useMutation({
    mutationFn: (task: FamilyTask) => archiveTask(task.id),
    onSuccess: () => {
      toast.success('任务已归档');
      invalidateTasks(queryClient);
    },
    onError: showError('任务归档失败'),
  });

  const createListMutation = useMutation({
    mutationFn: (request: FamilyListRequest) => createFamilyList(request),
    onSuccess: () => {
      toast.success('清单已创建');
      setShowCreateList(false);
      invalidateLists(queryClient);
    },
    onError: showError('清单创建失败'),
  });
  const updateListMutation = useMutation({
    mutationFn: ({ list, request }: { list: FamilyList; request: FamilyListPatchRequest }) =>
      updateFamilyList(list.id, request),
    onSuccess: () => {
      toast.success('清单已更新');
      setEditingList(null);
      invalidateLists(queryClient);
    },
    onError: showError('清单更新失败'),
  });
  const addListItemMutation = useMutation({
    mutationFn: ({ list, content }: { list: FamilyList; content: string }) =>
      addFamilyListItem(list.id, { content, quantity: null, note: null }),
    onSuccess: () => invalidateLists(queryClient),
    onError: showError('添加清单条目失败'),
  });
  const updateListItemMutation = useMutation({
    mutationFn: ({
      list,
      item,
      request,
    }: {
      list: FamilyList;
      item: FamilyListItem;
      request: FamilyListItemPatchRequest;
    }) => updateFamilyListItem(list.id, item.id, request),
    onSuccess: (updated) => {
      if (updated.status === 'completed') {
        toast.success('清单已完成');
      }
      invalidateLists(queryClient);
    },
    onError: showError('清单条目更新失败'),
  });
  const deleteListItemMutation = useMutation({
    mutationFn: ({ list, item }: { list: FamilyList; item: FamilyListItem }) =>
      deleteFamilyListItem(list.id, item.id),
    onSuccess: () => {
      toast.success('清单条目已删除');
      invalidateLists(queryClient);
    },
    onError: showError('清单条目删除失败'),
  });
  const reopenListMutation = useMutation({
    mutationFn: (list: FamilyList) => reopenFamilyList(list.id),
    onSuccess: () => {
      toast.success('清单已重新打开');
      invalidateLists(queryClient);
    },
    onError: showError('清单重新打开失败'),
  });
  const archiveListMutation = useMutation({
    mutationFn: (list: FamilyList) => archiveFamilyList(list.id),
    onSuccess: () => {
      toast.success('清单已归档');
      invalidateLists(queryClient);
    },
    onError: showError('清单归档失败'),
  });

  const taskData = currentTaskData(activeTaskTab, {
    today: todayQuery.data ?? [],
    overdue: overdueQuery.data ?? [],
    pending: pendingQuery.data ?? [],
    completed: completedQuery.data ?? [],
  });
  const listData = activeListTab === 'active' ? activeListsQuery.data ?? [] : completedListsQuery.data ?? [];
  const taskDisabled =
    createTaskMutation.isPending ||
    updateTaskMutation.isPending ||
    completeTaskMutation.isPending ||
    skipTaskMutation.isPending ||
    archiveTaskMutation.isPending;
  const listDisabled =
    createListMutation.isPending ||
    updateListMutation.isPending ||
    addListItemMutation.isPending ||
    updateListItemMutation.isPending ||
    deleteListItemMutation.isPending ||
    reopenListMutation.isPending ||
    archiveListMutation.isPending;

  return (
    <div className="page-stack">
      <header className="page-header">
        <div>
          <h1 className="page-title">家庭计划</h1>
          <p className="muted">把今天要做的事和需要准备的东西放在一起。</p>
        </div>
        <button
          className="button button-primary"
          type="button"
          onClick={() => {
            if (activeView === 'tasks') {
              setShowCreateTask(true);
            } else {
              setShowCreateList(true);
            }
          }}
        >
          <Plus size={17} />
          {activeView === 'tasks' ? '新建任务' : '新建清单'}
        </button>
      </header>

      <div className="task-tabs plan-view-tabs" role="tablist" aria-label="家庭计划类型">
        <button
          className={`task-tab ${activeView === 'tasks' ? 'active' : ''}`}
          type="button"
          role="tab"
          aria-selected={activeView === 'tasks'}
          onClick={() => setActiveView('tasks')}
        >
          <ClipboardList size={15} />
          任务
        </button>
        <button
          className={`task-tab ${activeView === 'lists' ? 'active' : ''}`}
          type="button"
          role="tab"
          aria-selected={activeView === 'lists'}
          onClick={() => setActiveView('lists')}
        >
          <ListChecks size={15} />
          清单
        </button>
      </div>

      {activeView === 'tasks' ? (
        <>
          <div className="task-tabs" role="tablist" aria-label="任务范围">
            {TASK_TABS.map((tab) => (
              <button
                key={tab.value}
                className={`task-tab ${activeTaskTab === tab.value ? 'active' : ''}`}
                type="button"
                onClick={() => setActiveTaskTab(tab.value)}
                role="tab"
                aria-selected={activeTaskTab === tab.value}
              >
                {tab.label}
                <span>
                  {taskTabCount(
                    tab.value,
                    todayQuery.data,
                    overdueQuery.data,
                    pendingQuery.data,
                    completedQuery.data,
                  )}
                </span>
              </button>
            ))}
          </div>

          {showCreateTask ? (
            <TaskEditor
              members={members}
              disabled={taskDisabled}
              onSubmit={(request) => createTaskMutation.mutateAsync(request as TaskRequest)}
              onCancel={() => setShowCreateTask(false)}
            />
          ) : null}

          {editingTask ? (
            <TaskEditor
              task={editingTask}
              members={members}
              disabled={taskDisabled}
              onSubmit={(request) =>
                updateTaskMutation.mutateAsync({ task: editingTask, request: request as TaskPatchRequest })
              }
              onCancel={() => setEditingTask(null)}
            />
          ) : null}

          <TaskSection
            title={taskSectionTitle(activeTaskTab)}
            description={taskSectionDescription(activeTaskTab)}
            empty={taskEmptyState(activeTaskTab)}
            tasks={taskData}
            members={members}
            disabled={taskDisabled}
            onArchive={(task) => archiveTaskMutation.mutateAsync(task)}
            onComplete={(task, request) => completeTaskMutation.mutateAsync({ task, request })}
            onEdit={setEditingTask}
            onSkip={(task, request) => skipTaskMutation.mutateAsync({ task, request })}
          />
        </>
      ) : (
        <>
          <div className="task-tabs" role="tablist" aria-label="清单范围">
            {LIST_TABS.map((tab) => {
              const count = tab.value === 'active'
                ? activeListsQuery.data?.length ?? 0
                : completedListsQuery.data?.length ?? 0;
              return (
                <button
                  key={tab.value}
                  className={`task-tab ${activeListTab === tab.value ? 'active' : ''}`}
                  type="button"
                  role="tab"
                  aria-selected={activeListTab === tab.value}
                  onClick={() => setActiveListTab(tab.value)}
                >
                  {tab.label}
                  <span>{count}</span>
                </button>
              );
            })}
          </div>

          {showCreateList ? (
            <FamilyListEditor
              disabled={listDisabled}
              onCancel={() => setShowCreateList(false)}
              onCreate={(request) => createListMutation.mutateAsync(request)}
              onUpdate={async () => undefined}
            />
          ) : null}

          {editingList ? (
            <FamilyListEditor
              key={editingList.id}
              list={editingList}
              disabled={listDisabled}
              onCancel={() => setEditingList(null)}
              onCreate={async () => undefined}
              onUpdate={(request) => updateListMutation.mutateAsync({ list: editingList, request })}
            />
          ) : null}

          <section className="task-section">
            <div>
              <h2 className="panel-title">{activeListTab === 'active' ? '使用中的清单' : '已完成清单'}</h2>
              <p className="muted">
                {activeListTab === 'active'
                  ? '按准备日期查看，逐项勾选；最后一项完成后会自动收束。'
                  : '已完成清单保留结果，需要时可以重新打开。'}
              </p>
            </div>
            {listData.length === 0 ? (
              <div className="panel state-box family-list-empty">
                <ListChecks size={20} />
                <span>
                  {activeListTab === 'active'
                    ? '还没有使用中的清单。可以手动新建，或在首页交代一次准备事项。'
                    : '还没有已完成清单。'}
                </span>
              </div>
            ) : (
              <div className="family-list-grid">
                {listData.map((list) => (
                  <FamilyListCard
                    key={list.id}
                    list={list}
                    disabled={listDisabled}
                    onAddItem={(content) => addListItemMutation.mutateAsync({ list, content })}
                    onArchive={() => archiveListMutation.mutateAsync(list)}
                    onDeleteItem={(item) => deleteListItemMutation.mutateAsync({ list, item })}
                    onEdit={() => setEditingList(list)}
                    onReopen={() => reopenListMutation.mutateAsync(list)}
                    onToggleItem={(item) =>
                      updateListItemMutation.mutateAsync({ list, item, request: { checked: !item.checked } })
                    }
                    onUpdateItem={(item, content) =>
                      updateListItemMutation.mutateAsync({ list, item, request: { content } })
                    }
                  />
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}

function currentTaskData(tab: TaskTab, data: Record<TaskTab, FamilyTask[]>) {
  return data[tab];
}

function taskTabCount(
  tab: TaskTab,
  today: FamilyTask[] | undefined,
  overdue: FamilyTask[] | undefined,
  pending: FamilyTask[] | undefined,
  completed: FamilyTask[] | undefined,
) {
  const source: Record<TaskTab, FamilyTask[] | undefined> = { today, overdue, pending, completed };
  return source[tab]?.length ?? 0;
}

function taskSectionTitle(tab: TaskTab) {
  const titles: Record<TaskTab, string> = {
    today: '今日任务',
    overdue: '逾期任务',
    pending: '待处理任务',
    completed: '已完成 / 已跳过',
  };
  return titles[tab];
}

function taskSectionDescription(tab: TaskTab) {
  const descriptions: Record<TaskTab, string> = {
    today: '今天最需要跟进的家庭行动。',
    overdue: '已经过期但还未处理的任务。',
    pending: '所有待处理任务，包括未设日期的事项。',
    completed: '已完成和已跳过的任务会保留反馈。',
  };
  return descriptions[tab];
}

function taskEmptyState(tab: TaskTab) {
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

function invalidateTasks(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['tasks'] });
}

function invalidateLists(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['family-lists'] });
}

function invalidateSuggestions(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['suggestion'] });
}

function showError(fallback: string) {
  return (error: Error) => {
    toast.error(error instanceof ApiException ? error.error.message : fallback);
  };
}
