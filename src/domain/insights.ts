import { dateKey } from "./logic";
import type { Checkin, Evidence, Goal, Habit, HabitLog, Task } from "./types";

/**
 * Pure, offline insight maths. Everything takes `now` so results are deterministic and testable.
 * Progress is always a fraction 0..1 so outcome-based and task-based goals share one chart.
 */
const DAY = 86_400_000;
const clamp01 = (n: number) => Math.min(1, Math.max(0, n));
const pad = (n: number) => String(n).padStart(2, "0");
/** Whole-day number for a YYYY-MM-DD key, immune to daylight-saving shifts. */
const dayNumber = (key: string) => { const [y, m, d] = key.split("-").map(Number); return Math.round(Date.UTC(y, m - 1, d) / DAY); };
const keyFromDayNumber = (n: number) => { const d = new Date(n * DAY); return `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}-${pad(d.getUTCDate())}`; };
/** Monday-based weekday index: Mon 0 … Sun 6. */
const weekdayOfKey = (key: string) => (new Date(dayNumber(key) * DAY).getUTCDay() + 6) % 7;
export const WEEKDAY_NAMES = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"] as const;

// ---------------------------------------------------------------- goal burn-up

export type Point = { t: number; v: number };
export type PaceStatus = "ahead" | "on_track" | "behind" | "done" | "no_data";
export type BurnUp = {
  mode: "outcome" | "tasks" | "none";
  start: number; end: number | null;
  planned: Point[]; actual: Point[];
  expectedNow: number; actualNow: number; deltaPct: number;
  status: PaceStatus; label: string; reason?: string;
  unit?: string; baseline?: number; target?: number; current?: number;
};

const AHEAD_BEHIND_POINTS = 10;

export function goalBurnUp(goal: Goal, evidence: Evidence[], tasks: Task[], now: number): BurnUp {
  const start = goal.createdAt;
  const parsedEnd = goal.targetDate ? Date.parse(goal.targetDate) : NaN;
  const end = Number.isNaN(parsedEnd) ? null : parsedEnd;
  const planned: Point[] = end !== null ? [{ t: start, v: 0 }, { t: Math.max(end, start + 1), v: 1 }] : [];
  const expectedNow = end === null ? 0 : end <= start ? 1 : clamp01((now - start) / (end - start));
  const base = { start, end, planned, expectedNow };

  let mode: BurnUp["mode"] = "none";
  let actual: Point[] = [];
  let extra: Partial<BurnUp> = {};

  const target = goal.outcome?.targetValue;
  if (typeof target === "number") {
    mode = "outcome";
    const points = evidence.filter((e) => e.goalId === goal.id && typeof e.value === "number").sort((a, b) => a.createdAt - b.createdAt);
    // With two or more readings the first one is the starting point, which makes "reduce X" goals work.
    const baseline = points.length >= 2 ? (points[0].value as number) : 0;
    const frac = (v: number) => (target === baseline ? (v === target ? 1 : 0) : clamp01((v - baseline) / (target - baseline)));
    actual = [{ t: start, v: 0 }, ...points.map((p) => ({ t: Math.max(p.createdAt, start), v: frac(p.value as number) }))];
    const current = points.length ? (points[points.length - 1].value as number) : goal.outcome?.currentValue;
    extra = { unit: goal.outcome?.unit, baseline, target, current };
  } else {
    const own = tasks.filter((t) => t.goalId === goal.id && t.status !== "cancelled");
    if (own.length > 0) {
      mode = "tasks";
      const done = own.filter((t) => t.status === "completed" && typeof t.completedAt === "number").sort((a, b) => (a.completedAt as number) - (b.completedAt as number));
      actual = [{ t: start, v: 0 }, ...done.map((t, i) => ({ t: Math.max(t.completedAt as number, start), v: (i + 1) / own.length }))];
    }
  }
  if (actual.length) actual = [...actual, { t: Math.max(now, actual[actual.length - 1].t), v: actual[actual.length - 1].v }];

  const actualNow = actual.length ? actual[actual.length - 1].v : 0;
  const deltaPct = Math.round((actualNow - expectedNow) * 100);

  if (goal.status === "completed" || actualNow >= 1) return { ...base, mode, actual, actualNow: 1, deltaPct: 0, status: "done", label: "Goal reached", ...extra };
  if (mode === "none") return { ...base, mode, actual, actualNow, deltaPct: 0, status: "no_data", label: "No measurable progress yet", reason: "Add a target value with measurements, or add tasks to this goal.", ...extra };
  if (end === null) return { ...base, mode, actual, actualNow, deltaPct: 0, status: "no_data", label: "Add a target date to see pace", reason: "Pace compares your progress with the straight line to the target date.", ...extra };
  if (deltaPct >= AHEAD_BEHIND_POINTS) return { ...base, mode, actual, actualNow, deltaPct, status: "ahead", label: `Ahead by ${deltaPct} points`, ...extra };
  if (deltaPct <= -AHEAD_BEHIND_POINTS) return { ...base, mode, actual, actualNow, deltaPct, status: "behind", label: `Behind by ${-deltaPct} points`, ...extra };
  return { ...base, mode, actual, actualNow, deltaPct, status: "on_track", label: "On track", ...extra };
}

