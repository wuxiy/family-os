import { BookOpenCheck, ClipboardList, Home, PenLine, Settings, Sparkles } from 'lucide-react';

export const navItems = [
  { href: '/', label: '今日家庭', short: '今日', icon: Home },
  { href: '/tasks', label: '任务', short: '任务', icon: ClipboardList },
  { href: '/journal', label: '记录今天', short: '记录', icon: PenLine },
  { href: '/summary', label: 'AI 总结', short: '总结', icon: Sparkles },
  { href: '/memory', label: '记忆候选', short: '记忆', icon: BookOpenCheck },
  { href: '/settings', label: '设置', short: '设置', icon: Settings },
] as const;
