import type {
  FamilyList,
  FamilyListItemPatchRequest,
  FamilyListItemRequest,
  FamilyListPatchRequest,
  FamilyListRequest,
  FamilyListStatus,
  FamilyListTemplate,
  FamilyListTemplateRequest,
} from '@family-os/types';
import { api } from './api-client';

export function listFamilyListTemplates() {
  return api.get<FamilyListTemplate[]>('/list-templates');
}

export function createFamilyListTemplate(body: FamilyListTemplateRequest) {
  return api.post<FamilyListTemplate>('/list-templates', body);
}

export function deleteFamilyListTemplate(id: number) {
  return api.del<void>(`/list-templates/${id}`);
}

export function listFamilyLists(status: FamilyListStatus = 'active') {
  return api.get<FamilyList[]>(`/lists?status=${status}`);
}

export function createFamilyList(body: FamilyListRequest) {
  return api.post<FamilyList>('/lists', body);
}

export function updateFamilyList(id: number, body: FamilyListPatchRequest) {
  return api.patch<FamilyList>(`/lists/${id}`, body);
}

export function addFamilyListItem(listId: number, body: FamilyListItemRequest) {
  return api.post<FamilyList>(`/lists/${listId}/items`, body);
}

export function updateFamilyListItem(listId: number, itemId: number, body: FamilyListItemPatchRequest) {
  return api.patch<FamilyList>(`/lists/${listId}/items/${itemId}`, body);
}

export function deleteFamilyListItem(listId: number, itemId: number) {
  return api.del<FamilyList>(`/lists/${listId}/items/${itemId}`);
}

export function completeFamilyList(id: number) {
  return api.post<FamilyList>(`/lists/${id}/complete`);
}

export function reopenFamilyList(id: number) {
  return api.post<FamilyList>(`/lists/${id}/reopen`);
}

export function archiveFamilyList(id: number) {
  return api.post<FamilyList>(`/lists/${id}/archive`);
}