// ---------------------------------------------------------------- forecast

export type Forecast = { risk: "on_track" | "at_risk" | "off_track" | "unknown" | "done"; projectedAt: number | null; daysLate: number | null; message: string };

/** Straight-line projection from the pace achieved so far. Needs at least two days of history. */
export function forecastGoal(burn: BurnUp, now: number): Forecast {
  if (burn.status === "done") return { risk: "done", projectedAt: null, daysLate: null, message: "Goal reached." };
  const elapsedDays = (now - burn.start) / DAY;
  if (burn.mode === "none" || burn.end === null || elapsedDays < 2 || burn.actualNow <= 0) {
    return { risk: "unknown", projectedAt: null, daysLate: null, message: "Not enough progress yet to forecast. Log a measurement or finish a task." };
  }
  const perDay = burn.actualNow / elapsedDays;
  const projectedAt = now + ((1 - burn.actualNow) / perDay) * DAY;
  const daysLate = Math.round((projectedAt - burn.end) / DAY);
  const when = dateKey(new Date(projectedAt));
  if (daysLate <= 0) return { risk: "on_track", projectedAt, daysLate, message: `At this pace you finish around ${when}, on time.` };
  const plannedSpan = Math.max(DAY, burn.end - burn.start);
  const risk = (projectedAt - burn.end) / plannedSpan <= 0.25 ? "at_risk" : "off_track";
  return { risk, projectedAt, daysLate, message: `At this pace you finish around ${when}, ${daysLate} day${daysLate === 1 ? "" : "s"} after your target date.` };
}

// ---------------------------------------------------------------- habits

export type HeatCell = { key: string; count: number; level: 0 | 1 | 2 | 3 | 4; future: boolean };

/** GitHub-style grid: one column per week (Mon–Sun rows), oldest week first, ending with the current week. */
export function habitHeatmap(logs: HabitLog[], habitCount: number, weeks: number, now: Date): HeatCell[][] {
  const perDay = new Map<string, Set<string>>();
  for (const l of logs) { const s = perDay.get(l.dateKey) ?? new Set<string>(); s.add(l.habitId); perDay.set(l.dateKey, s); }
  const today = dayNumber(dateKey(now));
  const monday = today - weekdayOfKey(dateKey(now));
  const denominator = Math.max(1, habitCount);
  const grid: HeatCell[][] = [];
  for (let w = weeks - 1; w >= 0; w--) {
    const column: HeatCell[] = [];
    for (let d = 0; d < 7; d++) {
      const n = monday - w * 7 + d; const key = keyFromDayNumber(n);
      const count = perDay.get(key)?.size ?? 0;
      const ratio = Math.min(1, count / denominator);
      const level = (count === 0 ? 0 : ratio <= 0.25 ? 1 : ratio <= 0.5 ? 2 : ratio <= 0.75 ? 3 : 4) as HeatCell["level"];
      column.push({ key, count, level, future: n > today });
    }
    grid.push(column);
  }
  return grid;
}

/** Current streak counts today if logged, otherwise yesterday, so an unfinished day does not zero it. */
export function habitStreaks(logs: HabitLog[], now: Date, habitId?: string): { current: number; longest: number } {
  const days = [...new Set(logs.filter((l) => !habitId || l.habitId === habitId).map((l) => dayNumber(l.dateKey)))].sort((a, b) => a - b);
  if (!days.length) return { current: 0, longest: 0 };
  let longest = 1, run = 1;
  for (let i = 1; i < days.length; i++) { run = days[i] === days[i - 1] + 1 ? run + 1 : 1; longest = Math.max(longest, run); }
  const set = new Set(days); const today = dayNumber(dateKey(now));
  let cursor = set.has(today) ? today : today - 1; let current = 0;
  while (set.has(cursor)) { current++; cursor--; }
  return { current, longest };
}

/** Check-ins per weekday over the last N weeks. `best` is null until something is logged. */
export function bestWeekdays(logs: HabitLog[], now: Date, weeks = 12): { counts: number[]; best: number | null } {
  const from = dayNumber(dateKey(now)) - weeks * 7 + 1; const to = dayNumber(dateKey(now));
  const counts = [0, 0, 0, 0, 0, 0, 0];
  for (const l of logs) { const n = dayNumber(l.dateKey); if (n >= from && n <= to) counts[weekdayOfKey(l.dateKey)]++; }
  const max = Math.max(...counts);
  return { counts, best: max === 0 ? null : counts.indexOf(max) };
}

