// Date helpers that work in the user's LOCAL calendar.
// `date.toISOString()` is UTC, which returns "yesterday" for users east of UTC
// (e.g. India before 05:30), so we never use it for calendar dates.

const pad = (n) => String(n).padStart(2, "0");

/** Date -> "YYYY-MM-DD" in local time. */
export function toISODate(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** "YYYY-MM-DD" -> Date at local midnight (avoids the UTC parsing of `new Date("YYYY-MM-DD")`). */
export function parseISODate(iso) {
  const [y, m, d] = iso.split("-").map(Number);
  return new Date(y, m - 1, d);
}

export function todayISO() {
  return toISODate(new Date());
}

/** Adds months, clamping to the last day of the target month (Jan 31 + 1 month = Feb 28/29, not Mar 3). */
export function addMonthsTo(date, months) {
  const result = new Date(date.getFullYear(), date.getMonth(), 1);
  result.setMonth(result.getMonth() + months);
  const lastDay = new Date(result.getFullYear(), result.getMonth() + 1, 0).getDate();
  result.setDate(Math.min(date.getDate(), lastDay));
  return result;
}

/** ISO date `months` from today. */
export function addMonthsFromTodayISO(months) {
  return toISODate(addMonthsTo(new Date(), months));
}

/** Renewal expiry: extends from the current expiry if it is still in the future, otherwise from today. */
export function nextExpiryISO(currentExpiryISO, months) {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const existing = currentExpiryISO ? parseISODate(currentExpiryISO) : today;
  const base = existing > today ? existing : today;
  return toISODate(addMonthsTo(base, months));
}
