import { api } from './api-client';

export async function oidcEnabled(signal?: AbortSignal): Promise<boolean> {
  const response = await fetch('/api/v1/auth/oidc/config', { cache: 'no-store', signal });
  if (!response.ok) return false;
  const config: unknown = await response.json();
  return typeof config === 'object' && config !== null && 'enabled' in config && config.enabled === true;
}

export function login(password: string) {
  return api.post<void>('/auth/login', { password });
}

export function logout() {
  return api.post<void>('/auth/logout');
}