// ---------------------------------------------------------------- weekly trend

export type WeekStat = { weekStart: string; tasksCompleted: number; habitCheckins: number; goalCheckins: number };

/** Mon–Sun buckets, oldest first, ending with the current week. */
export function weeklyTrend(input: { tasks: Task[]; habitLogs: HabitLog[]; checkins: Checkin[] }, weeks: number, now: Date): WeekStat[] {
  const monday = dayNumber(dateKey(now)) - weekdayOfKey(dateKey(now));
  const buckets: WeekStat[] = Array.from({ length: weeks }, (_, i) => ({ weekStart: keyFromDayNumber(monday - (weeks - 1 - i) * 7), tasksCompleted: 0, habitCheckins: 0, goalCheckins: 0 }));
  const index = (n: number) => { const i = weeks - 1 - Math.floor((monday + 6 - n) / 7); return i >= 0 && i < weeks && n <= monday + 6 ? i : -1; };
  for (const t of input.tasks) if (t.status === "completed" && typeof t.completedAt === "number") { const i = index(dayNumber(dateKey(new Date(t.completedAt)))); if (i >= 0) buckets[i].tasksCompleted++; }
  for (const l of input.habitLogs) { const i = index(dayNumber(l.dateKey)); if (i >= 0) buckets[i].habitCheckins++; }
  for (const c of input.checkins) { const i = index(dayNumber(c.dateKey)); if (i >= 0) buckets[i].goalCheckins++; }
  return buckets;
}

// ---------------------------------------------------------------- weekly digest

export type DigestAction = { text: string; goalId?: string; taskId?: string; habitId?: string };
export type Digest = {
  headline: string;
  stats: { tasksDone: number; tasksDonePrev: number; habitCheckins: number; habitCheckinsPrev: number; consistencyPct: number };
  wins: string[]; risks: string[]; stalledGoals: Array<{ goalId: string; title: string; idleDays: number | null }>; actions: DigestAction[];
};
type DigestInput = { goals: Goal[]; tasks: Task[]; evidence: Evidence[]; checkins: Checkin[]; habits: Habit[]; habitLogs: HabitLog[] };

