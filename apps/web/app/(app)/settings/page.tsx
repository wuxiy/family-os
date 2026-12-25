'use client';

import { CloudPermission, useCloudPermission } from '@/components/ui/CloudPermission';
import type { AiSettings, ApiError, CreatedInviteCode, Family, FamilyMember, Features, InviteCode, MemberRequest, MemberRole } from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Copy, Download, KeyRound, LogOut, Plus, RotateCcw, Save, Trash2 } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { API_BASE, ApiException, api } from '@/lib/api-client';
import { logout } from '@/lib/auth';
import { createInviteCode, listInviteCodes, revokeInviteCode } from '@/lib/invite-codes';
import { todayIso } from '@/lib/date';
import { resetInstallHint } from '@/lib/pwa-install';

const roles: Array<{ value: MemberRole; label: string }> = [
  { value: 'father', label: '爸爸' },
  { value: 'mother', label: '妈妈' },
  { value: 'child', label: '孩子' },
  { value: 'grandmother', label: '奶奶/外婆' },
  { value: 'other', label: '其他' },
];

function emptyMember(): MemberRequest {
  return { displayName: '', role: 'other', birthDate: null, notes: '' };
}

export default function SettingsPage() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { data: family } = useQuery<Family>({ queryKey: ['family'], queryFn: () => api.get('/families/me') });
  const { data: members = [], isError: membersFailed, refetch: retryMembers } = useQuery<FamilyMember[]>({ queryKey: ['members'], queryFn: () => api.get('/members') });
  const permission = useCloudPermission();
  const aiSettings = permission.settings;
  // CEND-AUD-002：/features 是 C 端可用性的唯一来源；关闭时不请求、不渲染
  // 邀请码区块，不把 404 当成空数据。
  const { data: features } = useQuery<Features>({
    queryKey: ['features'],
    queryFn: () => api.get('/features'),
    staleTime: Infinity,
  });
  const cEndEnabled = features?.cEndEnabled === true;
  const inviteCodesQuery = useQuery<InviteCode[]>({
    queryKey: ['invite-codes'],
    queryFn: () => listInviteCodes(),
    enabled: cEndEnabled,
  });
  const inviteCodes = inviteCodesQuery.data ?? [];
  const [familyName, setFamilyName] = useState('');
  const [timezone, setTimezone] = useState('Asia/Shanghai');
  const [newMember, setNewMember] = useState<MemberRequest>(() => emptyMember());
  const [exportMonth, setExportMonth] = useState(() => todayIso().slice(0, 7));
  const [isExporting, setIsExporting] = useState(false);
  const [isExportingFull, setIsExportingFull] = useState(false);
  const [showDanger, setShowDanger] = useState(false);
  const [deletePassword, setDeletePassword] = useState('');
  const [deleteConfirmation, setDeleteConfirmation] = useState('');
  const [inviteMemberId, setInviteMemberId] = useState('');
  const [lastIssuedCode, setLastIssuedCode] = useState<CreatedInviteCode | null>(null);
  const maxDate = todayIso();

  useEffect(() => {
    if (family) {
      setFamilyName(family.name);
      setTimezone(family.timezone);
    }
  }, [family]);

  const saveFamily = useMutation({
    mutationFn: () => api.put<Family>('/families/me', { name: familyName, timezone }),
    onSuccess: () => {
      toast.success('家庭档案已保存');
      queryClient.invalidateQueries({ queryKey: ['family'] });
    },
    onError: (error) => toastApiError(error, '保存家庭档案失败'),
  });

  const createMember = useMutation({
    mutationFn: () => api.post<FamilyMember>('/members', newMember),
    onSuccess: () => {
      setNewMember(emptyMember());
      queryClient.invalidateQueries({ queryKey: ['members'] });
      toast.success('成员已添加');
    },
    onError: (error) => toastApiError(error, '添加成员失败'),
  });

  const updateMember = useMutation({
    mutationFn: (payload: { id: number; request: MemberRequest }) =>
      api.put<FamilyMember>(`/members/${payload.id}`, payload.request),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['members'] });
      toast.success('成员已更新');
    },
    onError: (error) => toastApiError(error, '更新成员失败'),
  });

  const deleteMember = useMutation({
    mutationFn: (id: number) => api.del<void>(`/members/${id}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['members'] });
      toast.success('成员已删除');
    },
    onError: (error) => toastApiError(error, '删除成员失败'),
  });

  const updateCloudPermission = useMutation({
    mutationFn: (allowed: boolean) => api.put<AiSettings>('/ai/settings/cloud-permission', { allowed }),
    onSuccess: (updated) => {
      queryClient.setQueryData(['ai-settings'], updated);
      queryClient.invalidateQueries({ queryKey: ['ai-settings'] });
      toast.success(updated.cloudAllowed ? '云模型已允许' : '云模型已禁用，所有 AI 功能已停用');
    },
    onError: (error) => toastApiError(error, '更新云模型许可失败'),
  });

  const deleteAllData = useMutation({
    mutationFn: () =>
      api.post<{ deleted: boolean }>('/families/me/data-deletion', {
        password: deletePassword,
        confirmation: deleteConfirmation,
      }),
    onSuccess: async () => {
      toast.success('全部家庭数据已删除');
      await logout();
      router.push('/login');
    },
    onError: (error) => toastApiError(error, '删除失败'),
  });

  const createInvite = useMutation({
    mutationFn: (memberId: number) => createInviteCode({ memberId }),
    onSuccess: (issued) => {
      setLastIssuedCode(issued);
      queryClient.invalidateQueries({ queryKey: ['invite-codes'] });
      toast.success(`已为 ${issued.targetMemberName} 生成邀请码`);
    },
    onError: (error) => toastApiError(error, '生成邀请码失败'),
  });

  const revokeInvite = useMutation({
    mutationFn: (id: number) => revokeInviteCode(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['invite-codes'] });
      toast.success('邀请码已撤销');
    },
    onError: (error) => toastApiError(error, '撤销邀请码失败'),
  });

  async function exit() {
    await logout();
    router.push('/login');
  }

  async function exportMarkdown() {
    if (!exportMonth) {
      toast.error('请选择导出月份');
      return;
    }

    setIsExporting(true);
    try {
      const response = await fetch(`${API_BASE}/export/monthly?month=${encodeURIComponent(exportMonth)}`, {
        credentials: 'include',
      });
      if (!response.ok) {
        throw new Error(await readApiErrorMessage(response));
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `familyos-${exportMonth}.md`;
      link.click();
      URL.revokeObjectURL(url);
      toast.success('Markdown 已导出');
    } catch (error) {
      toast.error(error instanceof Error && error.message ? error.message : '导出失败');
    } finally {
      setIsExporting(false);
    }
  }

  async function exportFullJson() {
    setIsExportingFull(true);
    try {
      const response = await fetch(`${API_BASE}/export/full`, { credentials: 'include' });
      if (!response.ok) {
        throw new Error(await readApiErrorMessage(response));
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `familyos-full-export-${todayIso()}.json`;
      link.click();
      URL.revokeObjectURL(url);
      toast.success('完整数据已导出');
    } catch (error) {
      toast.error(error instanceof Error && error.message ? error.message : '导出失败');
    } finally {
      setIsExportingFull(false);
    }
  }

  return (
    <div className="page-stack settings-page">
      <header className="page-header">
        <div>
          <h1 className="page-title">设置</h1>
          <p className="muted">管理家庭成员、云端 AI 许可和你的家庭数据。</p>
        </div>
        <button className="button button-secondary" type="button" onClick={exit}>
          <LogOut size={17} />
          退出
        </button>
      </header>

      <div className="settings-grid">
        <section className="panel form-grid">
          <h2 className="panel-title">家庭档案</h2>
          <label className="field">
            <span>家庭名称</span>
            <input className="input" value={familyName} onChange={(event) => setFamilyName(event.target.value)} />
          </label>
          <label className="field">
            <span>家庭时区</span>
            <input className="input" value={timezone} onChange={(event) => setTimezone(event.target.value)} />
          </label>
          <button
            className="button button-primary"
            type="button"
            disabled={saveFamily.isPending || !familyName.trim()}
            onClick={() => saveFamily.mutate()}
          >
            <Save size={17} />
            {saveFamily.isPending ? '保存中' : '保存家庭档案'}
          </button>
        </section>

        <section className="panel form-grid">
          <h2 className="panel-title">家庭成员</h2>
          {membersFailed && <button type="button" className="button button-secondary" onClick={() => void retryMembers()}>成员读取失败，重试</button>}
          <div className="candidate-list">
            {members.map((member) => (
              <details key={member.id} className="member-editor">
                <summary>{member.displayName} · {roles.find((role) => role.value === member.role)?.label} · 编辑</summary>
                <MemberRow
                  member={member}
                  disabled={updateMember.isPending || deleteMember.isPending}
                  onSave={(request) => updateMember.mutate({ id: member.id, request })}
                  onDelete={() => deleteMember.mutate(member.id)}
                />
              </details>
            ))}
          </div>
          <div className="card form-grid">
            <div className="form-row">
              <label className="field">
                <span>成员名称</span>
                <input
                  className="input"
                  value={newMember.displayName}
                  onChange={(event) => setNewMember((current) => ({ ...current, displayName: event.target.value }))}
                />
              </label>
              <label className="field">
                <span>角色</span>
                <select
                  className="select"
                  value={newMember.role}
                  onChange={(event) => setNewMember((current) => ({ ...current, role: event.target.value as MemberRole }))}
                >
                  {roles.map((role) => (
                    <option key={role.value} value={role.value}>
                      {role.label}
                    </option>
                  ))}
                </select>
              </label>
            </div>
            <div className="form-row">
              <label className="field">
                <span>生日</span>
                <input
                  className="input"
                  type="date"
                  value={newMember.birthDate ?? ''}
                  max={maxDate}
                  onChange={(event) => setNewMember((current) => ({ ...current, birthDate: event.target.value || null }))}
                />
              </label>
              <label className="field">
                <span>备注</span>
                <input
                  className="input"
                  value={newMember.notes ?? ''}
                  onChange={(event) => setNewMember((current) => ({ ...current, notes: event.target.value }))}
                />
              </label>
            </div>
            <button
              className="button button-soft"
              type="button"
              disabled={!newMember.displayName.trim() || createMember.isPending}
              onClick={() => createMember.mutate()}
            >
              <Plus size={17} />
              {createMember.isPending ? '添加中' : '添加成员'}
            </button>
          </div>
        </section>

        <section className="panel form-grid">
          <h2 className="panel-title">AI 设置</h2>
          {!aiSettings ? <CloudPermission permission={permission} /> : (
            <>
              <AiSettingRow
                title="Provider"
                description={`${formatProvider(aiSettings.provider)} · ${aiSettings.modelName}`}
                status="已配置"
              />
              <AiSettingRow
                title="Prompt"
                description={`daily-family-summary · ${aiSettings?.promptVersion ?? '读取中'}`}
                status={aiSettings?.promptVersion ?? '读取中'}
                selected={Boolean(aiSettings?.promptVersion)}
              />
              <AiSettingRow
                title="API Key"
                description={
                  aiSettings
                    ? aiSettings.apiKeyConfigured
                      ? '后端已配置 DeepSeek API Key。'
                      : '后端尚未配置 DeepSeek API Key。'
                    : '读取后端密钥配置状态。'
                }
                status={aiSettings ? (aiSettings.apiKeyConfigured ? '已配置' : '未配置') : '读取中'}
                selected={Boolean(aiSettings?.apiKeyConfigured)}
                warning={aiSettings?.apiKeyConfigured === false}
              />
              <div className="toggle-row">
                <span>
                  <strong>云模型许可</strong>
                  <br />
                  <small className="muted">允许后家庭数据才会发送 DeepSeek 云端；关闭立即停用所有 AI 功能。</small>
                </span>
                <button
                  className={`chip ${aiSettings?.cloudAllowed ? 'selected' : 'warning'}`.trim()}
                  type="button"
                  aria-label="允许使用云端 AI"
                  aria-pressed={aiSettings.cloudAllowed}
                  disabled={updateCloudPermission.isPending}
                  onClick={() => updateCloudPermission.mutate(!aiSettings.cloudAllowed)}
                >
                  {updateCloudPermission.isPending ? '更新中' : aiSettings.cloudAllowed ? '已允许' : '已禁用'}
                </button>
              </div>
              <AiSettingRow
                title="Fake AI"
                description={aiSettings?.baseUrl ? `Base URL · ${aiSettings.baseUrl}` : '读取后端模型连接状态。'}
                status={aiSettings ? (aiSettings.fakeResponseEnabled ? '开启' : '关闭') : '读取中'}
                selected={aiSettings?.fakeResponseEnabled === false}
                warning={Boolean(aiSettings?.fakeResponseEnabled)}
              />
            </>
          )}
        </section>

        <section className="panel form-grid">
          <h2 className="panel-title">数据设置</h2>
          <AiSettingRow
            title="Markdown 导出"
            description="导出当月日志和已确认家庭记忆。"
            status="可用"
            selected
          />
          <div className="form-row">
            <input className="input" type="month" value={exportMonth} onChange={(event) => setExportMonth(event.target.value)} />
            <button
              className="button button-secondary"
              type="button"
              disabled={!exportMonth || isExporting}
              onClick={exportMarkdown}
            >
              <Download size={17} />
              {isExporting ? '导出中' : '导出 Markdown'}
            </button>
          </div>
          <AiSettingRow
            title="完整数据导出"
            description="导出家庭全部数据（成员、日志、任务、清单、行程、儿童记录等）为 JSON。"
            status="可用"
            selected
          />
          <div className="form-row">
            <button
              className="button button-secondary"
              type="button"
              disabled={isExportingFull}
              onClick={exportFullJson}
            >
              <Download size={17} />
              {isExportingFull ? '导出中' : '导出完整 JSON'}
            </button>
          </div>
          <AiSettingRow
            title="安装引导"
            description="把 FamilyOS 安装到主屏幕的一次性提示；忽略后可在需要时重新显示。"
            status="可重置"
            selected
          />
          <div className="form-row">
            <button
              className="button button-secondary"
              type="button"
              onClick={() => {
                resetInstallHint();
                toast.success('安装引导已重置，下次进入页面会重新提示');
              }}
            >
              <RotateCcw size={17} />
              重新显示安装引导
            </button>
          </div>
        </section>
        {cEndEnabled && (
          <section className="panel form-grid" aria-label="家庭邀请码">
            <h2 className="panel-title">家庭邀请码</h2>
            <AiSettingRow
              title="C 端加入"
              description="为指定成员签发一次性 8 位邀请码，24 小时内有效；成员在微信小程序中输入后绑定家庭。明文只在生成时显示一次。"
              status="小程序"
              selected
            />
            <div className="form-row">
              <label className="field">
                <span>指定成员</span>
                <select
                  className="select"
                  value={inviteMemberId}
                  onChange={(event) => setInviteMemberId(event.target.value)}
                >
                  <option value="">选择成员…</option>
                  {members.map((member) => (
                    <option key={member.id} value={member.id}>
                      {member.displayName}
                    </option>
                  ))}
                </select>
              </label>
              <button
                className="button button-primary"
                type="button"
                style={{ alignSelf: 'end' }}
                disabled={!inviteMemberId || createInvite.isPending}
                onClick={() => createInvite.mutate(Number(inviteMemberId))}
              >
                <KeyRound size={17} />
                {createInvite.isPending ? '生成中' : '生成邀请码'}
              </button>
            </div>
            {lastIssuedCode !== null && (
              <div className="card form-grid">
                <AiSettingRow
                  title={`${lastIssuedCode.targetMemberName} 的邀请码`}
                  description="请立即复制并发给成员；关闭后将无法再次查看明文。"
                  status={`${lastIssuedCode.code.slice(0, 2)}******`}
                  selected
                />
                <div className="form-row">
                  <input className="input invite-code-plain" readOnly value={lastIssuedCode.code} aria-label="邀请码明文" />
                  <button
                    className="button button-secondary"
                    type="button"
                    onClick={async () => {
                      try {
                        await navigator.clipboard.writeText(lastIssuedCode.code);
                        toast.success('邀请码已复制');
                      } catch {
                        toast.error('复制失败，请手动选择复制');
                      }
                    }}
                  >
                    <Copy size={17} />
                    复制
                  </button>
                </div>
              </div>
            )}
            <div className="candidate-list">
              {inviteCodesQuery.isError && (
                <p className="muted">邀请码列表加载失败，请刷新重试。</p>
              )}
              {!inviteCodesQuery.isError && inviteCodes.length === 0 && <p className="muted">还没有签发过邀请码。</p>}
              {inviteCodes.map((invite) => (
                <div key={invite.id} className="card form-grid">
                  <AiSettingRow
                    title={`${invite.codeHint} · ${invite.targetMemberName}`}
                    description={`创建于 ${new Date(invite.createdAt).toLocaleString('zh-CN')} · 有效期至 ${new Date(invite.expiresAt).toLocaleString('zh-CN')}`}
                    status={inviteStatusLabel(invite.status)}
                    selected={invite.status === 'active'}
                    warning={invite.status === 'expired' || invite.status === 'disabled'}
                  />
                  {invite.status === 'active' && (
                    <div className="form-row">
                      <button
                        className="button button-secondary"
                        type="button"
                        disabled={revokeInvite.isPending}
                        onClick={() => revokeInvite.mutate(invite.id)}
                      >
                        撤销
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </section>
        )}
      </div>

      <section className="panel form-grid">
        <h2 className="panel-title">危险操作</h2>
        <AiSettingRow
          title="删除全部家庭数据"
          description="清空日志、任务、清单、行程、儿童记录、记忆和成员，家庭档案保留为空壳。此操作不可撤销。"
          status="不可撤销"
          warning
        />
        {!showDanger ? (
          <div className="form-row">
            <button className="button button-danger" type="button" onClick={() => setShowDanger(true)}>
              <Trash2 size={17} />
              删除全部数据…
            </button>
          </div>
        ) : (
          <div className="card form-grid">
            <label className="field">
              <span>登录密码</span>
              <input
                className="input"
                type="password"
                value={deletePassword}
                onChange={(event) => setDeletePassword(event.target.value)}
              />
            </label>
            <label className="field">
              <span>请输入「删除全部数据」以确认</span>
              <input
                className="input"
                value={deleteConfirmation}
                onChange={(event) => setDeleteConfirmation(event.target.value)}
              />
            </label>
            <div className="button-row">
              <button
                className="button button-danger"
                type="button"
                disabled={deleteAllData.isPending || !deletePassword || deleteConfirmation !== '删除全部数据'}
                onClick={() => deleteAllData.mutate()}
              >
                <Trash2 size={16} />
                {deleteAllData.isPending ? '删除中' : '确认删除全部数据'}
              </button>
              <button
                className="button button-secondary"
                type="button"
                disabled={deleteAllData.isPending}
                onClick={() => {
                  setShowDanger(false);
                  setDeletePassword('');
                  setDeleteConfirmation('');
                }}
              >
                取消
              </button>
            </div>
          </div>
        )}
      </section>
    </div>
  );
}

function AiSettingRow({
  title,
  description,
  status,
  selected,
  warning,
}: {
  title: string;
  description: string;
  status: string;
  selected?: boolean;
  warning?: boolean;
}) {
  const className = `chip ${warning ? 'warning' : selected ? 'selected' : ''}`.trim();
  return (
    <div className="toggle-row">
      <span>
        <strong>{title}</strong>
        <br />
        <small className="muted">{description}</small>
      </span>
      <span className={className}>{status}</span>
    </div>
  );
}

function formatProvider(value: string | undefined) {
  if (!value) {
    return '读取中';
  }
  return value === 'deepseek' ? 'DeepSeek' : value;
}

function inviteStatusLabel(status: InviteCode['status']) {
  switch (status) {
    case 'active':
      return '未使用';
    case 'used':
      return '已使用';
    case 'expired':
      return '已过期';
    default:
      return '已撤销';
  }
}

function toastApiError(error: unknown, fallback: string) {
  toast.error(error instanceof ApiException ? error.error.message : fallback);
}

async function readApiErrorMessage(response: Response) {
  const text = await response.text();
  if (!text) {
    return response.statusText || '导出失败';
  }
  try {
    const error = JSON.parse(text) as Partial<ApiError>;
    return error.message || response.statusText || '导出失败';
  } catch {
    return response.statusText || '导出失败';
  }
}

function MemberRow({
  member,
  disabled,
  onSave,
  onDelete,
}: {
  member: FamilyMember;
  disabled?: boolean;
  onSave: (request: MemberRequest) => void;
  onDelete: () => void;
}) {
  const [request, setRequest] = useState<MemberRequest>({
    displayName: member.displayName,
    role: member.role,
    birthDate: member.birthDate,
    notes: member.notes,
  });
  const maxDate = todayIso();

  useEffect(() => {
    setRequest({
      displayName: member.displayName,
      role: member.role,
      birthDate: member.birthDate,
      notes: member.notes,
    });
  }, [member.id, member.displayName, member.role, member.birthDate, member.notes]);

  return (
    <div className="card form-grid">
      <div className="form-row">
        <label className="field">
          <span>成员名称</span>
          <input
            className="input"
            value={request.displayName}
            onChange={(event) => setRequest((current) => ({ ...current, displayName: event.target.value }))}
          />
        </label>
        <label className="field">
          <span>角色</span>
          <select
            className="select"
            value={request.role}
            onChange={(event) => setRequest((current) => ({ ...current, role: event.target.value as MemberRole }))}
          >
            {roles.map((role) => (
              <option key={role.value} value={role.value}>
                {role.label}
              </option>
            ))}
          </select>
        </label>
      </div>
      <div className="form-row">
        <label className="field">
          <span>生日</span>
          <input
            className="input"
            type="date"
            value={request.birthDate ?? ''}
            max={maxDate}
            onChange={(event) => setRequest((current) => ({ ...current, birthDate: event.target.value || null }))}
          />
        </label>
        <label className="field">
          <span>备注</span>
          <input
            className="input"
            value={request.notes ?? ''}
            onChange={(event) => setRequest((current) => ({ ...current, notes: event.target.value }))}
          />
        </label>
      </div>
      <div className="button-row">
        <button
          className="button button-primary"
          type="button"
          disabled={disabled || !request.displayName.trim()}
          onClick={() => onSave(request)}
        >
          <Save size={16} />
          保存
        </button>
        <button className="button button-danger" type="button" disabled={disabled} onClick={onDelete}>
          <Trash2 size={16} />
          删除
        </button>
      </div>
    </div>
  );
}
