'use client';

import type {
  FamilyListRequest,
  FamilyListType,
  FamilyTrip,
  Sensitivity,
} from '@family-os/types';
import { Link2, Plus, Trash2 } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { LIST_TYPE_OPTIONS } from '@/components/lists/list-copy';
import { sensitivityLabel } from '@/components/tasks/task-copy';

type PreparationItem = {
  id: number;
  content: string;
  quantity: string;
};

export function FamilyTripPreparationListEditor({
  trip,
  disabled,
  onCancel,
  onSubmit,
}: {
  trip: FamilyTrip;
  disabled?: boolean;
  onCancel: () => void;
  onSubmit: (request: FamilyListRequest) => Promise<unknown>;
}) {
  const nextItemId = useRef(1);
  const editorHeadingRef = useRef<HTMLDivElement>(null);
  const [title, setTitle] = useState(() => `${trip.title} · 准备清单`.slice(0, 120));
  const [listType, setListType] = useState<FamilyListType>('packing');
  const [targetDate, setTargetDate] = useState(trip.startDate);
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(
    trip.sensitivityLevel,
  );
  const [items, setItems] = useState<PreparationItem[]>([
    { id: 0, content: '', quantity: '' },
  ]);
  const [saving, setSaving] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const canSave =
    title.trim().length > 0 &&
    items.length > 0 &&
    items.every((item) => item.content.trim().length > 0) &&
    !saving &&
    !disabled;
  const titleError = submitted && title.trim().length === 0 ? '请填写清单标题。' : null;
  const itemErrors = items.map((item) =>
    submitted && item.content.trim().length === 0 ? '请填写这项准备内容。' : null,
  );
  const titleInputId = `trip-${trip.id}-preparation-title`;
  const titleErrorId = `trip-${trip.id}-preparation-title-error`;

  useEffect(() => {
    editorHeadingRef.current?.focus({ preventScroll: true });
  }, []);

  function updateItem(id: number, field: 'content' | 'quantity', value: string) {
    setItems((current) =>
      current.map((item) => (item.id === id ? { ...item, [field]: value } : item)),
    );
  }

  async function submit() {
    const scrollTop = window.scrollY;
    if (document.activeElement instanceof HTMLElement) {
      document.activeElement.blur();
    }
    setSubmitted(true);
    if (!canSave) {
      requestAnimationFrame(() => {
        document.scrollingElement?.scrollTo({ top: scrollTop, behavior: 'auto' });
        setTimeout(() => document.scrollingElement?.scrollTo({ top: scrollTop, behavior: 'auto' }), 0);
      });
      return;
    }
    setSaving(true);
    try {
      await onSubmit({
        title: title.trim(),
        listType,
        targetDate: targetDate || null,
        sourceType: 'manual',
        sourceDraftKey: null,
        sensitivityLevel,
        items: items.map((item) => ({
          content: item.content.trim(),
          quantity: item.quantity.trim() || null,
          note: null,
        })),
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="trip-preparation-editor">
      <div ref={editorHeadingRef} className="trip-preparation-editor-heading" tabIndex={-1}>
        <strong>新建旅行准备清单</strong>
        <p>创建后会立即关联到本次旅行，也能在“家庭计划”中继续编辑。</p>
      </div>
      <div className="form-grid">
        <div className="field">
          <label htmlFor={titleInputId}>
            <span>清单标题 <span className="required-mark" aria-hidden="true">*</span><span className="sr-only">（必填）</span></span>
          </label>
          <input
            id={titleInputId}
            className="input"
            value={title}
            maxLength={120}
            required
            aria-required="true"
            aria-invalid={titleError ? 'true' : 'false'}
            aria-describedby={titleError ? titleErrorId : undefined}
            onChange={(event) => setTitle(event.target.value)}
            disabled={saving || disabled}
          />
          <p
            id={titleErrorId}
            className={`field-error ${titleError ? '' : 'field-error-empty'}`}
            role={titleError ? 'alert' : undefined}
            aria-hidden={titleError ? undefined : true}
          >
            {titleError ?? ' '}
          </p>
        </div>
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
        <div className="trip-preparation-items-heading">
          <strong>准备事项</strong>
          <span>先写下最不能忘的东西，之后仍可继续补充。</span>
        </div>
        {items.map((item, index) => (
          <div className="list-draft-item" key={item.id}>
            <span className="list-draft-index">{index + 1}</span>
            <div className="list-draft-item-fields">
              <input
                className="input"
                value={item.content}
                maxLength={200}
                placeholder="例如：身份证"
                aria-label={`第 ${index + 1} 项准备内容`}
                aria-required="true"
                required
                aria-invalid={itemErrors[index] ? 'true' : 'false'}
                aria-describedby={itemErrors[index] ? `trip-${trip.id}-preparation-item-${item.id}-error` : undefined}
                onChange={(event) => updateItem(item.id, 'content', event.target.value)}
                disabled={saving || disabled}
              />
              <input
                className="input"
                value={item.quantity}
                maxLength={40}
                placeholder="数量（可选）"
                aria-label={`第 ${index + 1} 项数量`}
                onChange={(event) => updateItem(item.id, 'quantity', event.target.value)}
                disabled={saving || disabled}
              />
            </div>
            <p
              id={`trip-${trip.id}-preparation-item-${item.id}-error`}
              className={`field-error list-draft-item-error ${itemErrors[index] ? '' : 'field-error-empty'}`}
              role={itemErrors[index] ? 'alert' : undefined}
              aria-hidden={itemErrors[index] ? undefined : true}
            >
              {itemErrors[index] ?? ' '}
            </p>
            <button
              className="button button-secondary icon-button"
              type="button"
              aria-label={`移除第 ${index + 1} 项`}
              onClick={() =>
                setItems((current) =>
                  current.filter((candidate) => candidate.id !== item.id),
                )
              }
              disabled={saving || disabled || items.length <= 1}
            >
              <Trash2 size={16} />
            </button>
          </div>
        ))}
        <button
          className="button button-secondary list-add-button"
          type="button"
          onClick={() =>
            setItems((current) => [
              ...current,
              { id: nextItemId.current++, content: '', quantity: '' },
            ])
          }
          disabled={saving || disabled || items.length >= 100}
        >
          <Plus size={16} />
          添加一项
        </button>
      </div>
      <div className="button-row">
        <button
          className="button button-secondary"
          type="button"
          onClick={onCancel}
          disabled={saving}
        >
          取消
        </button>
        <button
          className="button button-primary"
          type="button"
          onClick={submit}
          disabled={saving || disabled}
          aria-describedby={submitted && !canSave ? `${titleErrorId}-summary` : undefined}
        >
          <Link2 size={16} />
          {saving ? '创建中' : '创建并关联'}
        </button>
      </div>
      {submitted && !canSave ? (
        <p id={`${titleErrorId}-summary`} className="form-status" role="alert">
          请先补充带 * 的必填内容，再创建清单。
        </p>
      ) : null}
    </div>
  );
}
