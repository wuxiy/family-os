'use client';

import type {
  FamilyList,
  FamilyListRequest,
  FamilyTrip,
  FamilyTripPreparationList,
} from '@family-os/types';
import { ArrowRight, Link2, ListChecks, Plus, Unlink } from 'lucide-react';
import { useState } from 'react';
import { listStatusLabel, listTypeLabel } from '@/components/lists/list-copy';
import { FamilyTripPreparationListEditor } from './FamilyTripPreparationListEditor';

export function FamilyTripPreparationLists({
  trip,
  availableLists,
  disabled,
  onCreate,
  onLink,
  onOpen,
  onUnlink,
}: {
  trip: FamilyTrip;
  availableLists: FamilyList[];
  disabled?: boolean;
  onCreate: (request: FamilyListRequest) => Promise<unknown>;
  onLink: (list: FamilyList) => Promise<unknown>;
  onOpen: (list: FamilyTripPreparationList) => void;
  onUnlink: (list: FamilyTripPreparationList) => Promise<unknown>;
}) {
  const [managing, setManaging] = useState(false);
  const [creating, setCreating] = useState(false);
  const [selectedListId, setSelectedListId] = useState('');
  const mutable = trip.status === 'active';
  const managerId = `trip-${trip.id}-preparation-manager`;
  const headingId = `trip-${trip.id}-preparation-heading`;
  const totals = trip.preparationLists.reduce(
    (summary, list) => ({
      completed: summary.completed + list.completedItemCount,
      items: summary.items + list.totalItemCount,
    }),
    { completed: 0, items: 0 },
  );
  const remainingItemCount = Math.max(0, totals.items - totals.completed);
  const overallProgress =
    totals.items === 0 ? 0 : Math.round((totals.completed / totals.items) * 100);

  async function linkSelected() {
    const list = availableLists.find((candidate) => String(candidate.id) === selectedListId);
    if (!list) {
      return;
    }
    await onLink(list);
    setSelectedListId('');
  }

  return (
    <section
      className="trip-preparation-section familyos-trip-preparation-workbench"
      aria-labelledby={headingId}
    >
      <div className="trip-preparation-heading">
        <div className="trip-preparation-title-block">
          <div className="trip-preparation-title-line">
            <span className="trip-preparation-mark" aria-hidden="true">
              <ListChecks size={18} />
            </span>
            <div className="trip-preparation-title-copy">
              <h3 id={headingId}>出发准备</h3>
              <span>
                {trip.preparationLists.length === 0
                  ? '还没有清单'
                  : `${trip.preparationLists.length} 张清单已关联`}
              </span>
            </div>
          </div>
          <p>证件、药品和随身物品，都从这里逐项备齐。</p>
        </div>
        {mutable ? (
          <button
            className="button button-secondary trip-preparation-manage-button"
            type="button"
            onClick={() => {
              setManaging((current) => !current);
              setCreating(false);
            }}
            disabled={disabled}
            aria-expanded={managing}
            aria-controls={managerId}
          >
            <Link2 size={16} />
            {managing ? '收起管理' : '管理清单'}
          </button>
        ) : null}
      </div>

      {trip.preparationLists.length === 0 ? (
        <div className="state-box trip-preparation-empty">
          <ListChecks size={18} />
          <div>
            <strong>还没有出发清单</strong>
            <span>关联已有清单，或新建一张旅行专用清单。</span>
          </div>
        </div>
      ) : (
        <>
          <div className="trip-preparation-overview">
            <div className="trip-preparation-overview-count">
              <strong>
                {totals.completed}
                <span> / {totals.items}</span>
              </strong>
              <span>事项已完成</span>
            </div>
            <div className="trip-preparation-overview-progress">
              <div className="trip-preparation-overview-copy">
                <span>总准备进度</span>
                <strong>{overallProgress}%</strong>
              </div>
              <div
                className="trip-preparation-progress"
                role="progressbar"
                aria-label="出发准备总进度"
                aria-valuemin={0}
                aria-valuemax={100}
                aria-valuenow={overallProgress}
              >
                <span style={{ width: `${overallProgress}%` }} />
              </div>
            </div>
            <div className="trip-preparation-overview-state">
              <strong>
                {totals.items === 0
                  ? '等待补充'
                  : remainingItemCount === 0
                    ? '已经备齐'
                    : `还差 ${remainingItemCount} 项`}
              </strong>
              <span>
                {totals.items === 0
                  ? '清单里还没有事项'
                  : remainingItemCount === 0
                    ? '可以安心出发'
                    : '继续逐项确认'}
              </span>
            </div>
          </div>

          <div className="trip-preparation-list-grid">
            {trip.preparationLists.map((list, index) => {
              const progress =
                list.totalItemCount === 0
                  ? 0
                  : Math.round((list.completedItemCount / list.totalItemCount) * 100);
              const openable = list.status !== 'archived';
              return (
                <article className="trip-preparation-list-row" key={list.listId}>
                  <span className="trip-preparation-list-index" aria-hidden="true">
                    {String(index + 1).padStart(2, '0')}
                  </span>
                  <div className="trip-preparation-list-copy">
                    <div className="trip-preparation-list-meta">
                      <span>{listTypeLabel(list.listType)}</span>
                      <span>{listStatusLabel(list.status)}</span>
                      <span>
                        {list.targetDate
                          ? `${formatPreparationDate(list.targetDate)}前`
                          : '未设日期'}
                      </span>
                    </div>
                    <strong>{list.title}</strong>
                  </div>
                  <div className="trip-preparation-list-progress">
                    <div className="trip-preparation-list-progress-copy">
                      <span>
                        {list.completedItemCount} / {list.totalItemCount} 项
                      </span>
                      <strong>{progress}%</strong>
                    </div>
                    <div
                      className="trip-preparation-progress"
                      role="progressbar"
                      aria-label={`${list.title}进度`}
                      aria-valuemin={0}
                      aria-valuemax={100}
                      aria-valuenow={progress}
                    >
                      <span style={{ width: `${progress}%` }} />
                    </div>
                  </div>
                  <div className="trip-preparation-list-actions">
                    <button
                      className="button button-soft trip-preparation-open-button"
                      type="button"
                      onClick={() => onOpen(list)}
                      disabled={!openable}
                    >
                      <ArrowRight size={16} />
                      {openable ? '打开清单' : '清单已归档'}
                    </button>
                    {mutable ? (
                      <button
                        className="button button-secondary icon-button trip-preparation-unlink-button"
                        type="button"
                        aria-label={`解除关联 ${list.title}`}
                        onClick={() => {
                          if (
                            window.confirm(
                              `解除“${list.title}”与本次旅行的关联？清单不会被删除。`,
                            )
                          ) {
                            void onUnlink(list);
                          }
                        }}
                        disabled={disabled}
                      >
                        <Unlink size={15} />
                      </button>
                    ) : null}
                  </div>
                </article>
              );
            })}
          </div>
        </>
      )}

      {managing && mutable ? (
        <div className="trip-preparation-manager" id={managerId}>
          <div className="trip-preparation-manager-heading">
            <strong>管理关联清单</strong>
            <p>清单仍可在“家庭计划”中单独使用，解除关联不会删除清单。</p>
          </div>
          <div className="trip-preparation-link-row">
            <label className="field">
              <span>关联已有清单</span>
              <select
                className="select"
                value={selectedListId}
                onChange={(event) => setSelectedListId(event.target.value)}
                disabled={disabled || availableLists.length === 0}
              >
                <option value="">
                  {availableLists.length === 0 ? '没有可关联清单' : '选择一张清单'}
                </option>
                {availableLists.map((list) => (
                  <option key={list.id} value={list.id}>
                    {list.title} · {listStatusLabel(list.status)}
                  </option>
                ))}
              </select>
            </label>
            <button
              className="button button-soft"
              type="button"
              onClick={linkSelected}
              disabled={disabled || !selectedListId}
            >
              <Link2 size={16} />
              关联
            </button>
          </div>
          {!creating ? (
            <button
              className="button button-secondary trip-preparation-create-button"
              type="button"
              onClick={() => setCreating(true)}
              disabled={disabled}
            >
              <Plus size={16} />
              新建准备清单
            </button>
          ) : (
            <FamilyTripPreparationListEditor
              trip={trip}
              disabled={disabled}
              onCancel={() => setCreating(false)}
              onSubmit={async (request) => {
                await onCreate(request);
                setCreating(false);
              }}
            />
          )}
        </div>
      ) : null}
    </section>
  );
}

function formatPreparationDate(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric',
    day: 'numeric',
  }).format(new Date(`${value}T00:00:00`));
}
