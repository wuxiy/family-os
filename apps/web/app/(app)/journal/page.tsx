'use client';

import type { DailyJournal, FamilyMember, JournalRequest } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Edit3, Sprout, Trash2 } from 'lucide-react';
import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useEffect, useMemo, useState } from 'react';
import { toast } from 'sonner';
import { moodLabel } from '@/lib/journal-copy';
import { CloudPermission, useCloudPermission } from '@/components/ui/CloudPermission';
import { DailyJournalForm } from '@/components/journal/DailyJournalForm';
import { QueryState } from '@/components/ui/query-state';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { ApiException, api } from '@/lib/api-client';
import { dateParamOrToday, todayIso } from '@/lib/date';

export default function JournalPage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [defaultJournalDate, setDefaultJournalDate] = useState(() => todayIso());
  const [selectedDate, setSelectedDate] = useState(() => todayIso());
  const [editing, setEditing] = useState<DailyJournal | null>(null);
  const permission = useCloudPermission();
  const { data: members = [], isError: membersFailed, refetch: retryMembers } = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const journalQueryKey = ['journals', selectedDate];
  const { data: journals = [], isLoading: isLoadingJournals, error: journalsError, refetch: refetchJournals } = useQuery<DailyJournal[]>({
    queryKey: journalQueryKey,
    queryFn: () => api.get<DailyJournal[]>(`/journals?date=${selectedDate}`),
  });
  const memberById = useMemo(() => new Map(members.map((member) => [member.id, member.displayName])), [members]);

  const createJournal = useMutation({
    mutationFn: (request: JournalRequest) => api.post<DailyJournal>('/journals', request),
  });

  const updateJournal = useMutation({
    mutationFn: (payload: { id: number; request: JournalRequest }) =>
      api.put<DailyJournal>(`/journals/${payload.id}`, payload.request),
  });

  const deleteJournal = useMutation({
    mutationFn: (journal: DailyJournal) => api.del<void>(`/journals/${journal.id}`),
  });

  async function submit(request: JournalRequest) {
    try {
      if (editing) {
        const previousDate = editing.journalDate;
        await updateJournal.mutateAsync({ id: editing.id, request });
        setEditing(null);
        toast.success('记录已更新');
        await refreshJournalState(request.journalDate, previousDate);
      } else {
        await createJournal.mutateAsync(request);
        toast.success('已记录');
        await refreshJournalState(request.journalDate);
      }
      setSelectedDate(request.journalDate);
      return true;
    } catch (error) {
      toast.error(error instanceof ApiException ? error.error.message : '保存失败');
      return false;
    }
  }

  function remove(journal: DailyJournal) {
    toast('确认删除这条记录？', {
      action: {
        label: '删除',
        onClick: () => {
          void confirmRemove(journal);
        },
      },
    });
  }

  async function confirmRemove(journal: DailyJournal) {
    try {
      await deleteJournal.mutateAsync(journal);
      if (editing?.id === journal.id) {
        setEditing(null);
      }
      await refreshJournalState(journal.journalDate);
      toast.success('记录已删除');
    } catch (error) {
      toast.error(error instanceof ApiException ? error.error.message : '删除失败');
    }
  }

  async function refreshJournalState(date: string, previousDate?: string) {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['journals', date] }),
      previousDate && previousDate !== date
        ? queryClient.invalidateQueries({ queryKey: ['journals', previousDate] })
        : Promise.resolve(),
      queryClient.invalidateQueries({ queryKey: ['journals', 'recent-home'] }),
      queryClient.invalidateQueries({ queryKey: ['journal-days', 7] }),
      queryClient.invalidateQueries({ queryKey: ['summary', date] }),
      previousDate && previousDate !== date
        ? queryClient.invalidateQueries({ queryKey: ['summary', previousDate] })
        : Promise.resolve(),
    ]);
  }

  const initialValue = useMemo(() => (editing ? journalToRequest(editing) : undefined), [editing]);
  const submitting = createJournal.isPending || updateJournal.isPending;

  useEffect(() => {
    const requestedDate = initialDate();
    setDefaultJournalDate(requestedDate);
    setSelectedDate(requestedDate);
  }, []);

  return (
    <div className="page-stack journal-page">
      <header className="page-header">
        <div>
          <h1 className="page-title">记录今天</h1>
          <p className="muted">3-5 分钟，写下真实发生的事。</p>
        </div>
        <Link href="/child" className="button button-secondary">
          <Sprout size={17} />
          小小少年记录
        </Link>
      </header>
      <div className="grid-two">
        <DailyJournalForm
          members={members}
          permissionNotice={<CloudPermission permission={permission} />}
          onRetryMembers={membersFailed ? () => void retryMembers() : undefined}
          submitting={submitting}
          defaultJournalDate={defaultJournalDate}
          initialValue={initialValue}
          submitLabel={editing ? '保存修改' : '保存，再记一条'}
          summarizeLabel={editing ? '保存并去总结' : '去生成今日总结'}
          resetLabel={editing ? '取消编辑' : '清空'}
          onSubmit={submit}
          onDone={(date) => router.push(`/summary?date=${date}`)}
          onCancelEdit={() => setEditing(null)}
          onDateChange={setSelectedDate}
        />

        <section className="panel page-stack">
          <div>
            <h2 className="panel-title">{selectedDate} 的记录</h2>
          </div>
          <QueryState
            isLoading={isLoadingJournals}
            error={journalsError}
            isEmpty={journals.length === 0}
            empty="这一天还没有记录。"
            errorTitle="当天记录加载失败"
            onRetry={() => refetchJournals()}
          >
            <div className="candidate-list">
              {journals.map((journal) => (
                <article key={journal.id} className="card candidate-item">
                  <div className="candidate-header">
                    <div>
                      <div className="chip-row">
                        {journal.authorMemberId ? (
                          <span className="chip selected">{memberById.get(journal.authorMemberId) ?? '记录人'}</span>
                        ) : null}
                        {journal.mood ? <span className="chip">{moodLabel(journal.mood)}</span> : null}
                        {journal.hasConflict ? <span className="chip warning">冲突</span> : null}
                      </div>
                    </div>
                    <div className="button-row">
                      <button
                        className="button button-secondary icon-button"
                        type="button"
                        aria-label="编辑记录"
                        onClick={() => setEditing(journal)}
                      >
                        <Edit3 size={16} />
                      </button>
                      <button
                        className="button button-danger icon-button"
                        type="button"
                        aria-label="删除记录"
                        disabled={deleteJournal.isPending}
                        onClick={() => remove(journal)}
                      >
                        <Trash2 size={16} />
                      </button>
                    </div>
                  </div>
                  <p>{journal.content}</p>
                  <div className="chip-row">
                    {(journal.tags ?? []).map((tag) => (
                      <span key={tag} className="chip">
                        {tag}
                      </span>
                    ))}
                    <span className={`chip ${journal.sensitivityLevel === 'sensitive' ? 'warning' : ''}`}>
                      {sensitivityLabel(journal.sensitivityLevel)}
                    </span>
                    <span className={`chip ${journal.aiAllowed ? 'selected' : 'warning'}`}>
                      {journal.aiAllowed ? '可 AI 分析' : '不进 AI'}
                    </span>
                    <span className={`chip ${journal.memoryCandidateAllowed ? 'selected' : 'warning'}`}>
                      {journal.memoryCandidateAllowed ? '可进记忆候选' : '不进记忆'}
                    </span>
                  </div>
                </article>
              ))}
            </div>
          </QueryState>
        </section>
      </div>
    </div>
  );
}

function journalToRequest(journal: DailyJournal): JournalRequest {
  return {
    journalDate: journal.journalDate,
    authorMemberId: journal.authorMemberId,
    content: journal.content,
    involvedMemberIds: journal.involvedMemberIds ?? [],
    tags: journal.tags ?? [],
    mood: journal.mood,
    hasConflict: journal.hasConflict,
    memorableMoment: journal.memorableMoment,
    tomorrowAttention: journal.tomorrowAttention,
    sensitivityLevel: journal.sensitivityLevel,
    aiAllowed: journal.aiAllowed,
    memoryCandidateAllowed: journal.memoryCandidateAllowed,
  };
}

function initialDate() {
  const today = todayIso();
  if (typeof window === 'undefined') {
    return today;
  }
  return dateParamOrToday(window.location.search);
}
