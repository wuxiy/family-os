/** 日期工具：从 apps/web/lib/date.ts 移植（客户端本地时区）。 */
export function todayIso() {
  return localDateIso(new Date());
}

export function localDateIso(date: Date) {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
}

/** "今天 N 条记录 · 8 月 22 日 星期六" 等页面文案用的中文日期。 */
export function formatChineseDate(iso: string): string {
  const [year, month, day] = iso.split('-').map(Number);
  if (!year || !month || !day) {
    return iso;
  }
  const weekday = ['日', '一', '二', '三', '四', '五', '六'][new Date(`${iso}T00:00:00`).getDay()];
  return `${month} 月 ${day} 日 · 星期${weekday}`;
}

/** 今日页问候语（设计 02「晚上好，爸爸」）：按时段选择称呼前缀。 */
export function daypartGreeting(now = new Date()): string {
  const hour = now.getHours();
  if (hour < 12) {
    return '早上好';
  }
  if (hour < 18) {
    return '下午好';
  }
  return '晚上好';
}

/** 时刻标签：ISO 时间字符串 → HH:mm；解析失败返回空串。 */
export function timeLabel(isoDateTime: string | null | undefined): string {
  if (!isoDateTime) {
    return '';
  }
  const date = new Date(isoDateTime);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  const hours = String(date.getHours()).padStart(2, '0');
  const minutes = String(date.getMinutes()).padStart(2, '0');
  return `${hours}:${minutes}`;
}

/** 分组标题：今天/昨天/更早用日期。 */
export function dayGroupLabel(iso: string, today = todayIso()): string {
  if (iso === today) {
    return '今天';
  }
  const yesterday = addDaysIso(today, -1);
  if (iso === yesterday) {
    return '昨天';
  }
  return iso;
}

export function addDaysIso(iso: string, days: number): string {
  const date = new Date(`${iso}T00:00:00`);
  date.setDate(date.getDate() + days);
  return localDateIso(date);
}
