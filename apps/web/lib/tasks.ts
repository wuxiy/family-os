import type {
  FamilyTask,
  TaskDraft,
  TaskDraftRequest,
  TaskFeedbackRequest,
  TaskPatchRequest,
  TaskRequest,
  TaskStatus,
} from '@family-os/types';
import { api } from './api-client';

export type TaskScope = 'today' | 'overdue' | 'pending' | 'completed';

export function listTasks(params: { scope?: TaskScope; status?: TaskStatus; date?: string } = {}) {
  const search = new URLSearchParams();
  if (params.scope) {
    search.set('scope', params.scope);
  }
  if (params.status) {
    search.set('status', params.status);
  }
  if (params.date) {
    search.set('date', params.date);
  }
  const query = search.toString();
  return api.get<FamilyTask[]>(`/tasks${query ? `?${query}` : ''}`);
}

export function createTask(body: TaskRequest) {
  return api.post<FamilyTask>('/tasks', body);
}

export function updateTask(id: number, body: TaskPatchRequest) {
  return api.patch<FamilyTask>(`/tasks/${id}`, body);
}

export function completeTask(id: number, body: TaskFeedbackRequest) {
  return api.post<FamilyTask>(`/tasks/${id}/complete`, body);
}

export function skipTask(id: number, body: TaskFeedbackRequest) {
  return api.post<FamilyTask>(`/tasks/${id}/skip`, body);
}

export function archiveTask(id: number) {
  return api.post<FamilyTask>(`/tasks/${id}/archive`);
}

export function draftTaskFromSuggestion(suggestionId: number) {
  return api.post<TaskDraft>(`/task-drafts/from-suggestion/${suggestionId}`);
}

export function draftTaskFromInbox(body: TaskDraftRequest) {
  return api.post<TaskDraft>('/task-drafts', body);
}
