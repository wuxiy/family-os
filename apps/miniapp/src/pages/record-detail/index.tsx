import { useEffect, useState } from 'react';
import Taro, { useRouter } from '@tarojs/taro';
import { Text, Textarea, View } from '@tarojs/components';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import type { DailyJournal, FamilyMember } from '@family-os/types';
import { api, ApiException } from '../../lib/api-client';
import { formatChineseDate, timeLabel } from '../../lib/date';
import { canModifyJournal, deriveJournalTitle } from '../../lib/journal';
import { useRequireSession, useSessionMe } from '../../hooks/useAuth';
import NavBar from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import ConfirmDialog from '../../components/ConfirmDialog';
import './index.scss';

export default function RecordDetailPage() {
  useRequireSession();
  const router = useRouter();
  const id = Number(router.params.id);
  const queryClient = useQueryClient();
  const me = useSessionMe();
  const members = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });

  const journal = useQuery<DailyJournal>({
    queryKey: ['journal', id],
    queryFn: () => api.get<DailyJournal>(`/journals/${id}`),
    enabled: Number.isSafeInteger(id) && id > 0,
  });

  const [editing, setEditing] = useState(false);
  const [editContent, setEditContent] = useState('');
  const [saving, setSaving] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [notFound, setNotFound] = useState(false);

  useEffect(() => {
    if (journal.error instanceof ApiException && (journal.error.status === 404 || journal.error.code === 'NOT_FOUND')) {
      setNotFound(true);
    }
  }, [journal.error]);

  useEffect(() => {
    if (journal.data !== undefined) {
      setEditContent(journal.data.content);
    }
  }, [journal.data?.id, journal.data?.content]);

  const data = journal.data;
  const mine = data !== undefined && canModifyJournal(data, me.data?.member.memberId ?? null);
  const memberName = (memberId: number | null) =>
    memberId === null ? '' : (members.data ?? []).find((member) => member.id === memberId)?.displayName ?? '';

  async function saveEdit() {
    if (saving || data === undefined || editContent.trim() === '') {
      return;
    }
    setSaving(true);
    try {
      await api.put<DailyJournal>(`/journals/${id}`, {
        journalDate: data.journalDate,
        authorMemberId: data.authorMemberId,
        content: editContent.trim(),
        involvedMemberIds: data.involvedMemberIds ?? [],
        tags: data.tags ?? [],
        mood: data.mood,
        hasConflict: data.hasConflict,
        memorableMoment: data.memorableMoment,
        tomorrowAttention: data.tomorrowAttention,
        sensitivityLevel: data.sensitivityLevel,
        aiAllowed: data.aiAllowed,
        memoryCandidateAllowed: data.memoryCandidateAllowed,
      });
      setEditing(false);
      await queryClient.invalidateQueries({ queryKey: ['journal', id] });
      await queryClient.invalidateQueries({ queryKey: ['journals'] });
    } catch (exception) {
      if (!(exception instanceof ApiException && exception.status === 401)) {
        await Taro.showToast({
          title: exception instanceof ApiException ? exception.message : '保存失败，请重试',
          icon: 'none',
        });
      }
    } finally {
      setSaving(false);
    }
  }

  async function remove() {
    if (deleting) {
      return;
    }
    setDeleting(true);
    try {
      await api.del(`/journals/${id}`);
      await queryClient.invalidateQueries({ queryKey: ['journals'] });
      await Taro.showToast({ title: '记录已删除', icon: 'none' });
      void Taro.navigateBack({ delta: 1 });
    } catch (exception) {
      if (!(exception instanceof ApiException && exception.status === 401)) {
        setDeleting(false);
        await Taro.showToast({
          title: exception instanceof ApiException ? exception.message : '删除失败，请重试',
          icon: 'none',
        });
      }
    }
  }

  if (notFound || !Number.isSafeInteger(id) || id <= 0) {
    return (
      <View className="screen">
        <NavBar title="记录详情" />
        <View className="page-pad">
          <View className="empty-note">记录不存在或已被删除。</View>
          <Text className="text-link" aria-role="button" onClick={() => void Taro.navigateBack({ delta: 1 })}>
            返回记录列表
          </Text>
        </View>
      </View>
    );
  }

  return (
    <View className="screen">
      <NavBar title="记录详情" />
      <View className="page-pad">
        {journal.isLoading && data === undefined ? (
          <View className="detail-skeleton">
            <Skeleton height={14} width="40%" />
            <Skeleton height={28} width="70%" />
            <Skeleton height={140} />
          </View>
        ) : journal.isError ? (
          <View className="error-block">
            <Text className="error-block__message">
              {journal.error instanceof ApiException && journal.error.status === 403
                ? '当前家庭成员身份无权查看该记录。'
                : '记录加载失败，请稍后重试。'}
            </Text>
            <Text className="text-link" aria-role="button" onClick={() => void journal.refetch()}>
              重试
            </Text>
          </View>
        ) : data === undefined ? null : (
          <>
            <View className="page-head">
              <Text className="page-head__eyeline">
                {formatChineseDate(data.journalDate)} {timeLabel(data.createdAt)}
              </Text>
              <Text className="page-title detail-title">{deriveJournalTitle(data.content)}</Text>
              <Text className="detail-meta">
                {memberName(data.authorMemberId) !== '' ? `${memberName(data.authorMemberId)}记录，` : ''}
                {data.aiAllowed ? 'AI 已允许' : 'AI 已关闭'}
              </Text>
            </View>

            {editing ? (
              <View className="detail-edit">
                <Textarea
                  className="textarea--writing"
                  value={editContent}
                  maxlength={4000}
                  onInput={(event) => setEditContent(event.detail.value)}
                />
                <View className="detail-edit__actions">
                  <Text
                    className="button button--secondary detail-edit__action"
                    aria-role="button"
                    onClick={() => {
                      setEditContent(data.content);
                      setEditing(false);
                    }}
                  >
                    取消
                  </Text>
                  <Text
                    className={`button button--primary detail-edit__action${saving || editContent.trim() === '' ? ' button--disabled' : ''}`}
                    aria-role="button"
                    aria-disabled={saving || editContent.trim() === ''}
                    onClick={saveEdit}
                  >
                    {saving ? '保存中' : '保存修改'}
                  </Text>
                </View>
              </View>
            ) : (
              <>
                <View className="reading-copy">
                  {data.content.split(/\n+/).filter((paragraph) => paragraph.trim() !== '').map((paragraph, index) => (
                    <Text key={index} className="reading-copy__p">
                      {paragraph}
                    </Text>
                  ))}
                </View>

                <View className="summary-row">
                  <Text>
                    {(data.involvedMemberIds ?? []).map(memberName).filter((name) => name !== '').join('、') || '未选择成员'} ·{' '}
                    {(data.tags ?? []).join('、') || '无标签'}，家庭可见
                  </Text>
                </View>

                <View className="single-action">
                  <Text
                    className="button button--primary button--wide"
                    aria-role="button"
                    onClick={() => Taro.navigateTo({ url: `/pages/daily-review/index?date=${data.journalDate}` })}
                  >
                    查看当天回顾
                  </Text>
                  {mine && (
                    <View className="detail-own-actions">
                      <Text className="text-link" aria-role="button" onClick={() => setEditing(true)}>
                        编辑记录
                      </Text>
                      <Text className="text-link detail-own-delete" aria-role="button" onClick={() => setConfirmDelete(true)}>
                        删除
                      </Text>
                    </View>
                  )}
                  {!mine && <Text className="draft-note">他人记录为只读；仅本人可编辑或删除。</Text>}
                </View>
              </>
            )}
          </>
        )}
      </View>

      {confirmDelete && data !== undefined && (
        <ConfirmDialog
          title="删除这条记录？"
          body="删除后家庭成员都无法再查看这条记录，此操作不可撤销。"
          confirmLabel="删除记录"
          danger
          submitting={deleting}
          onConfirm={remove}
          onCancel={() => setConfirmDelete(false)}
        />
      )}
    </View>
  );
}
