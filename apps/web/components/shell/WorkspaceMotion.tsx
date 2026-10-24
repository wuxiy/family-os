'use client';

import { usePathname } from 'next/navigation';
import { useEffect } from 'react';

/** Content remains visible without JavaScript and when reduced motion is requested. */
export function WorkspaceMotion() {
  const pathname = usePathname();

  useEffect(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const root = document.getElementById('main-content');
    if (!root || !('IntersectionObserver' in window)) return;
    const observer = new IntersectionObserver((entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        entry.target.setAttribute('data-reveal', 'visible');
        observer.unobserve(entry.target);
      }
    }, { threshold: 0 });
    function observeSections() {
      root!.querySelectorAll<HTMLElement>('.surface-frame, .panel, .child-topic-panel, .child-record-panel').forEach((section) => {
        if (section.dataset.reveal || section.closest('[data-reveal]')) return;
        section.dataset.reveal = 'pending';
        observer.observe(section);
      });
    }
    observeSections();
    const mutations = new MutationObserver(observeSections);
    mutations.observe(root, { childList: true, subtree: true });
    return () => {
      observer.disconnect();
      mutations.disconnect();
      root.querySelectorAll('[data-reveal="pending"]').forEach((section) => section.removeAttribute('data-reveal'));
    };
  }, [pathname]);

  return null;
}
