'use client';

import { usePathname } from 'next/navigation';
import { useEffect } from 'react';

/** Content remains visible without JavaScript and when reduced motion is requested. */
export function WorkspaceMotion() {
  const pathname = usePathname();

  useEffect(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    let observer: IntersectionObserver | undefined;
    let mutations: MutationObserver | undefined;
    const animations = new Map<HTMLElement, Animation>();
    const frame = requestAnimationFrame(() => {
      const root = document.getElementById('main-content');
      if (!root || !('IntersectionObserver' in window)) return;
      const selector = '.surface-frame, .panel, .child-topic-panel, .child-record-panel';
      observer = new IntersectionObserver((entries) => {
        for (const entry of entries) {
          if (!entry.isIntersecting) continue;
          const section = entry.target as HTMLElement;
          observer?.unobserve(section);
          const animation = section.animate(
            [
              { opacity: 0, transform: 'translateY(18px)' },
              { opacity: 1, transform: 'translateY(0)' },
            ],
            {
              duration: 700,
              easing: 'cubic-bezier(0.32, 0.72, 0, 1)',
            },
          );
          animations.set(section, animation);
        }
      }, { threshold: 0 });
      function observeSections() {
        root!.querySelectorAll<HTMLElement>(selector).forEach((section) => {
          if (animations.has(section) || section.parentElement?.closest(selector)) return;
          observer!.observe(section);
        });
      }
      observeSections();
      mutations = new MutationObserver(observeSections);
      mutations.observe(root, { childList: true, subtree: true });
    });
    return () => {
      cancelAnimationFrame(frame);
      observer?.disconnect();
      mutations?.disconnect();
      animations.forEach((animation) => animation.cancel());
    };
  }, [pathname]);

  return null;
}
