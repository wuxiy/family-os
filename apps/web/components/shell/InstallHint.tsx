'use client';

import { Download, Share, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import {
  dismissInstallHint,
  installHintDismissed,
  isIosSafariLike,
  isStandaloneDisplay,
} from '@/lib/pwa-install';

interface InstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

// 一次性、可忽略的 PWA 安装引导：支持 beforeinstallprompt 的浏览器
// 直接唤起安装；iOS Safari 给出手动指引。忽略后不再出现，可在设置
// 页重置。已安装（standalone）时永不显示。
export function InstallHint() {
  const [promptEvent, setPromptEvent] = useState<InstallPromptEvent | null>(null);
  const [showIosGuide, setShowIosGuide] = useState(false);
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    if (installHintDismissed() || isStandaloneDisplay()) {
      return;
    }
    // 已在库上渲染完成后再显示，避免 SSR/hydration 差异。
    setVisible(true);
    function handlePrompt(event: Event) {
      event.preventDefault();
      setPromptEvent(event as InstallPromptEvent);
    }
    window.addEventListener('beforeinstallprompt', handlePrompt);
    return () => window.removeEventListener('beforeinstallprompt', handlePrompt);
  }, []);

  if (!visible) {
    return null;
  }
  // 非 iOS 场景必须等到浏览器抛出 beforeinstallprompt 才有安装入口。
  const iosHint = !promptEvent && isIosSafariLike();
  if (!promptEvent && !iosHint) {
    return null;
  }

  function dismiss() {
    dismissInstallHint();
    setVisible(false);
  }

  async function install() {
    if (promptEvent) {
      await promptEvent.prompt();
      await promptEvent.userChoice;
    }
    dismiss();
  }

  return (
    <aside className="install-hint" role="status" aria-label="安装引导">
      <div className="install-hint-main">
        <p>
          把 <strong>FamilyOS</strong> 安装到主屏幕，像原生应用一样打开。
        </p>
        {iosHint ? (
          showIosGuide ? (
            <small className="install-hint-guide">
              点浏览器底部 <Share size={12} aria-hidden="true" /> 分享按钮，选择「添加到主屏幕」。
            </small>
          ) : null
        ) : null}
      </div>
      <div className="button-row">
        {iosHint ? (
          <button className="button button-soft" type="button" onClick={() => setShowIosGuide((value) => !value)}>
            {showIosGuide ? '收起指引' : '怎么安装'}
          </button>
        ) : (
          <button className="button button-soft" type="button" onClick={install}>
            <Download size={15} />
            安装
          </button>
        )}
        <button className="button button-secondary icon-button" type="button" aria-label="忽略安装引导" onClick={dismiss}>
          <X size={15} />
        </button>
      </div>
    </aside>
  );
}
