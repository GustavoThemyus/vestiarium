import { localeOf, translate, type Lang } from "./i18n";

/** Schedule dates travel as "yyyy-MM-dd" (the server uses the São Paulo time zone). */
export function toIso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${d.getFullYear()}-${m}-${day}`;
}

export function fromIso(iso: string): Date {
  return new Date(`${iso}T00:00:00`);
}

export function todayIso(): string {
  return toIso(new Date());
}

export function plusDaysIso(n: number): string {
  const d = new Date();
  d.setDate(d.getDate() + n);
  return toIso(d);
}

export function tomorrowIso(): string {
  return plusDaysIso(1);
}

/** The schedule goes up to 30 days ahead (today + 29). */
export const LAST_SCHEDULE_DAY = 29;

export function dayLabel(iso: string, lang: Lang): { main: string; secondary: string } {
  const d = fromIso(iso);
  const day = d.toLocaleDateString(localeOf(lang), { day: "2-digit", month: "short" }).replace(".", "");
  const week = d.toLocaleDateString(localeOf(lang), { weekday: "long" }).replace("-feira", "");
  if (iso === todayIso()) return { main: translate(lang, "Hoje"), secondary: day };
  if (iso === tomorrowIso()) return { main: translate(lang, "Amanhã"), secondary: day };
  return { main: week.charAt(0).toUpperCase() + week.slice(1), secondary: day };
}
