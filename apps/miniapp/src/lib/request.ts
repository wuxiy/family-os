import Taro from '@tarojs/taro';
import type { Transport, TransportRequest, TransportResponse } from './transport';

/**
 * API 网关按环境配置（CEND-AUD-008）：发布包通过 TARO_APP_API_BASE 注入
 * HTTPS 正式域名（微信后台需同步配置 request 合法域名）；未注入时回落
 * 本机地址，仅供开发者工具本地调试。
 */
const CONFIGURED_BASE = process.env.TARO_APP_API_BASE ?? '';

export const API_BASE =
  process.env.TARO_ENV === 'h5'
    ? '/api/v1'
    : CONFIGURED_BASE !== ''
      ? CONFIGURED_BASE
      : 'http://localhost:8080/api/v1';

const HEADER_RETRY_AFTER_KEYS = ['Retry-After', 'retry-after'];

function pickHeader(header: Record<string, string> | undefined, keys: string[]): string | undefined {
  if (!header) {
    return undefined;
  }
  for (const key of Object.keys(header)) {
    if (keys.some((candidate) => candidate.toLowerCase() === key.toLowerCase())) {
      const value = header[key];
      if (typeof value === 'string' && value !== '') {
        return value;
      }
    }
  }
  return undefined;
}

/** 解析 Taro.request 的 header（可能是 Record 或数组形式）。 */
function normalizeHeader(raw: unknown): Record<string, string> {
  if (!raw) {
    return {};
  }
  if (Array.isArray(raw)) {
    const result: Record<string, string> = {};
    for (const item of raw as Array<{ key?: string; value?: string }>) {
      if (item && typeof item.key === 'string') {
        result[item.key] = String(item.value ?? '');
      }
    }
    return result;
  }
  const result: Record<string, string> = {};
  for (const [key, value] of Object.entries(raw as Record<string, unknown>)) {
    result[key] = Array.isArray(value) ? value.join(', ') : String(value ?? '');
  }
  return result;
}

export function retryAfterSecondsFrom(header: Record<string, string>): number | null {
  const raw = pickHeader(header, HEADER_RETRY_AFTER_KEYS);
  if (raw === undefined) {
    return null;
  }
  const parsed = Number.parseInt(raw, 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
}

/** 默认传输实现：包装 Taro.request；网络异常归一化为 status=0 的失败。 */
export const taroTransport: Transport = async (request: TransportRequest): Promise<TransportResponse> => {
  const response = await Taro.request({
    url: `${API_BASE}${request.path}`,
    method: request.method,
    data: request.body,
    header: {
      ...(request.body !== undefined ? { 'Content-Type': 'application/json' } : {}),
      ...request.header,
    },
    timeout: 30_000,
  }).catch(() => ({ statusCode: 0, data: null, header: {} }) as never);

  return {
    status: response.statusCode,
    data: response.data,
    header: normalizeHeader(response.header),
  } as TransportResponse;
};
