'use client';

import type {
  FamilyList,
  FamilyListRequest,
  FamilyMember,
  FamilyTrip,
  FamilyTripItineraryItem,
  FamilyTripItineraryItemRequest,
  FamilyTripPatchRequest,
  FamilyTripPreparationList,
  FamilyTripRequest,
  FamilyTripStatus,
} from '@family-os/types';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plane } from 'lucide-react';
import { useState } from 'react';
import { toast } from 'sonner';
import { ApiException } from '@/lib/api-client';
import {
  addFamilyTripItineraryItem,
  archiveFamilyTrip,
  completeFamilyTrip,
  createFamilyTrip,
  createFamilyTripPreparationList,
  deleteFamilyTripItineraryItem,
  linkFamilyTripPreparationList,
  listFamilyTrips,
  reopenFamilyTrip,
  unlinkFamilyTripPreparationList,
  updateFamilyTrip,
  updateFamilyTripItineraryItem,
} from '@/lib/family-trips';
import { listFamilyLists } from '@/lib/family-lists';
import { handleTabKeyDown } from '@/components/ui/accessible-tabs';
import { QueryState } from '@/components/ui/query-state';
import { FamilyTripCard } from './FamilyTripCard';
import { FamilyTripEditor } from './FamilyTripEditor';

type TripTab = Extract<FamilyTripStatus, 'active' | 'completed'>;

const TRIP_TABS: Array<{ value: TripTab; label: string }> = [
  { value: 'active', label: '进行中' },
  { value: 'completed', label: '已完成' },
];

