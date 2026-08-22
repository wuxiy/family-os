import Taro from '@tarojs/taro';
import type { ApiError } from '@family-os/types';
import type { Transport, TransportRequest } from './transport';
import { taroTransport } from './request';
import { retryAfterSecondsFrom } from './request';
import { clearToken, getToken } from './session';

export class ApiException extends Error {
  readonly status: number;
  readonly retryAfterSeconds: number | null;

  constructor(
    public error: ApiError,
    status: number,
    retryAfterSeconds: number | null = null,
  ) {
    super(error.message);
    this.name = 'ApiException';
    this.status = status;
    this.retryAfterSeconds = retryAfterSeconds;
  }

  get code(): string {
    return this.error.code;
  }

  get retryable(): boolean {
    return this.error.retryable;
  }
}

const NETWORK_ERROR: ApiError = {
  code: 'NETWORK_ERROR',
  message: '无法连接后端服务，请检查网络后重试。',
  retryable: true,
};

const UNAUTHORIZED_ERROR: ApiError = {
  code: 'UNAUTHORIZED',
  message: '登录状态已失效，请重新登录。',
  retryable: false,
};

const FORBIDDEN_ERROR: ApiError = {
  code: 'FORBIDDEN',
  message: '家庭成员无权访问该功能。',
  retryable: false,
};

let transport: Transport = taroTransport;

/** 测试注入 mock 传输。 */
export function setTransport(next: Transport) {
  transport = next;
}

/** 401 后回到登录页（ERR-01：只清理令牌，不清本机草稿）。 */
function handleUnauthorized() {
  clearToken();
  void Taro.reLaunch({ url: '/pages/entry/index' });
}

function parseErrorBody(data: unknown, status: number): ApiError {
  if (data && typeof data === 'object' && 'code' in data && 'message' in data) {
    const raw = data as { code: unknown; message: unknown; retryable?: unknown };
    if (typeof raw.code === 'string' && typeof raw.message === 'string') {
      return {
        code: raw.code,
        message: raw.message,
        retryable: typeof raw.retryable === 'boolean' ? raw.retryable : status >= 500,
      };
    }
  }
  return {
    code: status === 0 ? NETWORK_ERROR.code : 'INTERNAL_ERROR',
    message: status === 0 ? NETWORK_ERROR.message : '请求失败，请稍后重试。',
    retryable: status === 0 || status >= 500,
  };
}

async function request<T>(method: TransportRequest['method'], path: string, body?: unknown): Promise<T> {
  const token = getToken();
  let response;
  try {
    response = await transport({
      method,
      path,
      body,
      header: token !== null ? { familyos_token: token } : undefined,
    });
  } catch {
    throw new ApiException(NETWORK_ERROR, 0);
  }

  if (response.status === 0) {
    throw new ApiException(NETWORK_ERROR, 0);
  }

  if (response.status >= 200 && response.status < 300) {
    return (response.data === '' || response.data === null ? undefined : response.data) as T;
  }

  const error = parseErrorBody(response.data, response.status);
  if (response.status === 401 || error.code === 'UNAUTHORIZED') {
    handleUnauthorized();
    throw new ApiException(UNAUTHORIZED_ERROR, 401);
  }
  if (response.status === 403) {
    throw new ApiException(error.code === 'FORBIDDEN' ? error : FORBIDDEN_ERROR, 403);
  }
  throw new ApiException(error, response.status, retryAfterSecondsFrom(response.header));
}

export const api = {
  get: <T>(path: string) => request<T>('GET', path),
  post: <T>(path: string, body?: unknown) => request<T>('POST', path, body ?? {}),
  put: <T>(path: string, body: unknown) => request<T>('PUT', path, body),
  patch: <T>(path: string, body: unknown) => request<T>('PATCH', path, body),
  del: <T>(path: string) => request<T>('DELETE', path),
};
