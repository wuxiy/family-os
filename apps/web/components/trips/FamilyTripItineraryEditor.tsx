'use client';

import type {
  FamilyTrip,
  FamilyTripItineraryItem,
  FamilyTripItineraryItemRequest,
} from '@family-os/types';
import { Save } from 'lucide-react';
import { useState } from 'react';

export function FamilyTripItineraryEditor({
  trip,
  item,
  disabled,
  onCancel,
  onSubmit,
}: {
  trip: FamilyTrip;
  item?: FamilyTripItineraryItem | null;
  disabled?: boolean;
  onCancel: () => void;
  onSubmit: (request: FamilyTripItineraryItemRequest) => Promise<unknown>;
}) {
  const [itemDate, setItemDate] = useState(item?.itemDate ?? trip.startDate);
  const [startTime, setStartTime] = useState(item?.startTime?.slice(0, 5) ?? '');
  const [endTime, setEndTime] = useState(item?.endTime?.slice(0, 5) ?? '');
  const [title, setTitle] = useState(item?.title ?? '');
  const [location, setLocation] = useState(item?.location ?? '');
  const [notes, setNotes] = useState(item?.notes ?? '');
  const [saving, setSaving] = useState(false);
  const dateValid = itemDate >= trip.startDate && itemDate <= trip.endDate;
  const timeValid = !endTime || (Boolean(startTime) && endTime > startTime);
  const canSave = title.trim().length > 0 && dateValid && timeValid && !saving && !disabled;

  async function submit() {
    if (!canSave) {
      return;
    }
    setSaving(true);
    try {
      await onSubmit({
        itemDate,
        startTime: startTime || null,
        endTime: endTime || null,
        title: title.trim(),
        location: location.trim() || null,
        notes: notes.trim() || null,
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="trip-itinerary-editor">
      <span className="section-label">{item ? '编辑行程' : '添加行程'}</span>
      <div className="form-grid">
        <label className="field">
          <span>行程标题</span>
          <input
            className="input"
            value={title}
            maxLength={160}
            autoFocus
            placeholder="例如：熊猫基地"
            onChange={(event) => setTitle(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <div className="form-row trip-itinerary-time-row">
          <label className="field">
            <span>日期</span>
            <input
              className="input"
              type="date"
              min={trip.startDate}
              max={trip.endDate}
              value={itemDate}
              onChange={(event) => setItemDate(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
          <label className="field">
            <span>开始时间</span>
            <input
              className="input"
              type="time"
              value={startTime}
              onChange={(event) => setStartTime(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
          <label className="field">
            <span>结束时间</span>
            <input
              className="input"
              type="time"
              value={endTime}
              onChange={(event) => setEndTime(event.target.value)}
              disabled={saving || disabled || !startTime}
            />
          </label>
        </div>
        <label className="field">
          <span>地点</span>
          <input
            className="input"
            value={location}
            maxLength={240}
            placeholder="可留空"
            onChange={(event) => setLocation(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <label className="field">
          <span>记录</span>
          <textarea
            className="textarea trip-itinerary-notes"
            value={notes}
            maxLength={2000}
            placeholder="安排细节、现场记录或需要记住的事情"
            onChange={(event) => setNotes(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        {!dateValid ? <div className="notice failed">行程日期必须在旅行日期范围内。</div> : null}
        {!timeValid ? <div className="notice failed">结束时间必须晚于开始时间。</div> : null}
      </div>
      <div className="button-row">
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          取消
        </button>
        <button className="button button-soft" type="button" onClick={submit} disabled={!canSave}>
          <Save size={16} />
          {saving ? '保存中' : '保存行程'}
        </button>
      </div>
    </div>
  );
}