/** A rule-based review of the last seven days. Deterministic, offline, and never invents numbers. */
export function weeklyDigest(input: DigestInput, now: Date): Digest {
  const nowMs = now.getTime(); const today = dayNumber(dateKey(now));
  const inWindow = (n: number, from: number, to: number) => n >= from && n <= to;
  const tasksIn = (from: number, to: number) => input.tasks.filter((t) => t.status === "completed" && typeof t.completedAt === "number" && inWindow(dayNumber(dateKey(new Date(t.completedAt as number))), from, to)).length;
  const logsIn = (from: number, to: number) => input.habitLogs.filter((l) => inWindow(dayNumber(l.dateKey), from, to)).length;
  const tasksDone = tasksIn(today - 6, today), tasksDonePrev = tasksIn(today - 13, today - 7);
  const habitCheckins = logsIn(today - 6, today), habitCheckinsPrev = logsIn(today - 13, today - 7);
  const activeHabits = input.habits.filter((h) => h.active !== false);
  const consistencyPct = activeHabits.length ? Math.min(100, Math.round((habitCheckins / (activeHabits.length * 7)) * 100)) : 0;

  const activeGoals = input.goals.filter((g) => g.status === "active");
  const wins: string[] = []; const risks: string[] = []; const stalledGoals: Digest["stalledGoals"] = [];
  const burns = activeGoals.map((g) => ({ goal: g, burn: goalBurnUp(g, input.evidence, input.tasks, nowMs) }));

  for (const { goal, burn } of burns) {
    const stamps: number[] = [];
    for (const e of input.evidence) if (e.goalId === goal.id) stamps.push(e.createdAt);
    for (const c of input.checkins) if (c.goalId === goal.id) stamps.push(dayNumber(c.dateKey) * DAY);
    for (const t of input.tasks) if (t.goalId === goal.id && typeof t.completedAt === "number") stamps.push(t.completedAt);
    const last = stamps.length ? Math.max(...stamps) : null;
    const idleDays = last === null ? null : Math.floor((nowMs - last) / DAY);
    if (nowMs - goal.createdAt >= 7 * DAY && (idleDays === null || idleDays >= 7)) stalledGoals.push({ goalId: goal.id, title: goal.title, idleDays });
    if (burn.status === "ahead") wins.push(`${goal.title} is ahead of pace.`);
    if (burn.status === "behind") risks.push(`${goal.title} is behind pace (${burn.label.toLowerCase()}).`);
  }
  if (tasksDone > tasksDonePrev) wins.push(`${tasksDone} tasks finished, up from ${tasksDonePrev} the week before.`);
  if (activeHabits.length && consistencyPct >= 70) wins.push(`Habit consistency was ${consistencyPct}% this week.`);
  for (const s of stalledGoals) risks.push(s.idleDays === null ? `${s.title} has no activity recorded yet.` : `${s.title} has had no activity for ${s.idleDays} days.`);
  if (activeHabits.length && habitCheckins === 0) risks.push("No habit check-ins this week.");

  const actions: DigestAction[] = [];
  const nextTask = (goalId: string) => input.tasks.filter((t) => t.goalId === goalId && (t.status === "not_started" || t.status === "in_progress")).sort((a, b) => (a.dueAt ?? "9999").localeCompare(b.dueAt ?? "9999"))[0];
  const worst = burns.filter((b) => b.burn.status === "behind").sort((a, b) => a.burn.deltaPct - b.burn.deltaPct)[0];
  if (worst) { const t = nextTask(worst.goal.id); actions.push(t ? { text: `Do "${t.title}" next to close the gap on ${worst.goal.title}.`, goalId: worst.goal.id, taskId: t.id } : { text: `Log a measurement or add a task for ${worst.goal.title}: it is behind pace.`, goalId: worst.goal.id }); }
  for (const s of stalledGoals) { if (actions.length >= 3) break; if (actions.some((a) => a.goalId === s.goalId)) continue; const t = nextTask(s.goalId); actions.push(t ? { text: `Restart ${s.title} with one small step: "${t.title}".`, goalId: s.goalId, taskId: t.id } : { text: `Check in on ${s.title}: decide its next step or pause it.`, goalId: s.goalId }); }
  for (const h of activeHabits) { if (actions.length >= 3) break; const st = habitStreaks(input.habitLogs, now, h.id); const hadRun = input.habitLogs.some((l) => l.habitId === h.id); if (hadRun && st.current === 0) actions.push({ text: `Restart "${h.title}"${h.minimumAction ? ` with its minimum action: ${h.minimumAction}` : " today, even in the smallest form"}.`, habitId: h.id }); }
  if (actions.length < 3 && activeGoals.length) actions.push({ text: "Pick your top three tasks for the coming week and give each a due date." });
  if (actions.length < 3 && !activeGoals.length) actions.push({ text: "Create one goal with a target value and a target date so progress can be measured." });

  const headline = risks.length === 0 && wins.length ? "A strong week. Keep the pace." : risks.length ? `${risks.length} thing${risks.length === 1 ? "" : "s"} need${risks.length === 1 ? "s" : ""} attention this week.` : "Quiet week. Add activity to see insights.";
  return { headline, stats: { tasksDone, tasksDonePrev, habitCheckins, habitCheckinsPrev, consistencyPct }, wins, risks, stalledGoals, actions: actions.slice(0, 3) };
}

// ---------------------------------------------------------------- smart reminder timing

/** The local hour you most often complete things, from task completions and habit check-ins. Needs ≥5 samples. */
export function bestCompletionHour(tasks: Task[], habitLogs: HabitLog[]): { hour: number; samples: number } | null {
  const hours = new Array<number>(24).fill(0);
  for (const t of tasks) if (t.status === "completed" && typeof t.completedAt === "number") hours[new Date(t.completedAt).getHours()]++;
  for (const l of habitLogs) hours[new Date(l.createdAt).getHours()]++;
  const samples = hours.reduce((a, b) => a + b, 0);
  if (samples < 5) return null;
  return { hour: hours.indexOf(Math.max(...hours)), samples };
}

export type OverallProgress = { goals: number; measured: number; actualPct: number; expectedPct: number; ahead: number; onTrack: number; behind: number; done: number };
/** Average progress across active goals that can be measured, against where the plan says they should be today. */
export function overallProgress(burns: BurnUp[]): OverallProgress {
  const m = burns.filter((b) => b.mode !== "none" && b.end !== null);
  const avg = (f: (b: BurnUp) => number) => (m.length ? Math.round((m.reduce((s, b) => s + f(b), 0) / m.length) * 100) : 0);
  const count = (s: BurnUp["status"]) => m.filter((b) => b.status === s).length;
  return { goals: burns.length, measured: m.length, actualPct: avg((b) => b.actualNow), expectedPct: avg((b) => b.expectedNow ?? 0), ahead: count("ahead"), onTrack: count("on_track"), behind: count("behind"), done: count("done") };
}