export function FamilyTripsPanel({
  members,
  showCreate,
  onCreateChange,
  onOpenPreparationList,
}: {
  members: FamilyMember[];
  showCreate: boolean;
  onCreateChange: (value: boolean) => void;
  onOpenPreparationList: (list: FamilyTripPreparationList) => void;
}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState<TripTab>('active');
  const [editingTrip, setEditingTrip] = useState<FamilyTrip | null>(null);
  const activeTripsQuery = useQuery<FamilyTrip[]>({
    queryKey: ['family-trips', 'active'],
    queryFn: () => listFamilyTrips('active'),
  });
  const completedTripsQuery = useQuery<FamilyTrip[]>({
    queryKey: ['family-trips', 'completed'],
    queryFn: () => listFamilyTrips('completed'),
  });
  const activeListsQuery = useQuery<FamilyList[]>({
    queryKey: ['family-lists', 'active'],
    queryFn: () => listFamilyLists('active'),
  });
  const completedListsQuery = useQuery<FamilyList[]>({
    queryKey: ['family-lists', 'completed'],
    queryFn: () => listFamilyLists('completed'),
  });

  const createTripMutation = useMutation({
    mutationFn: (request: FamilyTripRequest) => createFamilyTrip(request),
    onSuccess: () => {
      toast.success('旅行计划已创建');
      onCreateChange(false);
      invalidateTrips(queryClient);
    },
    onError: showError('旅行创建失败'),
  });
  const updateTripMutation = useMutation({
    mutationFn: ({ trip, request }: { trip: FamilyTrip; request: FamilyTripPatchRequest }) =>
      updateFamilyTrip(trip.id, request),
    onSuccess: () => {
      toast.success('旅行计划已更新');
      setEditingTrip(null);
      invalidateTrips(queryClient);
    },
    onError: showError('旅行更新失败'),
  });
  const completeTripMutation = useMutation({
    mutationFn: (trip: FamilyTrip) => completeFamilyTrip(trip.id),
    onSuccess: () => {
      toast.success('旅行已完成并保留记录');
      invalidateTrips(queryClient);
    },
    onError: showError('旅行完成失败'),
  });
  const reopenTripMutation = useMutation({
    mutationFn: (trip: FamilyTrip) => reopenFamilyTrip(trip.id),
    onSuccess: () => {
      toast.success('旅行已重新打开');
      invalidateTrips(queryClient);
    },
    onError: showError('旅行重新打开失败'),
  });
  const archiveTripMutation = useMutation({
    mutationFn: (trip: FamilyTrip) => archiveFamilyTrip(trip.id),
    onSuccess: (_updatedTrip, trip) => {
      toast.success('旅行已归档', {
        action: {
          label: '撤销',
          onClick: () => reopenTripMutation.mutate(trip),
        },
      });
      invalidateTrips(queryClient);
    },
    onError: showError('旅行归档失败'),
  });
  const addItemMutation = useMutation({
    mutationFn: ({ trip, request }: { trip: FamilyTrip; request: FamilyTripItineraryItemRequest }) =>
      addFamilyTripItineraryItem(trip.id, request),
    onSuccess: () => {
      toast.success('行程已添加');
      invalidateTrips(queryClient);
    },
    onError: showError('行程添加失败'),
  });
  const updateItemMutation = useMutation({
    mutationFn: ({
      trip,
      item,
      request,
    }: {
      trip: FamilyTrip;
      item: FamilyTripItineraryItem;
      request: FamilyTripItineraryItemRequest;
    }) => updateFamilyTripItineraryItem(trip.id, item.id, request),
    onSuccess: () => {
      toast.success('行程已更新');
      invalidateTrips(queryClient);
    },
    onError: showError('行程更新失败'),
  });
  const deleteItemMutation = useMutation({
    mutationFn: ({ trip, item }: { trip: FamilyTrip; item: FamilyTripItineraryItem }) =>
      deleteFamilyTripItineraryItem(trip.id, item.id),
    onSuccess: (_updatedTrip, variables) => {
      toast.success('行程已删除', {
        action: {
          label: '撤销',
          onClick: () => addItemMutation.mutate({
            trip: variables.trip,
            request: {
              itemDate: variables.item.itemDate,
              startTime: variables.item.startTime,
              endTime: variables.item.endTime,
              title: variables.item.title,
              location: variables.item.location,
              notes: variables.item.notes,
            },
          }),
        },
      });
      invalidateTrips(queryClient);
    },
    onError: showError('行程删除失败'),
  });
  const createPreparationListMutation = useMutation({
    mutationFn: ({
      trip,
      request,
    }: {
      trip: FamilyTrip;
      request: FamilyListRequest;
    }) => createFamilyTripPreparationList(trip.id, request),
    onSuccess: () => {
      toast.success('准备清单已创建并关联');
      invalidateTripLists(queryClient);
    },
    onError: showError('准备清单创建失败'),
  });
  const linkPreparationListMutation = useMutation({
    mutationFn: ({ trip, list }: { trip: FamilyTrip; list: FamilyList }) =>
      linkFamilyTripPreparationList(trip.id, list.id),
    onSuccess: () => {
      toast.success('准备清单已关联');
      invalidateTripLists(queryClient);
    },
    onError: showError('准备清单关联失败'),
  });
  const restorePreparationListMutation = useMutation({
    mutationFn: ({ trip, listId }: { trip: FamilyTrip; listId: number }) =>
      linkFamilyTripPreparationList(trip.id, listId),
    onSuccess: () => {
      toast.success('已恢复关联');
      invalidateTripLists(queryClient);
    },
    onError: showError('恢复关联失败'),
  });
  const unlinkPreparationListMutation = useMutation({
    mutationFn: ({
      trip,
      list,
    }: {
      trip: FamilyTrip;
      list: FamilyTripPreparationList;
    }) => unlinkFamilyTripPreparationList(trip.id, list.listId),
    onSuccess: (_updatedTrip, variables) => {
      toast.success('已解除关联，清单仍然保留', {
        action: {
          label: '撤销',
          onClick: () => restorePreparationListMutation.mutate({
            trip: variables.trip,
            listId: variables.list.listId,
          }),
        },
      });
      invalidateTripLists(queryClient);
    },
    onError: showError('解除关联失败'),
  });

  const trips = activeTab === 'active'
    ? activeTripsQuery.data ?? []
    : completedTripsQuery.data ?? [];
  const tripsQuery = activeTab === 'active' ? activeTripsQuery : completedTripsQuery;
  const tripsLoading =
    tripsQuery.isLoading || activeListsQuery.isLoading || completedListsQuery.isLoading;
  const tripsError = tripsQuery.error ?? activeListsQuery.error ?? completedListsQuery.error;
  const retryTrips = () => {
    tripsQuery.refetch();
    activeListsQuery.refetch();
    completedListsQuery.refetch();
  };
  const linkedListIds = new Set(
    [...(activeTripsQuery.data ?? []), ...(completedTripsQuery.data ?? [])]
      .flatMap((trip) => trip.preparationLists)
      .map((list) => list.listId),
  );
  const availableLists = [
    ...(activeListsQuery.data ?? []),
    ...(completedListsQuery.data ?? []),
  ].filter((list) => !linkedListIds.has(list.id));
  const disabled =
    createTripMutation.isPending ||
    updateTripMutation.isPending ||
    completeTripMutation.isPending ||
    reopenTripMutation.isPending ||
    archiveTripMutation.isPending ||
    addItemMutation.isPending ||
    updateItemMutation.isPending ||
    deleteItemMutation.isPending ||
    createPreparationListMutation.isPending ||
    linkPreparationListMutation.isPending ||
    unlinkPreparationListMutation.isPending ||
    restorePreparationListMutation.isPending;

  return (
    <>
      <div className="task-tabs" role="tablist" aria-label="旅行范围" aria-orientation="horizontal">
        {TRIP_TABS.map((tab) => {
          const count = tab.value === 'active'
            ? activeTripsQuery.data?.length ?? 0
            : completedTripsQuery.data?.length ?? 0;
          return (
            <button
              key={tab.value}
              id={`trip-tab-${tab.value}`}
              className={`task-tab ${activeTab === tab.value ? 'active' : ''}`}
              type="button"
              role="tab"
              aria-selected={activeTab === tab.value}
              aria-controls={`trip-panel-${tab.value}`}
              tabIndex={activeTab === tab.value ? 0 : -1}
              onKeyDown={handleTabKeyDown}
              onClick={() => setActiveTab(tab.value)}
            >
              {tab.label}
              <span>{count}</span>
            </button>
          );
        })}
      </div>

      {showCreate ? (
        <FamilyTripEditor
          members={members}
          disabled={disabled}
          onCancel={() => onCreateChange(false)}
          onCreate={(request) => createTripMutation.mutateAsync(request)}
          onUpdate={async () => undefined}
        />
      ) : null}

      {editingTrip ? (
        <FamilyTripEditor
          key={editingTrip.id}
          trip={editingTrip}
          members={members}
          disabled={disabled}
          onCancel={() => setEditingTrip(null)}
          onCreate={async () => undefined}
          onUpdate={(request) => updateTripMutation.mutateAsync({ trip: editingTrip, request })}
        />
      ) : null}

      <section id={`trip-panel-${activeTab}`} className="task-section" role="tabpanel" aria-labelledby={`trip-tab-${activeTab}`} tabIndex={0}>
        <div>
          <h2 className="panel-title">{activeTab === 'active' ? '旅行计划' : '完成的旅行'}</h2>
          <p className="muted">
            {activeTab === 'active'
              ? '把目的地、同行成员和每天的安排留在同一个地方。'
              : '旅行结束后，行程仍会作为家庭记录保留。'}
          </p>
        </div>
        <QueryState
          isLoading={tripsLoading}
          error={tripsError}
          isEmpty={trips.length === 0}
          empty={
            <>
              <Plane size={20} />
              <span>
                {activeTab === 'active'
                  ? '还没有旅行计划。新建一趟旅行，再逐日添加安排。'
                  : '还没有完成的旅行。'}
              </span>
            </>
          }
          onRetry={retryTrips}
        >
          <div className="family-trip-grid">
            {trips.map((trip) => (
              <FamilyTripCard
                key={trip.id}
                trip={trip}
                members={members}
                availableLists={availableLists}
                disabled={disabled}
                onAddItineraryItem={(request) => addItemMutation.mutateAsync({ trip, request })}
                onArchive={() => archiveTripMutation.mutateAsync(trip)}
                onComplete={() => completeTripMutation.mutateAsync(trip)}
                onCreatePreparationList={(request) =>
                  createPreparationListMutation.mutateAsync({ trip, request })
                }
                onDeleteItineraryItem={(item) => deleteItemMutation.mutateAsync({ trip, item })}
                onEdit={() => setEditingTrip(trip)}
                onLinkPreparationList={(list) =>
                  linkPreparationListMutation.mutateAsync({ trip, list })
                }
                onOpenPreparationList={onOpenPreparationList}
                onReopen={() => reopenTripMutation.mutateAsync(trip)}
                onUnlinkPreparationList={(list) =>
                  unlinkPreparationListMutation.mutateAsync({ trip, list })
                }
                onUpdateItineraryItem={(item, request) =>
                  updateItemMutation.mutateAsync({ trip, item, request })
                }
              />
            ))}
          </div>
        </QueryState>
      </section>
    </>
  );
}

function invalidateTrips(queryClient: ReturnType<typeof useQueryClient>) {
  queryClient.invalidateQueries({ queryKey: ['family-trips'] });
}

function invalidateTripLists(queryClient: ReturnType<typeof useQueryClient>) {
  invalidateTrips(queryClient);
  queryClient.invalidateQueries({ queryKey: ['family-lists'] });
}

function showError(fallback: string) {
  return (error: Error) => {
    toast.error(error instanceof ApiException ? error.error.message : fallback);
  };
}
