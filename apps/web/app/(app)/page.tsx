'use client';

import type { AiSettings, AiSuggestion, DailyJournal, FeedbackRequest, JournalDayStatus, MemoryCandidate } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarDays, ChevronDown, PenLine } from 'lucide-react';
import Link from 'next/link';
import type { ReactNode } from 'react';
import { useId } from 'react';
import { toast } from 'sonner';
import { TomorrowActionCard } from '@/components/home/TomorrowActionCard';
import { ApiException, api } from '@/lib/api-client';

export default function HomePage() {
  const queryClient = useQueryClient();
  const suggestionQueryKey = ['suggestion', 'family-local-date'];
  const { data: suggestion, isLoading } = useQuery<AiSuggestion | null>({
    queryKey: suggestionQueryKey,
    queryFn: () => api.get<AiSuggestion | null>('/suggestions'),
  });
  const { data: recentJournals = [], isLoading: isLoadingRecentJournals } = useQuery<DailyJournal[]>({
    queryKey: ['journals', 'recent-home', 7],
    queryFn: () => api.get<DailyJournal[]>('/journals?days=7'),
  });
  const { data: candidates = [] } = useQuery<MemoryCandidate[]>({
    queryKey: ['memory-candidates', 'pending'],
    queryFn: () => api.get<MemoryCandidate[]>('/memory-candidates?status=pending'),
  });
  const { data: recentDays = [], isLoading: isLoadingRecentDays } = useQuery<JournalDayStatus[]>({
    queryKey: ['journal-days', 7],
    queryFn: () => api.get<JournalDayStatus[]>('/journals/recent-days?days=7'),
  });
  const { data: aiSettings } = useQuery<AiSettings>({
    queryKey: ['ai-settings'],
    queryFn: () => api.get<AiSettings>('/ai/settings'),
  });
  const feedback = useMutation({
    mutationFn: ({ suggestion, request }: { suggestion: AiSuggestion; request: FeedbackRequest }) =>
      api.patch<AiSuggestion>(`/suggestions/${suggestion.id}`, request),
    onMutate: async ({ suggestion, request }) => {
      await queryClient.cancelQueries({ queryKey: suggestionQueryKey });
      const previousSuggestion = queryClient.getQueryData<AiSuggestion | null>(suggestionQueryKey);
      queryClient.setQueryData<AiSuggestion>(suggestionQueryKey, {
        ...suggestion,
        status: request.status ?? suggestion.status,
        feedbackScore: request.feedbackScore ?? suggestion.feedbackScore,
        feedbackNote: request.feedbackNote?.trim() || null,
      });
      return { previousSuggestion };
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(suggestionQueryKey, updated);
      queryClient.invalidateQueries({ queryKey: suggestionQueryKey });
      toast.success('反馈已保存');
    },
    onError: (error, _payload, context) => {
      queryClient.setQueryData(suggestionQueryKey, context?.previousSuggestion ?? null);
      toast.error(error instanceof ApiException ? error.error.message : '反馈保存失败');
    },
  });

  return (
    <div className="page-stack">
      <header className="page-header">
        <div>
          <h1 className="page-title">今日家庭</h1>
          <p className="muted">每天只抓一件真正值得做的事。</p>
        </div>
        <Link href="/journal" className="button button-primary">
          <PenLine size={17} />
          记录今天
        </Link>
      </header>

      <div className="grid-two">
        <div className="page-stack">
          {suggestion ? (
            <TomorrowActionCard
              suggestion={suggestion}
              onFeedbackSave={(currentSuggestion, request) =>
                feedback.mutateAsync({ suggestion: currentSuggestion, request })
              }
            />
          ) : (
            <section className="panel state-box">
              {isLoading ? '正在读取今日建议...' : '今天还没有可执行建议。先记录，再到 AI 总结生成。'}
            </section>
          )}
          <MobileFold summary="最近记录">
            <span className="section-label">最近记录</span>
            {isLoadingRecentJournals ? <p className="muted">正在读取最近记录...</p> : null}
            {!isLoadingRecentJournals && recentJournals.length === 0 ? (
              <p className="muted">过去 7 天还没有记录。</p>
            ) : null}
            {recentJournals[0] ? (
              <div className="page-stack">
                <div>
                  <h2 className="panel-title">{recentJournals[0].journalDate}</h2>
                  <p>{recentJournals[0].content}</p>
                </div>
                <div className="chip-row">
                  {(recentJournals[0].tags ?? []).map((tag) => (
                    <span key={tag} className="chip">
                      {tag}
                    </span>
                  ))}
                  {recentJournals[0].mood ? <span className="chip">{recentJournals[0].mood}</span> : null}
                </div>
              </div>
            ) : null}
          </MobileFold>
          <MobileFold summary="过去 7 天状态">
            <h2 className="panel-title">过去 7 天状态</h2>
            <div className="chip-row" aria-label="记录状态示意">
              {isLoadingRecentDays ? <span className="chip">读取中</span> : null}
              {recentDays.map((day) => (
                <span key={day.date} className={`chip ${day.recorded ? 'selected' : ''}`}>
                  <CalendarDays size={14} />
                  {formatShortDate(day.date)}
                  {day.recorded ? `${day.journalCount} 条` : '待补'}
                </span>
              ))}
            </div>
          </MobileFold>
        </div>

        <aside className="page-stack">
          <MobileFold summary={`待确认记忆候选 · ${candidates.length}`}>
            <Link href="/memory" className="fold-action-link" aria-label="查看记忆候选">
              <span className="section-label">待确认记忆候选</span>
              <h2 className="action-title" style={{ color: 'var(--accent)' }}>
                {candidates.length}
              </h2>
              <p className="muted">人工确认后才会进入长期家庭记忆。</p>
            </Link>
          </MobileFold>
          <MobileFold summary="AI Provider">
            <span className="section-label">AI Provider</span>
            <h2 className="panel-title">{formatProvider(aiSettings?.provider)}</h2>
            <p className="muted">
              {aiSettings
                ? `${aiSettings.modelName} · ${aiSettings.cloudAllowed ? '云模型已允许' : '云模型已禁用'}`
                : '正在读取模型状态...'}
            </p>
            {aiSettings ? (
              <div className="chip-row">
                <span className={`chip ${aiSettings.apiKeyConfigured ? 'selected' : 'warning'}`}>
                  {aiSettings.apiKeyConfigured ? 'API Key 已配置' : 'API Key 未配置'}
                </span>
                <span className={`chip ${aiSettings.fakeResponseEnabled ? 'warning' : 'selected'}`}>
                  {aiSettings.fakeResponseEnabled ? 'Fake AI 开启' : '真实模型'}
                </span>
              </div>
            ) : null}
          </MobileFold>
        </aside>
      </div>
    </div>
  );
}

function formatShortDate(value: string) {
  const [, month, day] = value.split('-');
  return `${month}/${day}`;
}

function formatProvider(value: string | undefined) {
  if (!value) {
    return 'DeepSeek';
  }
  return value === 'deepseek' ? 'DeepSeek' : value;
}

function MobileFold({ summary, children }: { summary: ReactNode; children: ReactNode }) {
  const id = useId();

  return (
    <section className="panel mobile-fold">
      <input id={id} className="mobile-fold-toggle" type="checkbox" />
      <label className="mobile-fold-summary" htmlFor={id}>
        <span>{summary}</span>
        <ChevronDown size={16} />
      </label>
      <div className="mobile-fold-content">{children}</div>
    </section>
  );
}
