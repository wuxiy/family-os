/**
 * 传输层抽象：api-client 只依赖该接口，测试注入内存实现（ARC/ADP-08）。
 * 默认实现包装 Taro.request，微信与 H5 共用。
 */
export interface TransportResponse {
  status: number;
  data: unknown;
  header: Record<string, string>;
}

export interface TransportRequest {
  method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  path: string;
  body?: unknown;
  header?: Record<string, string>;
}

export type Transport = (request: TransportRequest) => Promise<TransportResponse>;
