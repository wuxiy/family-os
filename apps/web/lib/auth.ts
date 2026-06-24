import { api } from './api-client';

export function login(password: string) {
  return api.post<void>('/auth/login', { password });
}

export function logout() {
  return api.post<void>('/auth/logout');
}
