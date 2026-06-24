export function todayIso() {
  return new Date().toLocaleDateString('en-CA');
}

export function daysAgoIso(days: number) {
  const date = new Date();
  date.setDate(date.getDate() - days);
  return date.toLocaleDateString('en-CA');
}
