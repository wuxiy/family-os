export function todayIso() {
  return localDateIso(new Date());
}

export function daysAgoIso(days: number) {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return localDateIso(date);
}

export function dateParamOrToday(search: string) {
  const today = todayIso();
  const requestedDate = new URLSearchParams(search).get('date');
  return isValidDateParam(requestedDate, today) ? requestedDate : today;
}

function localDateIso(date: Date) {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
}

function isValidDateParam(value: string | null, maxDate: string): value is string {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value) || value > maxDate) {
    return false;
  }
  const date = new Date(`${value}T00:00:00`);
  return !Number.isNaN(date.getTime()) && localDateIso(date) === value;
}
