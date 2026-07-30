'use client';

import type {
  FamilyList,
  FamilyListRequest,
  FamilyMember,
  FamilyTrip,
  FamilyTripItineraryItem,
  FamilyTripItineraryItemRequest,
  FamilyTripPreparationList,
} from '@family-os/types';
import {
  Archive,
  CalendarDays,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  MapPin,
  Pencil,
  Plus,
  RotateCcw,
  Trash2,
  Users,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import { sensitivityLabel } from '@/components/tasks/task-copy';
import { FamilyTripItineraryEditor } from './FamilyTripItineraryEditor';
import { FamilyTripPreparationLists } from './FamilyTripPreparationLists';

export function FamilyTripCard({
  trip,
  members,
  availableLists,
  disabled,
  onAddItineraryItem,
  onArchive,
  onComplete,
  onCreatePreparationList,
  onDeleteItineraryItem,
  onEdit,
  onLinkPreparationList,
  onOpenPreparationList,
  onReopen,
  onUnlinkPreparationList,
  onUpdateItineraryItem,
}: {
  trip: FamilyTrip;
  members: FamilyMember[];
  availableLists: FamilyList[];
  disabled?: boolean;
  onAddItineraryItem: (request: FamilyTripItineraryItemRequest) => Promise<unknown>;
  onArchive: () => Promise<unknown>;
  onComplete: () => Promise<unknown>;
  onCreatePreparationList: (request: FamilyListRequest) => Promise<unknown>;
  onDeleteItineraryItem: (item: FamilyTripItineraryItem) => Promise<unknown>;
  onEdit: () => void;
  onLinkPreparationList: (list: FamilyList) => Promise<unknown>;
  onOpenPreparationList: (list: FamilyTripPreparationList) => void;
  onReopen: () => Promise<unknown>;
  onUnlinkPreparationList: (list: FamilyTripPreparationList) => Promise<unknown>;
  onUpdateItineraryItem: (
    item: FamilyTripItineraryItem,
    request: FamilyTripItineraryItemRequest,
  ) => Promise<unknown>;
}) {
  const [expanded, setExpanded] = useState(trip.itineraryItems.length === 0);
  const [addingItem, setAddingItem] = useState(false);
  const [editingItem, setEditingItem] = useState<FamilyTripItineraryItem | null>(null);
  const memberNameById = useMemo(
    () => new Map(members.map((member) => [member.id, member.displayName])),
    [members],
  );
  const itineraryByDate = useMemo(() => {
    const grouped = new Map<string, FamilyTripItineraryItem[]>();
    for (const item of trip.itineraryItems) {
      const current = grouped.get(item.itemDate) ?? [];
      current.push(item);
      grouped.set(item.itemDate, current);
    }
    return [...grouped.entries()];
  }, [trip.itineraryItems]);
  const memberNames = trip.memberIds
    .map((memberId) => memberNameById.get(memberId) ?? `#${memberId}`)
    .join(' · ');
  const mutable = trip.status === 'active';

  return (
    <article className="card family-trip-card" aria-label={`${trip.title}旅行计划`}>
      <div className="family-trip-header">
        <div className="family-trip-heading">
          <div className="chip-row">
            <span className="chip">{trip.destination}</span>
            <span className="chip">{sensitivityLabel(trip.sensitivityLevel)}</span>
            {trip.status === 'completed' ? <span className="chip">已完成</span> : null}
          </div>
          <h2 className="panel-title">{trip.title}</h2>
          <div className="family-trip-meta">
            <span>
              <CalendarDays size={15} />
              {formatDateRange(trip.startDate, trip.endDate)}
            </span>
            {memberNames ? (
              <span>
                <Users size={15} />
                {memberNames}
              </span>
            ) : null}
          </div>
        </div>
        <div className="button-row">
          {mutable ? (
            <>
              <button
                className="button button-secondary icon-button"
                type="button"
                aria-label="编辑旅行"
                onClick={onEdit}
                disabled={disabled}
              >
                <Pencil size={16} />
              </button>
              <button
                className="button button-soft"
                type="button"
                onClick={onComplete}
                disabled={disabled}
              >
                <CheckCircle2 size={16} />
                完成旅行
              </button>
            </>
          ) : (
            <button className="button button-soft" type="button" onClick={onReopen} disabled={disabled}>
              <RotateCcw size={16} />
              重新打开
            </button>
          )}
          <button
            className="button button-secondary icon-button"
            type="button"
            aria-label="归档旅行"
            onClick={() => {
              if (window.confirm(`归档“${trip.title}”？归档后将从默认旅行列表隐藏。`)) {
                void onArchive();
              }
            }}
            disabled={disabled}
          >
            <Archive size={16} />
          </button>
        </div>
      </div>

      {trip.notes ? <p className="family-trip-notes">{trip.notes}</p> : null}

      <FamilyTripPreparationLists
        trip={trip}
        availableLists={availableLists}
        disabled={disabled}
        onCreate={onCreatePreparationList}
        onLink={onLinkPreparationList}
        onOpen={onOpenPreparationList}
        onUnlink={onUnlinkPreparationList}
      />

      <div className="family-trip-itinerary-summary">
        <div>
          <span className="section-label">每日行程</span>
          <strong>{trip.itineraryItems.length} 条记录</strong>
        </div>
        <div className="button-row">
          {mutable ? (
            <button
              className="button button-secondary"
              type="button"
              onClick={() => {
                setExpanded(true);
                setEditingItem(null);
                setAddingItem(true);
              }}
              disabled={disabled}
            >
              <Plus size={16} />
              添加行程
            </button>
          ) : null}
          {trip.itineraryItems.length > 0 ? (
            <button
              className="button button-secondary"
              type="button"
              onClick={() => setExpanded((current) => !current)}
            >
              {expanded ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
              {expanded ? '收起' : '查看行程'}
            </button>
          ) : null}
        </div>
      </div>

      {addingItem ? (
        <FamilyTripItineraryEditor
          trip={trip}
          disabled={disabled}
          onCancel={() => setAddingItem(false)}
          onSubmit={async (request) => {
            await onAddItineraryItem(request);
            setAddingItem(false);
          }}
        />
      ) : null}

      {editingItem ? (
        <FamilyTripItineraryEditor
          key={editingItem.id}
          trip={trip}
          item={editingItem}
          disabled={disabled}
          onCancel={() => setEditingItem(null)}
          onSubmit={async (request) => {
            await onUpdateItineraryItem(editingItem, request);
            setEditingItem(null);
          }}
        />
      ) : null}

      {expanded && trip.itineraryItems.length === 0 && !addingItem ? (
        <div className="state-box trip-itinerary-empty">
          还没有行程记录。可以先记下第一天到达、住宿或最想去的地方。
        </div>
      ) : null}

      {expanded && itineraryByDate.length > 0 ? (
        <div className="trip-itinerary-days">
          {itineraryByDate.map(([date, items]) => (
            <section className="trip-itinerary-day" key={date}>
              <div className="trip-itinerary-date">
                <span>{formatDate(date)}</span>
                <small>{weekday(date)}</small>
              </div>
              <div className="trip-itinerary-items">
                {items.map((item) => (
                  <article className="trip-itinerary-item" key={item.id}>
                    <div className="trip-itinerary-time">{formatTimeRange(item)}</div>
                    <div className="trip-itinerary-copy">
                      <strong>{item.title}</strong>
                      {item.location ? (
                        <span>
                          <MapPin size={14} />
                          {item.location}
                        </span>
                      ) : null}
                      {item.notes ? <p>{item.notes}</p> : null}
                    </div>
                    {mutable ? (
                      <div className="family-list-item-actions">
                        <button
                          className="button button-secondary icon-button"
                          type="button"
                          aria-label={`编辑 ${item.title}`}
                          onClick={() => {
                            setAddingItem(false);
                            setEditingItem(item);
                          }}
                          disabled={disabled}
                        >
                          <Pencil size={14} />
                        </button>
                        <button
                          className="button button-secondary icon-button"
                          type="button"
                          aria-label={`删除 ${item.title}`}
                          onClick={() => {
                            if (window.confirm(`删除行程“${item.title}”？`)) {
                              void onDeleteItineraryItem(item);
                            }
                          }}
                          disabled={disabled}
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    ) : null}
                  </article>
                ))}
              </div>
            </section>
          ))}
        </div>
      ) : null}
    </article>
  );
}

function formatDateRange(startDate: string, endDate: string) {
  if (startDate === endDate) {
    return formatDate(startDate);
  }
  return `${formatDate(startDate)} – ${formatDate(endDate)}`;
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric' }).format(
    new Date(`${value}T00:00:00`),
  );
}

function weekday(value: string) {
  return new Intl.DateTimeFormat('zh-CN', { weekday: 'short' }).format(
    new Date(`${value}T00:00:00`),
  );
}

function formatTimeRange(item: FamilyTripItineraryItem) {
  if (!item.startTime) {
    return '时间待定';
  }
  const start = item.startTime.slice(0, 5);
  return item.endTime ? `${start}–${item.endTime.slice(0, 5)}` : start;
}
