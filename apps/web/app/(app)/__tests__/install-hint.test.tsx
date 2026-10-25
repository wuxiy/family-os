// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { InstallHint } from '@/components/shell/InstallHint';
import { dismissInstallHint, installHintDismissed, resetInstallHint } from '@/lib/pwa-install';

function dispatchInstallPrompt() {
  const event = new Event('beforeinstallprompt') as Event & {
    prompt: () => Promise<void>;
    userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
  };
  event.prompt = vi.fn().mockResolvedValue(undefined);
  event.userChoice = Promise.resolve({ outcome: 'accepted' });
  window.dispatchEvent(event);
  return event;
}

beforeEach(() => {
  window.localStorage.clear();
  window.matchMedia = vi.fn().mockReturnValue({ matches: false, addEventListener: vi.fn(), removeEventListener: vi.fn() });
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('pwa-install storage', () => {
  it('默认未忽略，忽略后可读取，重置后恢复', () => {
    expect(installHintDismissed()).toBe(false);
    dismissInstallHint();
    expect(installHintDismissed()).toBe(true);
    resetInstallHint();
    expect(installHintDismissed()).toBe(false);
  });
});

describe('InstallHint', () => {
  it('未收到安装事件且非 iOS 时不显示', () => {
    const { container } = render(<InstallHint />);
    expect(container.querySelector('.install-hint')).toBeNull();
  });

  it('beforeinstallprompt 后显示，点击安装调用 prompt 并写入忽略', async () => {
    render(<InstallHint />);
    const event = dispatchInstallPrompt();
    await waitFor(() => expect(screen.getByRole('button', { name: '安装' })).toBeTruthy());

    fireEvent.click(screen.getByRole('button', { name: '安装' }));
    await waitFor(() => expect(event.prompt).toHaveBeenCalledTimes(1));
    expect(installHintDismissed()).toBe(true);
    expect(screen.queryByRole('button', { name: '安装' })).toBeNull();
  });

  it('点击忽略写入存储并不再显示', async () => {
    render(<InstallHint />);
    dispatchInstallPrompt();
    await waitFor(() => expect(screen.getByRole('button', { name: '忽略安装引导' })).toBeTruthy());

    fireEvent.click(screen.getByRole('button', { name: '忽略安装引导' }));

    expect(installHintDismissed()).toBe(true);
    expect(screen.queryByRole('button', { name: '忽略安装引导' })).toBeNull();
  });

  it('已忽略时即使收到事件也不显示', () => {
    dismissInstallHint();
    const { container } = render(<InstallHint />);
    dispatchInstallPrompt();
    expect(container.querySelector('.install-hint')).toBeNull();
  });

  it('iOS 无事件时显示手动指引并可展开', async () => {
    vi.spyOn(navigator, 'userAgent', 'get').mockReturnValue(
      'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Safari/604.1',
    );
    render(<InstallHint />);

    await waitFor(() => expect(screen.getByRole('button', { name: '怎么安装' })).toBeTruthy());
    fireEvent.click(screen.getByRole('button', { name: '怎么安装' }));

    expect(screen.getByText(/添加到主屏幕/)).toBeTruthy();
  });
});
