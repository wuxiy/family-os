import { useMemo, useState } from 'react';
import Taro, { useDidShow } from '@tarojs/taro';
import { Text, Textarea, View } from '@tarojs/components';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import type { CMemberAiStatus, DailyJournal, FamilyMember, Mood } from '@family-os/types';
import { api, ApiException } from '../../lib/api-client';
import { formatChineseDate, todayIso } from '../../lib/date';
import { useRequireSession } from '../../hooks/useAuth';
import { SafeTop } from '../../components/NavBar';
import Skeleton from '../../components/Skeleton';
import { clearRecordDraft, loadRecordDraft, saveRecordDraft } from '../../lib/drafts';
import './index.scss';

const MOOD_OPTIONS: Array<{ value: Mood; label: string }> = [
  { value: 'relaxed', label: '轻松' },
  { value: 'happy', label: '开心' },
  { value: 'tired', label: '疲惫' },
  { value: 'anxious', label: '焦虑' },
  { value: 'angry', label: '生气' },
  { value: 'sad', label: '难过' },
];

/** 与服务端 JournalService TAGS 枚举一致（育儿/伴侣/老人/冲突/记忆/健康/其他）。 */
const TAG_PRESETS = ['育儿', '伴侣', '老人', '冲突', '记忆', '健康', '其他'];

interface FormState {
  content: string;
  involvedMemberIds: number[];
  tags: string[];
  mood: Mood | null;
  aiAllowed: boolean;
}

function initialForm(): FormState {
  const draft = loadRecordDraft();
  if (draft !== null && draft.content.trim() !== '') {
    return {
      content: draft.content,
      involvedMemberIds: draft.involvedMemberIds,
      tags: draft.tags,
      mood: draft.mood,
      aiAllowed: draft.aiAllowed,
    };
  }
  return { content: '', involvedMemberIds: [], tags: [], mood: null, aiAllowed: true };
}

