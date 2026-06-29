'use client';

import type { DailyJournal, SummaryRequest, SummaryResult, SummaryView } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarDays, Sparkles } from 'lucide-react';
import { toast } from 'sonner';
import { AiSummaryPanel } from '@/components/summary/AiSummaryPanel';
import { ApiException, api } from '@/lib/api-client';
import { todayIso } from '@/lib/date';
import { useEffect, useState } from 'react';

export default function SummaryPage() {
  const [date, setDate] = useState(() => initialDate());
  const queryClient = useQueryClient();
  const queryKey = ['summary', date];
  const maxDate = todayIso();

  useEffect(() => {
    setDate(initialDate());
  }, []);

  const { data, error } = useQuery<SummaryView>({
    queryKey,
    queryFn: () => api.get<SummaryView>(`/summaries?date=${date}`),
  });
  const { data: journals, isLoading: isLoadingJournals } = useQuery<DailyJournal[]>({
    queryKey: ['journals', date],
    queryFn: () => api.get<DailyJournal[]>(`/journals?date=${date}`),
  });
  const aiEligibleJournalCount = journals?.filter((journal) => journal.aiAllowed).length;
  const noJournalsForEmptySummary = !data?.summary && journals?.length === 0;
  const noAiEligibleJournalsForEmptySummary =
    !data?.summary && journals !== undefined && journals.length > 0 && aiEligibleJournalCount === 0;

  const generate = useMutation({
    mutationFn: (targetDate: string) =>
      api.post<SummaryResult>('/summaries', { journalDate: targetDate } satisfies SummaryRequest),
    onSuccess: (result) => {
      const resultQueryKey = ['summary', result.summary.journalDate];
      queryClient.setQueryData<SummaryView>(resultQueryKey, summaryResultToView(result));
      toast.success('总结已生成');
      queryClient.invalidateQueries({ queryKey: resultQueryKey });
      queryClient.invalidateQueries({ queryKey: ['memory-candidates', 'pending'] });
      queryClient.invalidateQueries({ queryKey: ['suggestion'] });
      queryClient.invalidateQueries({ queryKey: ['suggestion', 'family-local-date'] });
    },
    onError: (error) => toast.error(error instanceof ApiException ? error.error.message : '生成失败'),
  });

  useEffect(() => {
    generate.reset();
  }, [date]);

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
          <button
            className="button button-primary"
            type="button"
            onClick={() => generate.mutate(date)}
            disabled={generate.isPending || noJournalsForEmptySummary || noAiEligibleJournalsForEmptySummary}
          >
            <Sparkles size={17} />
            {generate.isPending ? '生成中' : '生成总结'}
          </button>
        </div>
      </header>
      <AiSummaryPanel
        view={data}
        error={error}
        generationError={generate.error}
        isGenerating={generate.isPending}
        isLoadingJournals={isLoadingJournals}
        journalCount={journals?.length}
        aiEligibleJournalCount={aiEligibleJournalCount}
        journalDate={date}
        onGenerate={() => generate.mutate(date)}
      />
    </div>
  );
}

function initialDate() {
  const today = todayIso();
  if (typeof window === 'undefined') {
    return today;
  }
  const requestedDate = new URLSearchParams(window.location.search).get('date');
  return requestedDate && requestedDate <= today ? requestedDate : today;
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
