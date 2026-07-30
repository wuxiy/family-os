'use client';

import type { FamilyList, FamilyListItem } from '@family-os/types';
import { Archive, Check, ChevronDown, ChevronUp, Pencil, Plus, RotateCcw, Trash2 } from 'lucide-react';
import { useMemo, useState } from 'react';
import { listTypeLabel } from './list-copy';

export function FamilyListCard({
  list,
  highlighted,
  disabled,
  onAddItem,
  onArchive,
  onDeleteItem,
  onEdit,
  onReopen,
  onToggleItem,
  onUpdateItem,
}: {
  list: FamilyList;
  highlighted?: boolean;
  disabled?: boolean;
  onAddItem: (content: string) => Promise<unknown>;
  onArchive: () => Promise<unknown>;
  onDeleteItem: (item: FamilyListItem) => Promise<unknown>;
  onEdit: () => void;
  onReopen: () => Promise<unknown>;
  onToggleItem: (item: FamilyListItem) => Promise<unknown>;
  onUpdateItem: (item: FamilyListItem, content: string) => Promise<unknown>;
}) {
  const [expanded, setExpanded] = useState(false);
  const [newItem, setNewItem] = useState('');
  const [editingItemId, setEditingItemId] = useState<number | null>(null);
  const [editingContent, setEditingContent] = useState('');
  const completedCount = list.items.filter((item) => item.checked).length;
  const progress = list.items.length === 0 ? 0 : Math.round((completedCount / list.items.length) * 100);
  const visibleItems = useMemo(() => {
    if (expanded) {
      return list.items;
    }
    const ordered = [...list.items].sort((left, right) => Number(left.checked) - Number(right.checked));
    return ordered.slice(0, 3);
  }, [expanded, list.items]);

  async function addItem() {
    const content = newItem.trim();
    if (!content) {
      return;
    }
    await onAddItem(content);
    setNewItem('');
  }

  async function saveItem(item: FamilyListItem) {
    const content = editingContent.trim();
    if (!content) {
      return;
    }
    await onUpdateItem(item, content);
    setEditingItemId(null);
    setEditingContent('');
  }

  return (
    <article className={`card family-list-card ${highlighted ? 'highlighted' : ''}`}>
      <div className="family-list-header">
        <div>
          <div className="chip-row">
            <span className="chip">{listTypeLabel(list.listType)}</span>
            {list.targetDate ? <span className="chip">{formatTargetDate(list.targetDate)}</span> : null}
            <span className="chip">{list.sourceType === 'ai_inbox' ? 'AI Inbox' : '手动'}</span>
          </div>
          <h2 className="panel-title">{list.title}</h2>
        </div>
        <div className="button-row">
          {list.status === 'completed' ? (
            <button className="button button-soft" type="button" onClick={onReopen} disabled={disabled}>
              <RotateCcw size={16} />
              重新打开
            </button>
          ) : (
            <button
              className="button button-secondary icon-button"
              type="button"
              aria-label="编辑清单"
              onClick={onEdit}
              disabled={disabled}
            >
              <Pencil size={16} />
            </button>
          )}
          <button
            className="button button-secondary icon-button"
            type="button"
            aria-label="归档清单"
            onClick={() => {
              if (window.confirm(`归档“${list.title}”？归档后可从默认列表隐藏。`)) {
                void onArchive();
              }
            }}
            disabled={disabled}
          >
            <Archive size={16} />
          </button>
        </div>
      </div>
      <div className="family-list-progress" aria-label={`已完成 ${completedCount} 项，共 ${list.items.length} 项`}>
        <div className="family-list-progress-copy">
          <span>{completedCount} / {list.items.length} 已完成</span>
          <span>{progress}%</span>
        </div>
        <div className="family-list-progress-track">
          <span style={{ transform: `scaleX(${progress / 100})` }} />
        </div>
      </div>
      <div className="family-list-items">
        {visibleItems.map((item) => (
          <div className={`family-list-item ${item.checked ? 'checked' : ''}`} key={item.id}>
            <button
              className="family-list-check"
              type="button"
              aria-label={item.checked ? `取消完成 ${item.content}` : `完成 ${item.content}`}
              aria-pressed={item.checked}
              onClick={() => onToggleItem(item)}
              disabled={disabled || list.status === 'completed'}
            >
              {item.checked ? <Check size={15} /> : null}
            </button>
            {editingItemId === item.id ? (
              <div className="family-list-item-edit">
                <input
                  className="input"
                  value={editingContent}
                  maxLength={200}
                  aria-label="编辑条目内容"
                  onChange={(event) => setEditingContent(event.target.value)}
                  disabled={disabled}
                />
                <div className="button-row">
                  <button className="button button-secondary" type="button" onClick={() => setEditingItemId(null)}>
                    取消
                  </button>
                  <button
                    className="button button-soft"
                    type="button"
                    onClick={() => saveItem(item)}
                    disabled={disabled || editingContent.trim().length === 0}
                  >
                    保存
                  </button>
                </div>
              </div>
            ) : (
              <>
                <div className="family-list-item-copy">
                  <span>{item.content}</span>
                  {item.quantity ? <small>{item.quantity}</small> : null}
                </div>
                {list.status === 'active' ? (
                  <div className="family-list-item-actions">
                    <button
                      className="button button-secondary icon-button"
                      type="button"
                      aria-label={`编辑 ${item.content}`}
                      onClick={() => {
                        setEditingItemId(item.id);
                        setEditingContent(item.content);
                      }}
                      disabled={disabled}
                    >
                      <Pencil size={14} />
                    </button>
                    <button
                      className="button button-secondary icon-button"
                      type="button"
                      aria-label={`删除 ${item.content}`}
                      onClick={() => {
                        if (window.confirm(`删除“${item.content}”？`)) {
                          void onDeleteItem(item);
                        }
                      }}
                      disabled={disabled || list.items.length <= 1}
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                ) : null}
              </>
            )}
          </div>
        ))}
      </div>
      {list.items.length > 3 ? (
        <button
          className="button button-secondary list-expand-button"
          type="button"
          onClick={() => setExpanded((current) => !current)}
        >
          {expanded ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
          {expanded ? '收起' : `展开全部 ${list.items.length} 项`}
        </button>
      ) : null}
      {list.status === 'active' && expanded ? (
        <div className="family-list-add-row">
          <input
            className="input"
            value={newItem}
            maxLength={200}
            placeholder="添加准备项"
            onChange={(event) => setNewItem(event.target.value)}
            disabled={disabled}
          />
          <button
            className="button button-secondary"
            type="button"
            onClick={addItem}
            disabled={disabled || newItem.trim().length === 0}
          >
            <Plus size={16} />
            添加
          </button>
        </div>
      ) : null}
    </article>
  );
}

function formatTargetDate(value: string) {
  const date = new Date(`${value}T00:00:00`);
  return new Intl.DateTimeFormat('zh-CN', { month: 'short', day: 'numeric' }).format(date);
}
