import Taro from '@tarojs/taro';

const TOKEN_KEY = 'familyos_token';

export interface TokenStorage {
  get(): string | null;
  set(token: string): void;
  clear(): void;
}

/** Taro Storage 实现（微信与 H5 通用）。 */
export const taroTokenStorage: TokenStorage = {
  get() {
    try {
      const value = Taro.getStorageSync(TOKEN_KEY);
      return typeof value === 'string' && value !== '' ? value : null;
    } catch {
      return null;
    }
  },
  set(token: string) {
    Taro.setStorageSync(TOKEN_KEY, token);
  },
  clear() {
    try {
      Taro.removeStorageSync(TOKEN_KEY);
    } catch {
      // 清理失败不阻断登出流程。
    }
  },
};

let storage: TokenStorage = taroTokenStorage;

/** 测试注入内存实现。 */
export function setTokenStorage(next: TokenStorage) {
  storage = next;
}

export function getToken(): string | null {
  return storage.get();
}

export function saveToken(token: string) {
  storage.set(token);
}

export function clearToken() {
  storage.clear();
}
