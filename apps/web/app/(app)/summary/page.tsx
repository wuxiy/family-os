'use client';

import type {
  DailyJournal,
  FamilyMember,
  FamilyTask,
  SummaryRequest,
  SummaryResult,
  SummaryView,
  TaskDraft,
  TaskRequest,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CloudPermission, useCloudPermission } from '@/components/ui/CloudPermission';
import { CalendarDays } from 'lucide-react';
import { toast } from 'sonner';
import { AiSummaryPanel } from '@/components/summary/AiSummaryPanel';
import { ApiException, api } from '@/lib/api-client';
import { dateParamOrToday, todayIso } from '@/lib/date';
import { createTask, draftTaskFromSuggestion, listTasks } from '@/lib/tasks';
import { useEffect, useState } from 'react';

export default function SummaryPage() {
  const [date, setDate] = useState(() => initialDate());
  const [taskDraft, setTaskDraft] = useState<TaskDraft | null>(null);
  const queryClient = useQueryClient();
  const queryKey = ['summary', date];
  const maxDate = todayIso();

  useEffect(() => {
    setDate(initialDate());
  }, []);

  const permission = useCloudPermission();
  const { data, error, refetch, isPending } = useQuery<SummaryView>({
    queryKey,
    queryFn: () => api.get<SummaryView>(`/summaries?date=${date}`),
  });
  const { data: journals, isLoading: isLoadingJournals, isError: journalsFailed, refetch: refetchJournals } = useQuery<DailyJournal[]>({
    queryKey: ['journals', date],
    queryFn: () => api.get<DailyJournal[]>(`/journals?date=${date}`),
  });
  const { data: members = [] } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const suggestionId = data?.suggestion?.id ?? null;
  const { data: sourceTasks = [] } = useQuery<FamilyTask[]>({
    queryKey: ['tasks', 'summary-source', suggestionId],
    queryFn: () => listTasks(),
    enabled: suggestionId !== null,
  });
  const sourceTask =
    suggestionId === null
      ? null
      : sourceTasks.find((task) => task.sourceType === 'ai_suggestion' && task.sourceId === suggestionId) ?? null;
  const aiEligibleJournalCount = journals?.filter((journal) => journal.aiAllowed).length;
  const canGenerate = permission.settings?.cloudAllowed === true && !journalsFailed && !!aiEligibleJournalCount;

  const generate = useMutation({
    mutationFn: (targetDate: string) =>
      api.post<SummaryResult>('/summaries', { journalDate: targetDate } satisfies SummaryRequest),
    onSuccess: (result) => {
      const resultQueryKey = ['summary', result.summary.journalDate];
      queryClient.setQueryData<SummaryView>(resultQueryKey, summaryResultToView(result));
      setTaskDraft(null);
      toast.success('总结已生成');
      queryClient.invalidateQueries({ queryKey: resultQueryKey });
      queryClient.invalidateQueries({ queryKey: ['memory-candidates', 'pending'] });
      queryClient.invalidateQueries({ queryKey: ['suggestion'] });
      queryClient.invalidateQueries({ queryKey: ['suggestion', 'family-local-date'] });
    },
    onError: (error) => toast.error(error instanceof ApiException ? error.error.message : '生成失败'),
  });

  const draftTask = useMutation({
    mutationFn: (targetSuggestionId: number) => draftTaskFromSuggestion(targetSuggestionId),
    onSuccess: (draft) => setTaskDraft(draft),
    onError: (error) =>
      toast.error(error instanceof ApiException ? error.error.message : '任务草稿生成失败'),
  });

  const createTaskMutation = useMutation({
    mutationFn: (request: TaskRequest) => createTask(request),
    onSuccess: () => {
      setTaskDraft(null);
      toast.success('任务已加入今日任务');
      queryClient.invalidateQueries({ queryKey: ['tasks'] });
    },
    onError: (error) => toast.error(error instanceof ApiException ? error.error.message : '任务创建失败'),
  });

  useEffect(() => {
    generate.reset();
  }, [date]);

  useEffect(() => {
    setTaskDraft(null);
  }, [date, suggestionId]);

  useEffect(() => {
    if (sourceTask) {
      setTaskDraft(null);
    }
  }, [sourceTask?.id]);

  return (
    <div className="page-stack">
      <header className="page-header">
        <div>
          <h1 className="page-title">AI 总结</h1>
          <p className="muted">手动触发生成，把今天变成明天的一件行动。</p>
        </div>
        <div className="header-actions">
          <label className="chip" aria-label="选择日期">
            <CalendarDays size={16} />
            <input
              className="input"
              style={{ width: 148, padding: 4 }}
              type="date"
              value={date}
              max={maxDate}
              onChange={(e) => setDate(e.target.value)}
            />
          </label>
        </div>
      </header>
      <CloudPermission permission={permission} />
      {data?.summary && journalsFailed && (
        <div className="notice">暂时无法核对可分析的记录。
          <button className="button button-secondary" type="button" onClick={() => void refetchJournals()}>重试读取记录</button>
        </div>
      )}
      <AiSummaryPanel
        reading={isPending}
        onRead={() => void refetch()}
        canGenerate={canGenerate}
        onRetryJournals={() => void refetchJournals()}
        view={data}
        error={error}
        generationError={generate.error}
        isGenerating={generate.isPending}
        isLoadingJournals={isLoadingJournals}
        journalCount={journalsFailed ? undefined : journals?.length}
        aiEligibleJournalCount={aiEligibleJournalCount}
        journalDate={date}
        onGenerate={() => { if (canGenerate && !generate.isPending) generate.mutate(date); }}
        members={members}
        sourceTask={sourceTask}
        taskDraft={taskDraft}
        isDraftingTask={draftTask.isPending}
        isCreatingTask={createTaskMutation.isPending}
        onDraftTask={(targetSuggestionId) => draftTask.mutate(targetSuggestionId)}
        onCancelTaskDraft={() => setTaskDraft(null)}
        onConfirmTaskDraft={(request) => createTaskMutation.mutateAsync(request)}
      />
    </div>
  );
}

function initialDate() {
  const today = todayIso();
  if (typeof window === 'undefined') {
    return today;
  }
  return dateParamOrToday(window.location.search);
}

function summaryResultToView(result: SummaryResult): SummaryView {
  return {
    journalDate: result.summary.journalDate,
    summary: result.summary.output,
    meta: {
      id: result.summary.id,
      modelProvider: result.summary.modelProvider,
      modelName: result.summary.modelName,
      promptVersion: result.summary.promptVersion,
      createdAt: result.summary.createdAt,
      updatedAt: result.summary.updatedAt,
    },
    stale: result.summary.stale,
    suggestion: result.suggestion,
    candidates: result.candidates ?? [],
  };
}
