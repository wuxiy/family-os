import type {
  ChildGrowthEntry,
  ChildGrowthEntryRequest,
  ChildGrowthTopic,
  ChildEntryDraft,
  ChildEntryDraftRequest,
  ChildHomeInsight,
  ChildRuleExperiment,
  ChildRuleExperimentRequest,
  ChildRuleReview,
  ChildTopicRequest,
  ChildTopicFacts,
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

export async function getCurrentChildExperiment(topicId: number) {
  return (await api.get<ChildRuleExperiment | null | undefined>(`/child/topics/${topicId}/experiments/current`)) ?? null;
}

export function createChildExperiment(topicId: number, body: ChildRuleExperimentRequest) {
  return api.post<ChildRuleExperiment>(`/child/topics/${topicId}/experiments`, body);
}

export function updateChildExperiment(experimentId: number, body: ChildRuleExperimentRequest) {
  return api.patch<ChildRuleExperiment>(`/child/experiments/${experimentId}`, body);
}

export function pauseChildExperiment(experimentId: number) {
  return api.post<ChildRuleExperiment>(`/child/experiments/${experimentId}/pause`);
}

export function completeChildExperiment(experimentId: number) {
  return api.post<ChildRuleExperiment>(`/child/experiments/${experimentId}/complete`);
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

export function draftChildEntryFromText(body: ChildEntryDraftRequest) {
  return api.post<ChildEntryDraft>('/child/entry-drafts/from-text', body);
}

export function getChildTopicFacts(topicId: number, days = 7) {
  return api.get<ChildTopicFacts>(`/child/topics/${topicId}/facts?days=${days}`);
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
