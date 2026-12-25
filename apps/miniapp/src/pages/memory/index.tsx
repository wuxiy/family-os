import { useState } from 'react';
import Taro, { useDidShow, useRouter } from '@tarojs/taro';
import { Input, Text, Textarea, View } from '@tarojs/components';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import type { MemoryCandidate } from '@family-os/types';
import { api, ApiException } from '../../lib/api-client';
import { useRequireSession } from '../../hooks/useAuth';
import NavBar from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import ConfirmDialog from '../../components/ConfirmDialog';
import './index.scss';

export default function MemoryPage() {
  useRequireSession();
  const queryClient = useQueryClient();

  const candidates = useQuery<MemoryCandidate[]>({
    queryKey: ['memory-candidates', 'pending'],
    queryFn: () => api.get<MemoryCandidate[]>('/memory-candidates?status=pending'),
  });

  useDidShow(() => {
    void candidates.refetch();
  });

  const [busyId, setBusyId] = useState<number | null>(null);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const [editContent, setEditContent] = useState('');
  const [sensitiveConfirm, setSensitiveConfirm] = useState<MemoryCandidate | null>(null);
  const [error, setError] = useState('');

  const { id } = useRouter().params;
  const pending = candidates.data ?? [];
  const current = id === undefined ? pending[0] ?? null
    : pending.find((item) => String(item.id) === id && item.status === 'pending') ?? null;
  const editing = current !== null && editingId === current.id;
  const sensitive = current?.sensitivityLevel === 'sensitive';

  function startEdit() {
    if (current === null) {
      return;
    }
    setEditTitle(current.title);
    setEditContent(current.content);
    setEditingId(current.id);
  }

  async function saveEdit() {
    if (!editing || current === null || busyId !== null || editTitle.trim() === '' || editContent.trim() === '') {
      return;
    }
    setBusyId(current.id);
    setError('');
    try {
      await api.patch(`/memory-candidates/${current.id}`, {
        title: editTitle.trim(),
        content: editContent.trim(),
      });
      setEditingId(null);
      await queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    } catch (exception) {
      handleError(exception, '保存失败，请重试。');
    } finally {
      setBusyId(null);
    }
  }

  async function confirm(candidate: MemoryCandidate, confirmSensitive: boolean) {
    if (busyId !== null) {
      return;
    }
    setBusyId(candidate.id);
    setError('');
    try {
      await api.post(`/memory-candidates/${candidate.id}/confirm`, { confirmSensitive });
      setSensitiveConfirm(null);
      await Taro.showToast({ title: '已存入家庭记忆', icon: 'none' });
      await queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    } catch (exception) {
      handleError(exception, '确认失败，请重试。');
    } finally {
      setBusyId(null);
    }
  }

  async function reject(candidate: MemoryCandidate) {
    if (busyId !== null) {
      return;
    }
    setBusyId(candidate.id);
    setError('');
    try {
      await api.patch(`/memory-candidates/${candidate.id}`, { status: 'rejected' });
      await Taro.showToast({ title: '已忽略', icon: 'none' });
      await queryClient.invalidateQueries({ queryKey: ['memory-candidates'] });
    } catch (exception) {
      handleError(exception, '操作失败，请重试。');
    } finally {
      setBusyId(null);
    }
  }

  function handleError(exception: unknown, fallback: string) {
    if (exception instanceof ApiException && exception.status === 401) {
      return;
    }
    setError(exception instanceof ApiException ? exception.message : fallback);
  }

  const confirmDisabled = busyId !== null || (editing && (editTitle.trim() === '' || editContent.trim() === ''));

  return (
    <View className="screen">
      <NavBar title="记忆候选" />
      <View className="page-pad">
        {candidates.isLoading && candidates.data === undefined ? (
          <View className="memory-skeleton">
            <Skeleton height={14} width="30%" />
            <Skeleton height={28} width="80%" />
            <Skeleton height={100} />
            <Skeleton height={44} />
          </View>
        ) : candidates.isError ? (
          <View className="error-block">
            <Text className="error-block__message">记忆候选加载失败，请稍后重试。</Text>
            <Text className="text-link" aria-role="button" onClick={() => void candidates.refetch()}>
              重试
            </Text>
          </View>
        ) : current === null ? (
          <View className="memory-empty">
            <Text className="memory-empty__title">{id === undefined ? '没有待确认的记忆' : '该候选已处理或不再可用'}</Text>
            <Text className="privacy-copy">AI 从记录中提取的候选，只有你确认后才会进入长期家庭记忆。</Text>
          </View>
        ) : (
          <>
            <View className="page-head">
              <Text className="page-head__eyeline">
                来自 {current.journalDate} · 还有 {(candidates.data ?? []).length} 条待确认
              </Text>
              <Text className="page-title memory-title">{current.title}</Text>
            </View>

            {editing ? (
              <View className="memory-edit">
                <Input className="input" value={editTitle} maxlength={120} onInput={(event) => setEditTitle(event.detail.value)} />
                <Textarea
                  className="input memory-edit__content"
                  value={editContent}
                  maxlength={2000}
                  onInput={(event) => setEditContent(event.detail.value)}
                />
                <View className="memory-edit__actions">
                  <Text
                    className="button button--secondary memory-edit__action"
                    aria-role="button"
                    onClick={() => {
                      setEditTitle(current.title);
                      setEditContent(current.content);
                      setEditingId(null);
                    }}
                  >
                    取消
                  </Text>
                  <Text
                    className={`button button--primary memory-edit__action${confirmDisabled ? ' button--disabled' : ''}`}
                    aria-role="button"
                    aria-disabled={confirmDisabled}
                    onClick={saveEdit}
                  >
                    保存修改
                  </Text>
                </View>
              </View>
            ) : (
              <>
                <View className="reading-copy">
                  <Text className="reading-copy__p">{current.content}</Text>
                </View>
                <Text className="memory-meta">
                  {sensitive ? '敏感候选 · 需要二次确认' : current.sensitivityLevel === 'private' ? '私密候选 · 家庭可见' : '普通候选 · 家庭可见'}
                  {current.reason !== null ? ` · ${current.reason}` : ''}
                </Text>
                <Text className="text-link" aria-role="button" onClick={startEdit}>
                  编辑内容
                </Text>
                {error !== '' && <Text className="memory-error">{error}</Text>}
                <View className="decision-dock">
                  <Text
                    className={`button button--secondary${busyId !== null ? ' button--disabled' : ''}`}
                    aria-role="button"
                    aria-disabled={busyId !== null}
                    onClick={() => reject(current)}
                  >
                    暂不保存
                  </Text>
                  <Text
                    className={`button button--primary${busyId !== null ? ' button--disabled' : ''}`}
                    aria-role="button"
                    aria-disabled={busyId !== null}
                    onClick={() => {
                      if (sensitive) {
                        setSensitiveConfirm(current);
                      } else {
                        void confirm(current, false);
                      }
                    }}
                  >
                    {busyId === current.id ? '处理中' : '确认保存'}
                  </Text>
                </View>
              </>
            )}
          </>
        )}
      </View>

      {sensitiveConfirm !== null && sensitiveConfirm.id === current?.id && sensitive && (
        <ConfirmDialog
          title="确认保存敏感记忆？"
          body="这条候选被标记为敏感内容。确认后进入长期家庭记忆，家庭内可见。"
          confirmLabel="仍要保存"
          submitting={busyId !== null}
          onConfirm={() => confirm(sensitiveConfirm, true)}
          onCancel={() => setSensitiveConfirm(null)}
        />
      )}
    </View>
  );
}
