'use client';

import type {
  FamilyList,
  FamilyListPatchRequest,
  FamilyListRequest,
  FamilyListTemplateRequest,
  FamilyListType,
  Sensitivity,
} from '@family-os/types';
import { Bookmark, Plus, Trash2 } from 'lucide-react';
import { useRef, useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { LIST_TYPE_OPTIONS } from './list-copy';

type ManualItem = { id: number; content: string; quantity: string };

/** 从模板新建时的可编辑种子：条目文本一次性预填，仍走既有创建路径。 */
export interface FamilyListSeed {
  title: string;
  listType: FamilyListType;
  items: string[];
}

export function FamilyListEditor({
  list,
  seed,
  disabled,
  onCancel,
  onCreate,
  onUpdate,
  onSaveAsTemplate,
}: {
  list?: FamilyList | null;
  seed?: FamilyListSeed | null;
  disabled?: boolean;
  onCancel: () => void;
  onCreate: (request: FamilyListRequest) => Promise<unknown>;
  onUpdate: (request: FamilyListPatchRequest) => Promise<unknown>;
  /** 编辑已有清单时可把当前标题/类型/条目存为手动模板。 */
  onSaveAsTemplate?: (request: FamilyListTemplateRequest) => Promise<unknown>;
}) {
  const nextItemId = useRef((seed?.items?.length ?? 0) + 1);
  const [title, setTitle] = useState(list?.title ?? seed?.title ?? '');
  const [listType, setListType] = useState<FamilyListType>(list?.listType ?? seed?.listType ?? 'other');
  const [targetDate, setTargetDate] = useState(list?.targetDate ?? '');
  const [sensitivityLevel, setSensitivityLevel] = useState<Sensitivity>(list?.sensitivityLevel ?? 'normal');
  const [items, setItems] = useState<ManualItem[]>(() =>
    list
      ? [{ id: 0, content: '', quantity: '' }]
      : (seed?.items ?? ['']).map((content, index) => ({ id: index, content, quantity: '' })),
  );
  const [saving, setSaving] = useState(false);
  const [savingTemplate, setSavingTemplate] = useState(false);
  const validItems = list ? true : items.length > 0 && items.every((item) => item.content.trim().length > 0);
  const canSave = title.trim().length > 0 && validItems && !saving && !disabled;

  function updateItem(id: number, field: 'content' | 'quantity', value: string) {
    setItems((current) => current.map((item) => (item.id === id ? { ...item, [field]: value } : item)));
  }

  async function submit() {
    if (!canSave) {
      return;
    }
    setSaving(true);
    try {
      if (list) {
        await onUpdate({
          title: title.trim(),
          listType,
          targetDate: targetDate || null,
          sensitivityLevel,
        });
      } else {
        await onCreate({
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
      }
    } finally {
      setSaving(false);
    }
  }

  async function saveAsTemplate() {
    if (!onSaveAsTemplate || !list) {
      return;
    }
    setSavingTemplate(true);
    try {
      await onSaveAsTemplate({
        title: title.trim() || list.title,
        listType,
        // 模板条目是纯文本；数量并入文本以保留信息。
        items: list.items.map((item) => item.content + (item.quantity ? ` ×${item.quantity}` : '')),
      });
    } finally {
      setSavingTemplate(false);
    }
  }

  return (
    <section className="panel list-editor-panel">
      <div>
        <span className="section-label">{list ? '编辑清单' : '手动新建清单'}</span>
        <h2 className="panel-title">{list ? list.title : '创建一张不依赖 AI 的家庭清单'}</h2>
      </div>
      <div className="form-grid">
        <label className="field">
          <span>标题</span>
          <input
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
      {!list ? (
        <div className="list-draft-items">
          <span className="section-label">清单条目</span>
          {items.map((item, index) => (
            <div className="list-draft-item" key={item.id}>
              <span className="list-draft-index">{index + 1}</span>
              <div className="list-draft-item-fields">
                <input
                  className="input"
                  value={item.content}
                  maxLength={200}
                  placeholder="准备内容"
                  aria-label={`第 ${index + 1} 项内容`}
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
              <button
                className="button button-secondary icon-button"
                type="button"
                aria-label={`移除第 ${index + 1} 项`}
                onClick={() => setItems((current) => current.filter((candidate) => candidate.id !== item.id))}
                disabled={saving || disabled}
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
      ) : null}
      <div className="button-row">
        <button className="button button-secondary" type="button" onClick={onCancel} disabled={saving}>
          取消
        </button>
        {list && onSaveAsTemplate ? (
          <button
            className="button button-secondary"
            type="button"
            onClick={saveAsTemplate}
            disabled={saving || savingTemplate || disabled}
          >
            <Bookmark size={16} />
            {savingTemplate ? '保存中' : '保存为模板'}
          </button>
        ) : null}
        <button className="button button-primary" type="button" onClick={submit} disabled={!canSave}>
          {saving ? '保存中' : list ? '保存修改' : '创建清单'}
        </button>
      </div>
    </section>
  );
}
