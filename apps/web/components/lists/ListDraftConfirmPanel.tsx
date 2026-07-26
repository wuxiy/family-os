'use client';

import type {
  FamilyListRequest,
  FamilyListType,
  ListDraft,
  Sensitivity,
} from '@family-os/types';
import { CheckCircle2, Plus, Trash2 } from 'lucide-react';
import { useId, useRef, useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { LIST_TYPE_OPTIONS } from './list-copy';

type EditableDraftItem = {
  id: string;
  content: string;
  quantity: string;
  note: string;
};

export function ListDraftConfirmPanel({
  draft,
  draftKey,
  disabled,
  onCancel,
  onConfirm,
}: {
  draft: ListDraft;
  draftKey: string;
  disabled?: boolean;
  onCancel: () => void;
  onConfirm: (request: FamilyListRequest) => Promise<unknown>;
}) {
  const titleId = useId();
  const nextItemId = useRef(draft.items.length);
  const [title, setTitle] = useState(draft.title);
  const [listType, setListType] = useState<FamilyListType>(draft.listType);
  const [targetDate, setTargetDate] = useState(draft.targetDate ?? '');
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(draft.sensitivityLevel);
  const [items, setItems] = useState<EditableDraftItem[]>(() =>
    draft.items.map((item, index) => ({
      id: `draft-${index}`,
      content: item.content,
      quantity: item.quantity ?? '',
      note: item.note ?? '',
    })),
  );
  const [saving, setSaving] = useState(false);
  const canSave =
    title.trim().length > 0 &&
    items.length > 0 &&
    items.every((item) => item.content.trim().length > 0) &&
    !saving &&
    !disabled;

  function updateItem(id: string, field: keyof Omit<EditableDraftItem, 'id'>, value: string) {
    setItems((current) => current.map((item) => (item.id === id ? { ...item, [field]: value } : item)));
  }

  function addItem() {
    const id = `new-${nextItemId.current++}`;
    setItems((current) => [...current, { id, content: '', quantity: '', note: '' }]);
  }

  function removeItem(id: string) {
    setItems((current) => current.filter((item) => item.id !== id));
  }

  async function confirm() {
    if (!canSave) {
      return;
    }
    setSaving(true);
    try {
      await onConfirm({
        title: title.trim(),
        listType,
        targetDate: targetDate || null,
        sourceType: 'ai_inbox',
        sourceDraftKey: draftKey,
        sensitivityLevel,
        items: items.map((item) => ({
          content: item.content.trim(),
          quantity: item.quantity.trim() || null,
          note: item.note.trim() || null,
        })),
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="panel list-draft-panel">
      <div>
        <span className="section-label">清单草稿</span>
        <h2 className="panel-title">AI 已整理为准备清单，确认后才会保存。</h2>
      </div>
      <div className="form-grid">
        <label className="field" htmlFor={titleId}>
          <span>标题</span>
          <input
            id={titleId}
            className="input"
            value={title}
            maxLength={120}
            autoFocus
            onChange={(event) => setTitle(event.target.value)}
            disabled={saving || disabled}
          />
        </label>
        <div className="form-row">
          <label className="field">
            <span>类型</span>
            <select
              className="select"
              value={listType}
              onChange={(event) => setListType(event.target.value as FamilyListType)}
              disabled={saving || disabled}
            >
              {LIST_TYPE_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>准备日期</span>
            <input
              className="input"
              type="date"
              value={targetDate}
              onChange={(event) => setTargetDate(event.target.value)}
              disabled={saving || disabled}
            />
          </label>
        </div>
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
      </div>
      <div className="list-draft-items">
        <span className="section-label">准备项 · {items.length}</span>
        {items.map((item, index) => (
          <div className="list-draft-item" key={item.id}>
            <span className="list-draft-index">{index + 1}</span>
            <div className="list-draft-item-fields">
              <input
                className="input"
                value={item.content}
                maxLength={200}
                aria-label={`第 ${index + 1} 项内容`}
                placeholder="准备内容"
                onChange={(event) => updateItem(item.id, 'content', event.target.value)}
                disabled={saving || disabled}
              />
              <input
                className="input"
                value={item.quantity}
                maxLength={40}
                aria-label={`第 ${index + 1} 项数量`}
                placeholder="数量（可选）"
                onChange={(event) => updateItem(item.id, 'quantity', event.target.value)}
                disabled={saving || disabled}
              />
            </div>
            <button
              className="button button-secondary icon-button"
              type="button"
              aria-label={`移除第 ${index + 1} 项`}
              onClick={() => removeItem(item.id)}
              disabled={saving || disabled}
            >
              <Trash2 size={16} />
            </button>
          </div>
        ))}
        {items.length === 0 ? <div className="notice failed">清单至少需要一项。</div> : null}
        <button
          className="button button-secondary list-add-button"
          type="button"
          onClick={addItem}
          disabled={saving || disabled || items.length >= 100}
        >
          <Plus size={16} />
          添加一项
        </button>
      </div>
      <div className="button-row">
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          稍后
        </button>
        <button className="button button-primary" type="button" onClick={confirm} disabled={!canSave}>
          <CheckCircle2 size={16} />
          {saving ? '保存中' : '确认清单'}
        </button>
      </div>
    </section>
  );
}
