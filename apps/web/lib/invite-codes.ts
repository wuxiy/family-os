import type { CreatedInviteCode, InviteCode, InviteCodeCreateRequest } from '@family-os/types';
import { api } from './api-client';

export function listInviteCodes() {
  return api.get<InviteCode[]>('/invite-codes');
}

export function createInviteCode(body: InviteCodeCreateRequest) {
  return api.post<CreatedInviteCode>('/invite-codes', body);
}

export function revokeInviteCode(id: number) {
  return api.del<void>(`/invite-codes/${id}`);
}