export default function RecordEditPage() {
  useRequireSession();
  const queryClient = useQueryClient();
  const today = todayIso();
  const [form, setForm] = useState<FormState>(initialForm);
  // 设计结论 #2：次要选择默认折叠为摘要行（「调整 ›」），
  // 草稿里已有选择时直接展开，不强迫二次操作（CEND-UI-005）。
  const initialSelectionCount = () => {
    const draftForm = initialForm();
    return draftForm.involvedMemberIds.length + draftForm.tags.length + (draftForm.mood !== null ? 1 : 0);
  };
  const [detailOpen, setDetailOpen] = useState(initialSelectionCount() > 0);
  const [saving, setSaving] = useState(false);
  const [savedAt, setSavedAt] = useState('');

  const members = useQuery<FamilyMember[]>({
    queryKey: ['members'],
    queryFn: () => api.get<FamilyMember[]>('/members'),
  });
  const aiStatus = useQuery<CMemberAiStatus>({
    queryKey: ['c-ai-status'],
    queryFn: () => api.get<CMemberAiStatus>('/c/ai-status'),
  });

  useDidShow(() => {
    void members.refetch();
  });

  function updateForm(patch: Partial<FormState>) {
    setForm((current) => {
      const next = { ...current, ...patch };
      saveRecordDraft({
        journalDate: today,
        content: next.content,
        involvedMemberIds: next.involvedMemberIds,
        tags: next.tags,
        mood: next.mood,
        aiAllowed: next.aiAllowed,
        hasConflict: false,
        memorableMoment: '',
        tomorrowAttention: '',
        sensitivityLevel: 'normal',
        memoryCandidateAllowed: next.aiAllowed,
      });
      return next;
    });
  }

  function toggleMember(id: number) {
    updateForm({
      involvedMemberIds: form.involvedMemberIds.includes(id)
        ? form.involvedMemberIds.filter((value) => value !== id)
        : [...form.involvedMemberIds, id],
    });
  }

  function toggleTag(tag: string) {
    updateForm({
      tags: form.tags.includes(tag) ? form.tags.filter((value) => value !== tag) : [...form.tags, tag],
    });
  }

  const summaryText = useMemo(() => {
    const memberNames = (members.data ?? [])
      .filter((member) => form.involvedMemberIds.includes(member.id))
      .map((member) => member.displayName);
    const parts: string[] = [];
    if (memberNames.length > 0) {
      parts.push(memberNames.join('、'));
    } else {
      parts.push('未选择成员');
    }
    if (form.tags.length > 0) {
      parts.push(form.tags.join(' · '));
    }
    if (form.mood !== null) {
      parts.push(MOOD_OPTIONS.find((option) => option.value === form.mood)?.label ?? '');
    }
    return parts.filter((part) => part !== '').join(' · ');
  }, [form.involvedMemberIds, form.tags, form.mood, members.data]);

  async function save() {
    if (saving || form.content.trim() === '') {
      return;
    }
    setSaving(true);
    try {
      await api.post<DailyJournal>('/journals', {
        journalDate: today,
        authorMemberId: null,
        content: form.content.trim(),
        involvedMemberIds: form.involvedMemberIds,
        tags: form.tags,
        mood: form.mood,
        hasConflict: false,
        memorableMoment: null,
        tomorrowAttention: null,
        sensitivityLevel: 'normal',
        aiAllowed: form.aiAllowed,
        memoryCandidateAllowed: form.aiAllowed,
      });
      clearRecordDraft();
      setForm({ content: '', involvedMemberIds: [], tags: [], mood: null, aiAllowed: true });
      setSavedAt(new Date().toISOString());
      await queryClient.invalidateQueries({ queryKey: ['journals'] });
    } catch (exception) {
      if (!(exception instanceof ApiException) || exception.status !== 401) {
        await Taro.showToast({
          title: exception instanceof ApiException ? exception.message : '保存失败，请重试',
          icon: 'none',
          duration: 2500,
        });
      }
    } finally {
      setSaving(false);
    }
  }

  return (
    <View className="screen screen--tab">
      <SafeTop />
      <View className="page-pad">
        <View className="page-head">
          <Text className="page-head__eyeline">{formatChineseDate(today)}</Text>
          <Text className="page-title">记录今天</Text>
        </View>

        {savedAt !== '' && (
          <View className="status-banner">
            <Text>已保存到家庭记录</Text>
          </View>
        )}

        <View className="writing-area">
          <Textarea
            className="textarea--writing"
            placeholder="今天发生了什么？"
            value={form.content}
            maxlength={4000}
            onInput={(event) => updateForm({ content: event.detail.value })}
          />
          <Text className="draft-note">{form.content.trim() === '' ? '内容会在本机自动保存草稿' : '草稿已自动保存'}</Text>
        </View>

        {/* 设计 03：次要选择折叠为摘要行（「调整 ›」），点开展开。 */}
        <View
          className="summary-row"
          aria-role="button"
          aria-expanded={detailOpen}
          onClick={() => setDetailOpen(!detailOpen)}
        >
          <Text>{summaryText}</Text>
          <Text className="summary-row__value">{detailOpen ? '收起' : '调整 ›'}</Text>
        </View>

        {members.isError && (
          <Text className="record-chips__hint">成员加载失败，可下拉本页重试；不影响保存。</Text>
        )}

        {detailOpen && (
          <>
            <View className="record-chips">
              <Text className="record-chips__label">涉及成员</Text>
              {members.isLoading && members.data === undefined ? (
                <Skeleton height={44} width="60%" />
              ) : members.data !== undefined ? (
                <View className="chip-row">
                  {(members.data ?? []).map((member) => (
                    <Text
                      key={member.id}
                      className="chip"
                      data-active={form.involvedMemberIds.includes(member.id)}
                      aria-role="button"
                      aria-checked={form.involvedMemberIds.includes(member.id)}
                      onClick={() => toggleMember(member.id)}
                    >
                      {member.displayName}
                    </Text>
                  ))}
                </View>
              ) : null}
            </View>

            <View className="record-chips">
              <Text className="record-chips__label">标签与情绪</Text>
              <View className="chip-row">
                {TAG_PRESETS.map((tag) => (
                  <Text
                    key={tag}
                    className="chip"
                    data-active={form.tags.includes(tag)}
                    aria-role="button"
                    aria-checked={form.tags.includes(tag)}
                    onClick={() => toggleTag(tag)}
                  >
                    {tag}
                  </Text>
                ))}
                {MOOD_OPTIONS.map((option) => (
                  <Text
                    key={option.value}
                    className="chip"
                    data-active={form.mood === option.value}
                    aria-role="button"
                    aria-checked={form.mood === option.value}
                    onClick={() => updateForm({ mood: form.mood === option.value ? null : option.value })}
                  >
                    {option.label}
                  </Text>
                ))}
              </View>
            </View>
          </>
        )}

        <View className="consent-line">
          <Text>允许 AI 分析此记录</Text>
          <Text
            className="text-link"
            aria-role="button"
            aria-label={form.aiAllowed ? '关闭本条记录的 AI 分析' : '开启本条记录的 AI 分析'}
            onClick={() => updateForm({ aiAllowed: !form.aiAllowed })}
          >
            {form.aiAllowed ? '关闭' : '开启'}
          </Text>
        </View>
        {aiStatus.data !== undefined && (
          <Text className="draft-note">
            云端 AI（{aiStatus.data.providerDisplayName}）{aiStatus.data.cloudAllowed ? '已开启' : '已由 Owner 关闭'}
            ；每条记录都可以单独关闭 AI 分析。
          </Text>
        )}

        <View className="primary-dock">
          <Text
            className={`button button--primary button--wide${saving || form.content.trim() === '' ? ' button--disabled' : ''}`}
            aria-role="button"
            aria-disabled={saving || form.content.trim() === ''}
            onClick={save}
          >
            {saving ? '保存中' : '保存记录'}
          </Text>
        </View>
      </View>
    </View>
  );
}
