import { BookOpenCheck, CalendarRange, ClipboardList, History, Home, PenLine, Settings, Sparkles, Sprout } from 'lucide-react';

export const navItems = [
  { href: '/', label: '今日家庭', short: '今日', icon: Home },
  { href: '/tasks', label: '家庭计划', short: '计划', icon: ClipboardList },
  { href: '/child', label: '小小少年', short: '少年', icon: Sprout },
  { href: '/journal', label: '记录今天', short: '记录', icon: PenLine },
  { href: '/summary', label: 'AI 总结', short: '总结', icon: Sparkles },
  { href: '/report', label: '家庭周报', short: '周报', icon: CalendarRange },
  { href: '/timeline', label: '家庭时间线', short: '时间线', icon: History },
  { href: '/memory', label: '记忆候选', short: '记忆', icon: BookOpenCheck },
  { href: '/settings', label: '设置', short: '设置', icon: Settings },
] as const;
