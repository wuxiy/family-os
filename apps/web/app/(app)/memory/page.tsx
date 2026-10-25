'use client';

import type { ConfirmMemoryCandidateRequest, FamilyMemory, MemoryCandidate, MemoryUpdateRequest } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCheck } from 'lucide-react';
import { useState } from 'react';
import { toast } from 'sonner';
import { FamilyMemoryList } from '@/components/memory/FamilyMemoryList';
import { MemoryBulkConfirmDialog } from '@/components/memory/MemoryBulkConfirmDialog';
import { MemoryCandidateList } from '@/components/memory/MemoryCandidateList';
import { QueryState } from '@/components/ui/query-state';
import { ApiException, api } from '@/lib/api-client';

export default function MemoryPage() {
  const queryClient = useQueryClient();
  const queryKey = ['memory-candidates', 'pending'];
  const memoriesQueryKey = ['family-memories', 'recent'];
  const [bulkOpen, setBulkOpen] = useState(false);
  const [bulkRunning, setBulkRunning] = useState(false);
  const candidatesQuery = useQuery<MemoryCandidate[]>({
    queryKey,
    queryFn: () => api.get<MemoryCandidate[]>('/memory-candidates?status=pending'),
  });
  const candidates = candidatesQuery.data ?? [];
  // 只有普通敏感等级的候选可批量确认；私密/敏感必须逐条。
  const bulkCandidates = candidates.filter((candidate) => candidate.sensitivityLevel === 'normal');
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

  // 逐条串行调用既有确认 API；语义与单条确认完全一致。
  async function confirmAllBulk() {
    setBulkRunning(true);
    let done = 0;
    try {
      for (const candidate of bulkCandidates) {
        try {
          await confirm.mutateAsync({ id: candidate.id });
          done += 1;
        } catch {
          break;
        }
      }
    } finally {
      setBulkRunning(false);
      setBulkOpen(false);
      if (done > 0) {
        toast.success(`已保存 ${done} 条记忆`);
      }
      if (done < bulkCandidates.length) {
        toast.error(`有 ${bulkCandidates.length - done} 条未保存，请逐条处理`);
      }
    }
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
        <div className="page-header">
          <div>
            <span className="section-label">待确认</span>
            <h2 className="panel-title">{candidatesQuery.isLoading ? '正在读取记忆候选' : candidatesQuery.isError && !candidatesQuery.data ? '记忆候选暂不可用' : `${candidates.length} 条记忆候选`}</h2>
          </div>
          {bulkCandidates.length >= 2 ? (
            <button className="button button-secondary" type="button" onClick={() => setBulkOpen(true)}>
              <CheckCheck size={17} />
              确认本页全部（{bulkCandidates.length} 条普通）
            </button>
          ) : null}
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
            disabled={confirm.isPending || reject.isPending || edit.isPending || bulkRunning}
            onConfirm={confirm.mutate}
            onReject={reject.mutate}
            onEdit={edit.mutate}
          />
        </QueryState>
      </section>

      <MemoryBulkConfirmDialog
        candidates={bulkCandidates}
        open={bulkOpen}
        running={bulkRunning}
        onClose={() => {
          if (!bulkRunning) setBulkOpen(false);
        }}
        onConfirmAll={confirmAllBulk}
      />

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
