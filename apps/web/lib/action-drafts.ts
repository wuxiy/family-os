import type { ActionDraft, ActionDraftRequest } from '@family-os/types';
import { api } from './api-client';

export function createActionDraft(body: ActionDraftRequest) {
  return api.post<ActionDraft>('/action-drafts', body);
}
