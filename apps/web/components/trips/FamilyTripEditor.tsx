'use client';

import type {
  FamilyMember,
  FamilyTrip,
  FamilyTripPatchRequest,
  FamilyTripRequest,
  Sensitivity,
} from '@family-os/types';
import { Save } from 'lucide-react';
import { useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';

export function FamilyTripEditor({
  trip,
  members,
  disabled,
  onCancel,
  onCreate,
  onUpdate,
}: {
  trip?: FamilyTrip | null;
  members: FamilyMember[];
  disabled?: boolean;
  onCancel: () => void;
  onCreate: (request: FamilyTripRequest) => Promise<unknown>;
  onUpdate: (request: FamilyTripPatchRequest) => Promise<unknown>;
}) {
  const [title, setTitle] = useState(trip?.title ?? '');
  const [destination, setDestination] = useState(trip?.destination ?? '');
  const [startDate, setStartDate] = useState(trip?.startDate ?? '');
  const [endDate, setEndDate] = useState(trip?.endDate ?? '');
  const [notes, setNotes] = useState(trip?.notes ?? '');
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(
    trip?.sensitivityLevel ?? 'normal',
  );
  const [memberIds, setMemberIds] = useState<number[]>(trip?.memberIds ?? []);
  const [saving, setSaving] = useState(false);
  const datesValid = Boolean(startDate && endDate && endDate >= startDate);
  const canSave =
    title.trim().length > 0 &&
    destination.trim().length > 0 &&
    datesValid &&
    !saving &&
    !disabled;

  function toggleMember(memberId: number) {
    setMemberIds((current) =>
      current.includes(memberId)
        ? current.filter((candidate) => candidate !== memberId)
        : [...current, memberId],
    );
  }

  async function submit() {
    if (!canSave) {
      return;
    }
    const request = {
      title: title.trim(),
      destination: destination.trim(),
      startDate,
      endDate,
      notes: notes.trim() || null,
      sensitivityLevel,
      memberIds,
    };
    setSaving(true);
    try {
      if (trip) {
        await onUpdate(request);
      } else {
        await onCreate(request);
      }
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="panel trip-editor-panel">
      <div>
        <span className="section-label">{trip ? '编辑旅行' : '新建旅行计划'}</span>
        <h2 className="panel-title">
          {trip ? trip.title : '先把这次旅行的基本信息放在一起'}
        </h2>
      </div>
      <div className="form-grid">
        <div className="form-row">
          <label className="field">
            <span>旅行名称</span>
            <input
              className="input"
              value={title}
              maxLength={120}
              autoFocus
              placeholder="例如：成都亲子旅行"
              onChange={(event) => setTitle(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
          <label className="field">
            <span>目的地</span>
            <input
              className="input"
              value={destination}
              maxLength={200}
              placeholder="例如：成都"
              onChange={(event) => setDestination(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
        </div>
        <div className="form-row">
          <label className="field">
            <span>开始日期</span>
            <input
              className="input"
              type="date"
              value={startDate}
              onChange={(event) => setStartDate(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
          <label className="field">
            <span>结束日期</span>
            <input
              className="input"
              type="date"
              min={startDate || undefined}
              value={endDate}
              onChange={(event) => setEndDate(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
        </div>
        <fieldset className="field trip-members-field">
          <legend>同行成员</legend>
          <div className="chip-row">
            {members.map((member) => {
              const selected = memberIds.includes(member.id);
              return (
                <button
                  key={member.id}
                  className={`chip trip-member-option ${selected ? 'selected' : ''}`}
                  type="button"
                  aria-pressed={selected}
                  onClick={() => toggleMember(member.id)}
                  disabled={saving || disabled}
                >
                  {member.displayName}
                </button>
              );
            })}
            {members.length === 0 ? <span className="muted">还没有家庭成员资料。</span> : null}
          </div>
        </fieldset>
        <label className="field">
          <span>旅行备注</span>
          <textarea
            className="textarea trip-notes"
            value={notes}
            maxLength={4000}
            placeholder="住宿、交通、希望保留的约定或其他说明"
            onChange={(event) => setNotes(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>敏感等级</span>
          <select
            className="select"
            value={sensitivityLevel}
            onChange={(event) => setSensitivityLevel(event.target.value as Sensitivity)}
            disabled={saving || disabled}
          >
            {(['normal', 'private', 'sensitive'] as const).map((value) => (
              <option key={value} value={value}>
                {sensitivityLabel(value)}
              </option>
            ))}
          </select>
        </label>
        {startDate && endDate && endDate < startDate ? (
          <div className="notice failed">结束日期不能早于开始日期。</div>
        ) : null}
      </div>
      <div className="button-row">
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          取消
        </button>
        <button className="button button-primary" type="button" onClick={submit} disabled={!canSave}>
          <Save size={16} />
          {saving ? '保存中' : trip ? '保存修改' : '创建旅行'}
        </button>
      </div>
    </section>
  );
}
