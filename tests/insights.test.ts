import { describe, expect, it } from "vitest";
import { bestCompletionHour, bestWeekdays, forecastGoal, goalBurnUp, habitHeatmap, habitStreaks, weeklyDigest, weeklyTrend } from "../src/domain/insights";
import type { Checkin, Evidence, Goal, Habit, HabitLog, Task } from "../src/domain/types";

const DAY = 86_400_000;
const at = (y: number, m: number, d: number, h = 12) => new Date(y, m - 1, d, h, 0, 0).getTime();
const NOW = new Date(2026, 10, 11, 12, 0, 0); // Wed 11 Nov 2026
let n = 0;
const goal = (o: Partial<Goal> = {}): Goal => ({ id: `g${++n}`, createdAt: at(2026, 10, 1), updatedAt: 0, title: "Run 100 km", category: "health", priority: "medium", status: "active", ...o }) as Goal;
const ev = (goalId: string, value: number, createdAt: number): Evidence => ({ id: `e${++n}`, createdAt, updatedAt: createdAt, goalId, value }) as Evidence;
const task = (o: Partial<Task>): Task => ({ id: `t${++n}`, createdAt: 0, updatedAt: 0, title: "task", status: "not_started", priority: "medium", ...o }) as Task;
const log = (habitId: string, dateKey: string, createdAt = 0): HabitLog => ({ id: `l${++n}`, createdAt, updatedAt: createdAt, habitId, dateKey }) as HabitLog;
const habit = (o: Partial<Habit> = {}): Habit => ({ id: `h${++n}`, createdAt: 0, updatedAt: 0, title: "Read", cadence: "daily", ...o }) as Habit;

describe("goal burn-up", () => {
  // 1 Oct → 31 Oct… here target is 21 Dec, "now" is 11 Nov: 41 of 81 days elapsed
  const g = goal({ createdAt: at(2026, 10, 1), targetDate: new Date(at(2026, 12, 21)).toISOString(), outcome: { targetValue: 100, unit: "km" } });

  it("marks an outcome goal behind the planned line and says by how much", () => {
    const b = goalBurnUp(g, [ev(g.id, 10, at(2026, 10, 20))], [], NOW.getTime());
    expect(b.mode).toBe("outcome");
    expect(b.expectedNow).toBeCloseTo(41 / 81, 1);
    expect(b.actualNow).toBeCloseTo(0.1, 5);
    expect(b.status).toBe("behind");
    expect(b.label).toMatch(/^Behind by \d+ points$/);
    expect(b.planned).toHaveLength(2);
    expect(b.actual[0]).toEqual({ t: g.createdAt, v: 0 });
  });
  it("marks it ahead, on track, and done", () => {
    expect(goalBurnUp(g, [ev(g.id, 80, at(2026, 11, 5))], [], NOW.getTime()).status).toBe("ahead");
    expect(goalBurnUp(g, [ev(g.id, 50, at(2026, 11, 5))], [], NOW.getTime()).status).toBe("on_track");
    expect(goalBurnUp(g, [ev(g.id, 100, at(2026, 11, 5))], [], NOW.getTime()).status).toBe("done");
    expect(goalBurnUp({ ...g, status: "completed" }, [], [], NOW.getTime()).status).toBe("done");
  });
  it("handles reduce-a-number goals using the first reading as the baseline", () => {
    const w = goal({ createdAt: at(2026, 10, 1), targetDate: new Date(at(2026, 12, 21)).toISOString(), outcome: { targetValue: 70, unit: "kg" } });
    const b = goalBurnUp(w, [ev(w.id, 80, at(2026, 10, 2)), ev(w.id, 75, at(2026, 11, 8))], [], NOW.getTime());
    expect(b.baseline).toBe(80);
    expect(b.actualNow).toBeCloseTo(0.5, 5);
    expect(b.current).toBe(75);
  });
  it("falls back to task completion when there is no target value", () => {
    const t = goal({ createdAt: at(2026, 10, 1), targetDate: new Date(at(2026, 12, 21)).toISOString() });
    const tasks = [task({ goalId: t.id, status: "completed", completedAt: at(2026, 10, 10) }), task({ goalId: t.id }), task({ goalId: t.id }), task({ goalId: t.id, status: "cancelled" })];
    const b = goalBurnUp(t, [], tasks, NOW.getTime());
    expect(b.mode).toBe("tasks");
    expect(b.actualNow).toBeCloseTo(1 / 3, 5); // cancelled tasks do not count
  });
  it("never invents progress: no data and no target date are reported honestly", () => {
    expect(goalBurnUp(goal(), [], [], NOW.getTime())).toMatchObject({ mode: "none", status: "no_data", actualNow: 0 });
    const noDate = goal({ outcome: { targetValue: 10 } });
    expect(goalBurnUp(noDate, [ev(noDate.id, 5, at(2026, 11, 1))], [], NOW.getTime())).toMatchObject({ status: "no_data", end: null });
  });
});

