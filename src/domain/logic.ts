import type { Checkin, Goal, Task } from "./types";

const PRIORITY_RANK: Record<string, number> = { critical: 0, high: 1, medium: 2, low: 3 };
export const isClosedTask = (t: Pick<Task, "status">) => ["completed", "skipped", "cancelled"].includes(t.status);

export function dateKey(d = new Date()): string {
  const p = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}
const startOfDay = (d: Date) => { const x = new Date(d); x.setHours(0, 0, 0, 0); return x.getTime(); };

/**
 * Due dates are stored either as a plain calendar day (YYYY-MM-DD) or as a full ISO time.
 * A plain day must mean that day in the person's own time zone. new Date("2026-11-15") means UTC midnight,
 * which made a task due today look overdue anywhere west of Greenwich.
 */
export function dueTime(value: string): number {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  return m ? new Date(+m[1], +m[2] - 1, +m[3]).getTime() : new Date(value).getTime();
}

export function isOverdue(t: Pick<Task, "status" | "dueAt">, now = new Date()): boolean {
  return !isClosedTask(t) && !!t.dueAt && dueTime(t.dueAt) < startOfDay(now);
}

/** Same ranking the server coach and the web dashboard use: overdue, then priority, then nearest due date. */
export function rankOpenTasks<T extends Task>(tasks: T[], now = new Date()): T[] {
  return tasks.filter((t) => !isClosedTask(t)).sort((a, b) => {
    const ao = isOverdue(a, now) ? 0 : 1, bo = isOverdue(b, now) ? 0 : 1;
    if (ao !== bo) return ao - bo;
    const pa = PRIORITY_RANK[a.priority] ?? 9, pb = PRIORITY_RANK[b.priority] ?? 9;
    if (pa !== pb) return pa - pb;
    const da = a.dueAt ? dueTime(a.dueAt) : Infinity, db = b.dueAt ? dueTime(b.dueAt) : Infinity;
    return da - db;
  });
}

export function checkinStreak(checkins: Pick<Checkin, "dateKey">[], today = new Date()): number {
  const keys = new Set(checkins.map((c) => c.dateKey));
  let streak = 0;
  const d = new Date(today);
  if (!keys.has(dateKey(d))) d.setDate(d.getDate() - 1); // today not yet checked in does not break the streak
  while (keys.has(dateKey(d))) { streak += 1; d.setDate(d.getDate() - 1); }
  return streak;
}

export function outcomePercent(goal: Pick<Goal, "outcome">): number | null {
  const o = goal.outcome;
  if (!o || o.targetValue === undefined || o.currentValue === undefined || o.targetValue === 0) return null;
  return Math.max(0, Math.min(100, (o.currentValue / o.targetValue) * 100));
}

export type Diagnosis = { healthy: boolean; findings: Array<{ code: string; detail: string }> };
export function diagnoseGoal(goal: Goal, tasks: Task[], checkins: Checkin[], now = new Date()): Diagnosis {
  const findings: Diagnosis["findings"] = [];
  if (["completed", "archived", "cancelled", "paused"].includes(goal.status)) return { healthy: true, findings };
  const overdue = tasks.filter((t) => isOverdue(t, now));
  if (overdue.length) findings.push({ code: "OVERDUE_TASKS", detail: `${overdue.length} task${overdue.length === 1 ? " is" : "s are"} past due.` });
  const open = tasks.filter((t) => !isClosedTask(t));
  if (open.length) {
    const last = checkins.map((c) => c.dateKey).sort().pop();
    const days = last ? Math.floor((startOfDay(now) - new Date(`${last}T00:00:00`).getTime()) / 86_400_000) : null;
    if (days === null || days >= 5) findings.push({ code: "NO_RECENT_CHECKIN", detail: days === null ? "You have not checked in on this goal yet." : `No check-in for ${days} days.` });
  }
  if (goal.targetDate) {
    const left = Math.ceil((dueTime(goal.targetDate) - now.getTime()) / 86_400_000);
    const done = tasks.filter((t) => t.status === "completed").length;
    if (left < 0) findings.push({ code: "DEADLINE_PASSED", detail: `The target date passed ${-left} day${-left === 1 ? "" : "s"} ago.` });
    else if (left <= 7 && tasks.length && done / tasks.length < 0.5) findings.push({ code: "DEADLINE_AT_RISK", detail: `${left} day${left === 1 ? "" : "s"} left and under half of the tasks are done.` });
  }
  return { healthy: findings.length === 0, findings };
}

export type RescheduleChange = { taskId: string; title: string; beforeDueAt: string; afterDueAt: string };
/** Moves each overdue task to tomorrow+i days (max 3 per day) so the plan becomes achievable. Never applied without a preview. */
export function previewReschedule(tasks: Task[], now = new Date(), perDay = 3): RescheduleChange[] {
  const overdue = rankOpenTasks(tasks.filter((t) => isOverdue(t, now)), now);
  return overdue.map((t, i) => {
    const d = new Date(now); d.setDate(d.getDate() + 1 + Math.floor(i / perDay)); d.setHours(17, 0, 0, 0);
    return { taskId: t.id, title: t.title, beforeDueAt: t.dueAt!, afterDueAt: d.toISOString() };
  });
}

export function nextBestAction(tasks: Task[], now = new Date()): Task | undefined { return rankOpenTasks(tasks, now)[0]; }
