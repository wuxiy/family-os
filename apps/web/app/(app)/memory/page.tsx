'use client';

import type { ConfirmMemoryCandidateRequest, FamilyMemory, MemoryCandidate, MemoryUpdateRequest } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { FamilyMemoryList } from '@/components/memory/FamilyMemoryList';
import { MemoryCandidateList } from '@/components/memory/MemoryCandidateList';
import { QueryState } from '@/components/ui/query-state';
import { ApiException, api } from '@/lib/api-client';

export default function MemoryPage() {
  const queryClient = useQueryClient();
  const queryKey = ['memory-candidates', 'pending'];
  const memoriesQueryKey = ['family-memories', 'recent'];
  const candidatesQuery = useQuery<MemoryCandidate[]>({
    queryKey,
    queryFn: () => api.get<MemoryCandidate[]>('/memory-candidates?status=pending'),
  });
  const candidates = candidatesQuery.data ?? [];
  const memoriesQuery = useQuery<FamilyMemory[]>({
    queryKey: memoriesQueryKey,
    queryFn: () => api.get<FamilyMemory[]>('/memories/recent?limit=20'),
  });
  const memories = memoriesQuery.data ?? [];

  const confirm = useMutation({
    mutationFn: (payload: { id: number; request?: ConfirmMemoryCandidateRequest }) =>
      api.post<FamilyMemory>(`/memory-candidates/${payload.id}/confirm`, payload.request ?? {}),
    onMutate: async (payload) => removeCandidateOptimistically(queryClient, queryKey, payload.id),
    onSuccess: (memory) => {
      queryClient.setQueryData<FamilyMemory[]>(memoriesQueryKey, (current = []) => [
        memory,
        ...current.filter((item) => item.id !== memory.id),
      ]);
      toast.success('已保存到家庭记忆');
      queryClient.invalidateQueries({ queryKey });
      queryClient.invalidateQueries({ queryKey: memoriesQueryKey });
    },
    onError: (error, _payload, context) => {
      restoreCandidates(queryClient, queryKey, context);
      toastApiError(error, '保存失败');
    },
  });

  const reject = useMutation({
    mutationFn: (id: number) => api.patch<MemoryCandidate>(`/memory-candidates/${id}`, { status: 'rejected' }),
    onMutate: async (id) => removeCandidateOptimistically(queryClient, queryKey, id),
    onSuccess: () => {
      toast.success('已跳过');
      queryClient.invalidateQueries({ queryKey });
    },
    onError: (error, _id, context) => {
      restoreCandidates(queryClient, queryKey, context);
      toastApiError(error, '跳过失败');
    },
  });

  const edit = useMutation({
    mutationFn: (payload: { id: number; title: string; content: string }) =>
      api.patch<MemoryCandidate>(`/memory-candidates/${payload.id}`, {
        title: payload.title,
        content: payload.content,
      }),
    onMutate: async (payload) => {
      await queryClient.cancelQueries({ queryKey });
      const previousCandidates = queryClient.getQueryData<MemoryCandidate[]>(queryKey);
      queryClient.setQueryData<MemoryCandidate[]>(queryKey, (current = []) =>
        current.map((candidate) =>
          candidate.id === payload.id
            ? { ...candidate, title: payload.title, content: payload.content }
            : candidate,
        ),
      );
      return { previousCandidates };
    },
    onSuccess: () => {
      toast.success('候选已更新');
      queryClient.invalidateQueries({ queryKey });
    },
    onError: (error, _payload, context) => {
      restoreCandidates(queryClient, queryKey, context);
      toastApiError(error, '更新候选失败');
    },
  });

  const editMemory = useMutation({
    mutationFn: (payload: { id: number; request: MemoryUpdateRequest }) =>
      api.patch<FamilyMemory>(`/memories/${payload.id}`, payload.request),
    onSuccess: () => {
      toast.success('家庭记忆已更新');
      queryClient.invalidateQueries({ queryKey: memoriesQueryKey });
    },
    onError: (error) => toastApiError(error, '更新失败'),
  });

  const deleteMemory = useMutation({
    mutationFn: (id: number) => api.del<void>(`/memories/${id}`),
    onSuccess: () => {
      toast.success('家庭记忆已删除');
      queryClient.invalidateQueries({ queryKey: memoriesQueryKey });
    },
    onError: (error) => toastApiError(error, '删除失败'),
  });

  function removeMemory(id: number) {
    toast('确认删除这条家庭记忆吗？', {
      action: { label: '删除', onClick: () => deleteMemory.mutate(id) },
      cancel: { label: '取消', onClick: () => undefined },
    });
  }

  return (
    <div className="page-stack">
      <header className="page-header">
        <div>
          <h1 className="page-title">记忆候选</h1>
          <p className="muted">AI 只提出候选，长期记忆必须由你确认。</p>
        </div>
      </header>
      <section className="page-stack">
        <div>
          <span className="section-label">待确认</span>
          <h2 className="panel-title">{candidatesQuery.isLoading ? '正在读取记忆候选' : candidatesQuery.isError && !candidatesQuery.data ? '记忆候选暂不可用' : `${candidates.length} 条记忆候选`}</h2>
        </div>
        <QueryState
          isLoading={candidatesQuery.isLoading}
          error={candidatesQuery.error}
          isEmpty={false}
          empty={null}
          onRetry={() => candidatesQuery.refetch()}
        >
          <MemoryCandidateList
            candidates={candidates}
            disabled={confirm.isPending || reject.isPending || edit.isPending}
            onConfirm={confirm.mutate}
            onReject={reject.mutate}
            onEdit={edit.mutate}
          />
        </QueryState>
      </section>

      <section className="page-stack">
        <div>
          <span className="section-label">已保存</span>
          <h2 className="panel-title">{memoriesQuery.isLoading ? '正在读取家庭记忆' : memoriesQuery.isError && !memoriesQuery.data ? '家庭记忆暂不可用' : `${memories.length} 条家庭记忆`}</h2>
        </div>
        <FamilyMemoryList
          memories={memories}
          isLoading={memoriesQuery.isLoading}
          error={memoriesQuery.error}
          onRetry={() => memoriesQuery.refetch()}
          disabled={editMemory.isPending || deleteMemory.isPending}
          onEdit={editMemory.mutate}
          onDelete={removeMemory}
        />
      </section>
    </div>
  );
}

function toastApiError(error: unknown, fallback: string) {
  toast.error(error instanceof ApiException ? error.error.message : fallback);
}

async function removeCandidateOptimistically(
  queryClient: ReturnType<typeof useQueryClient>,
  queryKey: string[],
  id: number,
) {
  await queryClient.cancelQueries({ queryKey });
  const previousCandidates = queryClient.getQueryData<MemoryCandidate[]>(queryKey);
  queryClient.setQueryData<MemoryCandidate[]>(queryKey, (current = []) =>
    current.filter((candidate) => candidate.id !== id),
  );
  return { previousCandidates };
}

function restoreCandidates(
  queryClient: ReturnType<typeof useQueryClient>,
  queryKey: string[],
  context: { previousCandidates?: MemoryCandidate[] } | undefined,
) {
  if (context?.previousCandidates) {
    queryClient.setQueryData(queryKey, context.previousCandidates);
  }
}
