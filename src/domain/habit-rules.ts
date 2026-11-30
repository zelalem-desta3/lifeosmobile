/** Calendar-safe habit journey helpers. Day 1 is the local calendar day the habit starts. */
export type HabitJourneyDays = 21 | 42 | 63;
export const FIVE_SECOND_START_COUNTDOWN_SECONDS = 5;
export const FIVE_MINUTE_ACTION_SECONDS = 5 * 60;

export function habitJourneyDay(startedAt: string | undefined, now = new Date()): number {
  if (!startedAt) return 1;
  const start = new Date(startedAt);
  if (Number.isNaN(start.getTime())) return 1;
  const startDay = Date.UTC(start.getFullYear(), start.getMonth(), start.getDate());
  const currentDay = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  return Math.max(1, Math.floor((currentDay - startDay) / 86_400_000) + 1);
}

export function habitJourneyProgress(startedAt: string | undefined, journeyDays: HabitJourneyDays = 21, now = new Date()) {
  const day = habitJourneyDay(startedAt, now);
  return { day: Math.min(day, journeyDays), elapsedDays: day, journeyDays, percent: Math.min(100, Math.round((day / journeyDays) * 100)), complete: day >= journeyDays };
}

export function isValidHabitTitle(value: string): boolean {
  return value.trim().length >= 2 && value.trim().length <= 120;
}

export type HabitMeasurementMethod = "checkbox" | "count" | "minutes";

/** Resolve a daily log without assuming the planned target was achieved. */
export function resolveHabitEntryValue(method: HabitMeasurementMethod, rawValue: string, fiveMinuteAction = false): number | null {
  if (method === "checkbox") return 1;
  if (method === "minutes" && fiveMinuteAction) return 5;
  const value = Number(rawValue);
  return Number.isFinite(value) && value > 0 ? value : null;
}
