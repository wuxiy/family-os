const DISMISS_KEY = 'familyos:pwa-install-hint:v1';

export function installHintDismissed(): boolean {
  if (typeof window === 'undefined') {
    return true;
  }
  try {
    return window.localStorage.getItem(DISMISS_KEY) === 'dismissed';
  } catch {
    return true;
  }
}

export function dismissInstallHint(): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.localStorage.setItem(DISMISS_KEY, 'dismissed');
  } catch {
    // 存储不可用时忽略；提示条最多再次出现，不影响功能。
  }
}

export function resetInstallHint(): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.localStorage.removeItem(DISMISS_KEY);
  } catch {
    // 同上。
  }
}

export function isStandaloneDisplay(): boolean {
  if (typeof window === 'undefined') {
    return false;
  }
  const nav = navigator as Navigator & { standalone?: boolean };
  if (nav.standalone === true) {
    return true;
  }
  return typeof window.matchMedia === 'function'
    && window.matchMedia('(display-mode: standalone)').matches;
}

/** iOS Safari 不支持 beforeinstallprompt，只能走手动指引。 */
export function isIosSafariLike(): boolean {
  if (typeof window === 'undefined') {
    return false;
  }
  return /iphone|ipad|ipod/i.test(navigator.userAgent);
}
