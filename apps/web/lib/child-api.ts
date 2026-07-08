import type {
  ChildGrowthEntry,
  ChildGrowthEntryRequest,
  ChildGrowthTopic,
  ChildHomeInsight,
  ChildRuleReview,
  ChildTopicRequest,
  MemoryCandidate,
  TaskDraft,
} from '@family-os/types';
import { api } from './api-client';

export function listChildTopics(status: 'active' | 'archived' = 'active') {
  return api.get<ChildGrowthTopic[]>(`/child/topics?status=${status}`);
}

export function createChildTopic(body: ChildTopicRequest) {
  return api.post<ChildGrowthTopic>('/child/topics', body);
}

export function archiveChildTopic(topicId: number) {
  return api.post<ChildGrowthTopic>(`/child/topics/${topicId}/archive`);
}

export function listChildEntries(params: { topicId?: number; dateFrom?: string; dateTo?: string } = {}) {
  const search = new URLSearchParams();
  if (params.topicId) {
    search.set('topicId', String(params.topicId));
  }
  if (params.dateFrom) {
    search.set('dateFrom', params.dateFrom);
  }
  if (params.dateTo) {
    search.set('dateTo', params.dateTo);
  }
  const query = search.toString();
  return api.get<ChildGrowthEntry[]>(`/child/entries${query ? `?${query}` : ''}`);
}

export function createChildEntry(body: ChildGrowthEntryRequest) {
  return api.post<ChildGrowthEntry>('/child/entries', body);
}

export function createChildReview(topicId: number) {
  return api.post<ChildRuleReview>(`/child/topics/${topicId}/reviews`);
}

export async function getLatestChildReview(topicId: number) {
  return (await api.get<ChildRuleReview | null | undefined>(`/child/topics/${topicId}/reviews/latest`)) ?? null;
}

export function draftTaskFromChildReview(reviewId: number) {
  return api.post<TaskDraft>(`/child/reviews/${reviewId}/task-draft`);
}

export function createMemoryCandidatesFromChildReview(reviewId: number) {
  return api.post<MemoryCandidate[]>(`/child/reviews/${reviewId}/memory-candidates`);
}

export async function getChildHomeInsight() {
  return (await api.get<ChildHomeInsight | null | undefined>('/child/insight')) ?? null;
}
