export function todayIso() {
  return localDateIso(new Date());
}

/**
 * "Today" in the configured family timezone. Falls back to the browser
 * timezone when the zone is missing or invalid, so travel devices stay
 * aligned with the server's family-timezone boundaries.
 */
export function todayIsoInZone(timeZone: string | null | undefined) {
  if (!timeZone) {
    return todayIso();
  }
  try {
    // en-CA formats as YYYY-MM-DD.
    return new Intl.DateTimeFormat('en-CA', { timeZone }).format(new Date());
  } catch {
    return todayIso();
  }
}

/**
 * Human age label from an ISO birth date: "8 个月" under one year,
 * "2 岁 3 个月" after. Returns '' when birthDate is missing/invalid.
 */
export function formatAge(birthDate: string | null | undefined, reference = todayIso()) {
  if (!birthDate || !/^\d{4}-\d{2}-\d{2}$/.test(birthDate)) {
    return '';
  }
  const [by, bm, bd] = birthDate.split('-').map(Number);
  const [ry, rm, rd] = reference.split('-').map(Number);
  let months = (ry - by) * 12 + (rm - bm);
  if (rd < bd) {
    months -= 1;
  }
  if (months < 0) {
    return '';
  }
  if (months < 12) {
    return `${months} 个月`;
  }
  const years = Math.floor(months / 12);
  const rest = months % 12;
  return rest === 0 ? `${years} 岁` : `${years} 岁 ${rest} 个月`;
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
