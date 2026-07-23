import type {
  ChildGrowthEntry,
  ChildGrowthEntryRequest,
  ChildGrowthTopic,
  ChildEntryDraft,
  ChildEntryDraftRequest,
  ChildHomeInsight,
  ChildRuleExperiment,
  ChildRuleExperimentRequest,
  ChildRulePlaybook,
  ChildRulePlaybookDraft,
  ChildRulePlaybookDraftRequest,
  ChildRulePlaybookRequest,
  ChildRuleReview,
  ChildEveningReviewDraft,
  ChildEveningReviewDraftRequest,
  ChildWeeklyRuleReview,
  ChildWeeklyRuleReviewDraft,
  ChildWeeklyRuleReviewDraftRequest,
  ChildWeeklyRuleReviewRequest,
  ChildTopicRequest,
  ChildTopicFacts,
  ChildRegulationEpisode,
  ChildRegulationEpisodeRequest,
  ChildRegulationReview,
  ChildRegulationReviewDraft,
  ChildRegulationReviewDraftRequest,
  ChildRegulationReviewRequest,
  ChildDecisionContext,
  ChildDecisionDraft,
  ChildDecisionDraftRequest,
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

export async function getCurrentChildPlaybook(topicId: number) {
  return (await api.get<ChildRulePlaybook | null | undefined>(`/child/topics/${topicId}/playbooks/current`)) ?? null;
}

export function createChildPlaybook(topicId: number, body: ChildRulePlaybookRequest) {
  return api.post<ChildRulePlaybook>(`/child/topics/${topicId}/playbooks`, body);
}

export function updateChildPlaybook(playbookId: number, body: ChildRulePlaybookRequest) {
  return api.patch<ChildRulePlaybook>(`/child/playbooks/${playbookId}`, body);
}

export function archiveChildPlaybook(playbookId: number) {
  return api.post<ChildRulePlaybook>(`/child/playbooks/${playbookId}/archive`);
}

export function draftChildPlaybookFromReview(topicId: number, body: ChildRulePlaybookDraftRequest) {
  return api.post<ChildRulePlaybookDraft>(`/child/topics/${topicId}/playbook-drafts/from-review`, body);
}

export function draftChildEveningReview(topicId: number, body: ChildEveningReviewDraftRequest) {
  return api.post<ChildEveningReviewDraft>(`/child/topics/${topicId}/evening-review-drafts`, body);
}

export function draftChildWeeklyReview(topicId: number, body: ChildWeeklyRuleReviewDraftRequest) {
  return api.post<ChildWeeklyRuleReviewDraft>(`/child/topics/${topicId}/weekly-review-drafts`, body);
}

export function listChildWeeklyReviews(topicId: number, limit = 8) {
  return api.get<ChildWeeklyRuleReview[]>(`/child/topics/${topicId}/weekly-reviews?limit=${limit}`);
}

export function createChildWeeklyReview(topicId: number, body: ChildWeeklyRuleReviewRequest) {
  return api.post<ChildWeeklyRuleReview>(`/child/topics/${topicId}/weekly-reviews`, body);
}

export function draftTaskFromChildWeeklyReview(weeklyReviewId: number) {
  return api.post<TaskDraft>(`/child/weekly-reviews/${weeklyReviewId}/task-draft`);
}

export function createMemoryCandidatesFromChildWeeklyReview(weeklyReviewId: number) {
  return api.post<MemoryCandidate[]>(`/child/weekly-reviews/${weeklyReviewId}/memory-candidates`);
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

export function createMemoryCandidatesFromChildPlaybook(playbookId: number) {
  return api.post<MemoryCandidate[]>(`/child/playbooks/${playbookId}/memory-candidates`);
}

export async function getChildHomeInsight() {
  return (await api.get<ChildHomeInsight | null | undefined>('/child/insight')) ?? null;
}

export function listChildRegulationEpisodes(params: { childMemberId?: number; dateFrom?: string; dateTo?: string } = {}) {
  const search = new URLSearchParams();
  if (params.childMemberId) search.set('childMemberId', String(params.childMemberId));
  if (params.dateFrom) search.set('dateFrom', params.dateFrom);
  if (params.dateTo) search.set('dateTo', params.dateTo);
  const query = search.toString();
  return api.get<ChildRegulationEpisode[]>(`/child/regulation/episodes${query ? `?${query}` : ''}`);
}

export function createChildRegulationEpisode(body: ChildRegulationEpisodeRequest) {
  return api.post<ChildRegulationEpisode>('/child/regulation/episodes', body);
}

export function draftChildRegulationReview(body: ChildRegulationReviewDraftRequest) {
  return api.post<ChildRegulationReviewDraft>('/child/regulation/review-drafts', body);
}

export function createChildRegulationReview(body: ChildRegulationReviewRequest) {
  return api.post<ChildRegulationReview>('/child/regulation/reviews', body);
}

export function listChildRegulationReviews(childMemberId: number, limit = 8) {
  return api.get<ChildRegulationReview[]>(`/child/regulation/reviews?childMemberId=${childMemberId}&limit=${limit}`);
}

export function draftTaskFromChildRegulationReview(reviewId: number) {
  return api.post<TaskDraft>(`/child/regulation/reviews/${reviewId}/task-draft`);
}

export function getChildDecisionContext(childMemberId: number | null, query: string) {
  const params = new URLSearchParams({ query });
  if (childMemberId != null) params.set('childMemberId', String(childMemberId));
  return api.get<ChildDecisionContext>(`/child/decision-context?${params.toString()}`);
}

export function draftChildDecision(body: ChildDecisionDraftRequest) {
  return api.post<ChildDecisionDraft>('/child/decision-drafts', body);
}
