import type { ApiError } from '@family-os/types';

const DEFAULT_API_BASE = 'http://localhost:8080/api/v1';
const CONFIGURED_API_BASE = process.env.NEXT_PUBLIC_API_BASE_URL || DEFAULT_API_BASE;

export const API_BASE = resolveApiBase(CONFIGURED_API_BASE);

export class ApiException extends Error {
  constructor(public error: ApiError) {
    super(error.message);
    this.name = 'ApiException';
  }
}

function resolveApiBase(configuredBase: string) {
  const base = trimTrailingSlash(configuredBase);
  if (typeof window === 'undefined') {
    return base;
  }

  try {
    const apiUrl = new URL(base);
    const pageHost = window.location.hostname;
    if (isLoopbackHost(apiUrl.hostname) && isLoopbackHost(pageHost) && apiUrl.hostname !== pageHost) {
      apiUrl.hostname = pageHost;
      return trimTrailingSlash(apiUrl.toString());
    }
  } catch {
    return base;
  }

  return base;
}

function isLoopbackHost(hostname: string) {
  return hostname === 'localhost' || hostname === '127.0.0.1' || hostname === '::1' || hostname === '[::1]';
}

function trimTrailingSlash(value: string) {
  return value.replace(/\/+$/, '');
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      credentials: 'include',
      headers: {
        ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
        ...(init?.headers || {}),
      },
      ...init,
    });
  } catch {
    throw new ApiException({
      code: 'NETWORK_ERROR',
      message: '无法连接后端服务，请确认 API 已启动。',
      retryable: true,
    });
  }

  const text = await response.text();
  if (!response.ok) {
    let error: ApiError;
    try {
      error = JSON.parse(text) as ApiError;
    } catch {
      error = { code: 'INTERNAL_ERROR', message: response.statusText || '请求失败', retryable: false };
    }
    if ((response.status === 401 || error.code === 'UNAUTHORIZED') && typeof window !== 'undefined') {
      const next = encodeURIComponent(window.location.pathname + window.location.search);
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = `/login?next=${next}`;
      }
    }
    throw new ApiException(error);
  }
  return (text ? JSON.parse(text) : undefined) as T;
}

export const api = {
  get: <T>(path: string, signal?: AbortSignal) => request<T>(path, { signal }),
  post: <T>(path: string, body?: unknown) =>
    request<T>(path, { method: 'POST', body: JSON.stringify(body ?? {}) }),
  patch: <T>(path: string, body: unknown) =>
    request<T>(path, { method: 'PATCH', body: JSON.stringify(body) }),
  put: <T>(path: string, body: unknown) =>
    request<T>(path, { method: 'PUT', body: JSON.stringify(body) }),
  del: <T>(path: string) => request<T>(path, { method: 'DELETE' }),
};
