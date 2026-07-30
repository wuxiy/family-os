import type {
  FamilyListRequest,
  FamilyTrip,
  FamilyTripItineraryItemPatchRequest,
  FamilyTripItineraryItemRequest,
  FamilyTripPatchRequest,
  FamilyTripRequest,
  FamilyTripStatus,
} from '@family-os/types';
import { api } from './api-client';

export function listFamilyTrips(status: FamilyTripStatus = 'active') {
  return api.get<FamilyTrip[]>(`/trips?status=${status}`);
}

export function getFamilyTrip(id: number) {
  return api.get<FamilyTrip>(`/trips/${id}`);
}

export function createFamilyTrip(body: FamilyTripRequest) {
  return api.post<FamilyTrip>('/trips', body);
}

export function updateFamilyTrip(id: number, body: FamilyTripPatchRequest) {
  return api.patch<FamilyTrip>(`/trips/${id}`, body);
}

export function completeFamilyTrip(id: number) {
  return api.post<FamilyTrip>(`/trips/${id}/complete`);
}

export function reopenFamilyTrip(id: number) {
  return api.post<FamilyTrip>(`/trips/${id}/reopen`);
}

export function archiveFamilyTrip(id: number) {
  return api.post<FamilyTrip>(`/trips/${id}/archive`);
}

export function addFamilyTripItineraryItem(id: number, body: FamilyTripItineraryItemRequest) {
  return api.post<FamilyTrip>(`/trips/${id}/itinerary-items`, body);
}

export function updateFamilyTripItineraryItem(
  id: number,
  itemId: number,
  body: FamilyTripItineraryItemPatchRequest,
) {
  return api.patch<FamilyTrip>(`/trips/${id}/itinerary-items/${itemId}`, body);
}

export function deleteFamilyTripItineraryItem(id: number, itemId: number) {
  return api.del<FamilyTrip>(`/trips/${id}/itinerary-items/${itemId}`);
}

export function createFamilyTripPreparationList(id: number, body: FamilyListRequest) {
  return api.post<FamilyTrip>(`/trips/${id}/preparation-lists`, body);
}

export function linkFamilyTripPreparationList(id: number, listId: number) {
  return api.post<FamilyTrip>(`/trips/${id}/preparation-lists/${listId}`);
}

export function unlinkFamilyTripPreparationList(id: number, listId: number) {
  return api.del<FamilyTrip>(`/trips/${id}/preparation-lists/${listId}`);
}