describe("forecast", () => {
  const g = goal({ createdAt: at(2026, 10, 1), targetDate: new Date(at(2026, 12, 21)).toISOString(), outcome: { targetValue: 100 } });
  it("projects a finish date from pace and flags the risk", () => {
    const slow = forecastGoal(goalBurnUp(g, [ev(g.id, 20, at(2026, 11, 1))], [], NOW.getTime()), NOW.getTime());
    expect(["at_risk", "off_track"]).toContain(slow.risk);
    expect(slow.daysLate).toBeGreaterThan(0);
    expect(slow.message).toMatch(/after your target date/);
    const fast = forecastGoal(goalBurnUp(g, [ev(g.id, 70, at(2026, 11, 1))], [], NOW.getTime()), NOW.getTime());
    expect(fast.risk).toBe("on_track");
  });
  it("refuses to forecast from nothing", () => {
    expect(forecastGoal(goalBurnUp(g, [], [], NOW.getTime()), NOW.getTime()).risk).toBe("unknown");
    expect(forecastGoal(goalBurnUp(g, [ev(g.id, 10, NOW.getTime())], [], at(2026, 10, 2)), at(2026, 10, 2)).risk).toBe("unknown");
  });
});

describe("habit heatmap, streaks and weekdays", () => {
  const h1 = habit(), h2 = habit();
  const logs = [log(h1.id, "2026-11-11"), log(h2.id, "2026-11-11"), log(h1.id, "2026-11-10"), log(h1.id, "2026-11-09"), log(h1.id, "2026-11-05")];
  it("builds Monday-first week columns ending with the current week", () => {
    const grid = habitHeatmap(logs, 2, 4, NOW);
    expect(grid).toHaveLength(4);
    expect(grid.every((col) => col.length === 7)).toBe(true);
    const current = grid[3];
    expect(current[0].key).toBe("2026-11-09"); // Monday
    expect(current[2].key).toBe("2026-11-11"); // Wednesday = today
    expect(current[2]).toMatchObject({ count: 2, level: 4, future: false });
    expect(current[1]).toMatchObject({ count: 1, level: 2 });
    expect(current[3].future).toBe(true);
  });
  it("keeps today's unfinished day from zeroing a streak, and finds the longest run", () => {
    expect(habitStreaks(logs, NOW)).toEqual({ current: 3, longest: 3 });
    expect(habitStreaks(logs.filter((l) => l.dateKey !== "2026-11-11"), NOW).current).toBe(2); // yesterday still counts
    expect(habitStreaks([log(h1.id, "2026-11-01")], NOW)).toEqual({ current: 0, longest: 1 });
    expect(habitStreaks([], NOW)).toEqual({ current: 0, longest: 0 });
    expect(habitStreaks(logs, NOW, h2.id)).toEqual({ current: 1, longest: 1 });
  });
  it("counts check-ins per weekday and names the best one", () => {
    const { counts, best } = bestWeekdays(logs, NOW, 4);
    expect(counts).toEqual([1, 1, 2, 1, 0, 0, 0]); // Mon 9th, Tue 10th, Wed 11th x2, Thu 5th
    expect(best).toBe(2);
    expect(bestWeekdays([], NOW).best).toBeNull();
  });
  it("is stable across a daylight-saving month boundary", () => {
    const grid = habitHeatmap([], 1, 60, new Date(2026, 2, 31, 9));
    const keys = grid.flat().map((c) => c.key);
    expect(new Set(keys).size).toBe(keys.length);
    expect(keys).toEqual([...keys].sort());
  });
});

describe("weekly trend", () => {
  it("buckets tasks, habit check-ins and goal check-ins by Monday-start week", () => {
    const tasks = [task({ status: "completed", completedAt: at(2026, 11, 10) }), task({ status: "completed", completedAt: at(2026, 11, 2) }), task({ status: "completed", completedAt: at(2026, 9, 1) }), task({ status: "not_started" })];
    const trend = weeklyTrend({ tasks, habitLogs: [log("h", "2026-11-09"), log("h", "2026-11-10"), log("h", "2026-10-28")], checkins: [{ goalId: "g", dateKey: "2026-11-11", status: "on_track" } as Checkin] }, 3, NOW);
    expect(trend.map((w) => w.weekStart)).toEqual(["2026-10-26", "2026-11-02", "2026-11-09"]);
    expect(trend.map((w) => w.tasksCompleted)).toEqual([0, 1, 1]);
    expect(trend.map((w) => w.habitCheckins)).toEqual([1, 0, 2]);
    expect(trend.map((w) => w.goalCheckins)).toEqual([0, 0, 1]);
  });
});

describe("weekly digest", () => {
  const behind = goal({ title: "Run 100 km", createdAt: at(2026, 10, 1), targetDate: new Date(at(2026, 12, 21)).toISOString(), outcome: { targetValue: 100 } });
  const stale = goal({ title: "Learn Amharic typing", createdAt: at(2026, 9, 1) });
  const input = {
    goals: [behind, stale], evidence: [ev(behind.id, 10, at(2026, 11, 8))], checkins: [],
    tasks: [task({ goalId: behind.id, title: "Long run 5 km", dueAt: "2026-11-13" }), task({ goalId: stale.id, title: "Practice 10 min" }), task({ status: "completed", completedAt: at(2026, 11, 10) })],
    habits: [habit({ title: "Read", minimumAction: "one page" })], habitLogs: [log("old", "2026-10-01")],
  };
  it("flags behind and stalled goals and proposes at most three concrete actions", () => {
    const d = weeklyDigest(input as never, NOW);
    expect(d.risks.join(" ")).toMatch(/Run 100 km is behind pace/);
    expect(d.stalledGoals.map((s) => s.title)).toEqual(["Learn Amharic typing"]);
    expect(d.actions.length).toBeGreaterThan(0);
    expect(d.actions.length).toBeLessThanOrEqual(3);
    expect(d.actions[0].text).toContain('"Long run 5 km"');
    expect(d.actions[0].taskId).toBeDefined();
    expect(d.stats).toMatchObject({ tasksDone: 1, tasksDonePrev: 0, habitCheckins: 0 });
    expect(d.headline).toMatch(/need/);
  });
  it("says so plainly when there is nothing to review", () => {
    const d = weeklyDigest({ goals: [], tasks: [], evidence: [], checkins: [], habits: [], habitLogs: [] }, NOW);
    expect(d.wins).toEqual([]); expect(d.risks).toEqual([]);
    expect(d.headline).toBe("Quiet week. Add activity to see insights.");
    expect(d.actions[0].text).toMatch(/Create one goal/);
  });
});

describe("smart reminder timing", () => {
  it("needs enough history, then returns the hour you most often complete things", () => {
    expect(bestCompletionHour([task({ status: "completed", completedAt: at(2026, 11, 1, 7) })], [])).toBeNull();
    const tasks = [7, 7, 7, 9, 21].map((h, i) => task({ status: "completed", completedAt: at(2026, 11, 1 + i, h) }));
    expect(bestCompletionHour(tasks, [])).toEqual({ hour: 7, samples: 5 });
  });
});

import { overallProgress } from "../src/domain/insights";
describe("overall progress", () => {
  const g = goal({ createdAt: at(2026, 10, 1), targetDate: new Date(at(2026, 12, 21)).toISOString(), outcome: { targetValue: 100 } });
  it("averages measurable goals against the plan and counts each status", () => {
    const a = goalBurnUp(g, [ev(g.id, 10, at(2026, 11, 5))], [], NOW.getTime());
    const b = goalBurnUp(g, [ev(g.id, 100, at(2026, 11, 5))], [], NOW.getTime());
    const none = goalBurnUp(goal(), [], [], NOW.getTime());
    const o = overallProgress([a, b, none]);
    expect(o).toMatchObject({ goals: 3, measured: 2, actualPct: 55, behind: 1, done: 1 });
    expect(o.expectedPct).toBe(Math.round((41 / 81) * 100));
  });
  it("is zero, not NaN, with nothing measurable", () => {
    expect(overallProgress([])).toMatchObject({ measured: 0, actualPct: 0, expectedPct: 0 });
  });
});
