import { describe, expect, it } from "vitest";
import { createStore } from "../src/db/store";
import { actions } from "../src/domain/actions";
import { checkinStreak, dateKey, diagnoseGoal, nextBestAction, outcomePercent, previewReschedule, rankOpenTasks } from "../src/domain/logic";
import type { Checkin, Goal, Task } from "../src/domain/types";
import { memoryDriver } from "./helpers/memory-driver";

const NOW = new Date("2026-11-09T12:00:00");
const task = (o: Partial<Task>): Task => ({ id: Math.random().toString(), createdAt: 0, updatedAt: 0, title: "t", status: "not_started", priority: "medium", ...o }) as Task;
const goal = (o: Partial<Goal> = {}): Goal => ({ id: "g", createdAt: 0, updatedAt: 0, title: "G", category: "personal", priority: "high", status: "active", ...o }) as Goal;
let clock = 1;
const make = () => createStore(memoryDriver(), () => (clock += 1));

describe("ranking and next action", () => {
  it("ranks overdue first, then priority, then nearest due date; ignores closed tasks", () => {
    const tasks = [
      task({ title: "low soon", priority: "low", dueAt: "2026-11-10T10:00:00" }),
      task({ title: "critical later", priority: "critical", dueAt: "2026-11-20T10:00:00" }),
      task({ title: "medium overdue", priority: "medium", dueAt: "2026-11-01T10:00:00" }),
      task({ title: "done", priority: "critical", status: "completed" }),
      task({ title: "high soon", priority: "high", dueAt: "2026-11-10T10:00:00" }),
    ];
    expect(rankOpenTasks(tasks, NOW).map((t) => t.title)).toEqual(["medium overdue", "critical later", "high soon", "low soon"]);
    expect(nextBestAction(tasks, NOW)?.title).toBe("medium overdue");
  });
});

describe("goal health", () => {
  it("flags overdue tasks, missing check-ins and a deadline at risk", () => {
    const d = diagnoseGoal(goal({ targetDate: "2026-11-12T00:00:00" }), [task({ dueAt: "2026-11-01T10:00:00" }), task({ status: "completed" }), task({})], [], NOW);
    expect(d.healthy).toBe(false);
    expect(d.findings.map((f) => f.code)).toEqual(["OVERDUE_TASKS", "NO_RECENT_CHECKIN", "DEADLINE_AT_RISK"]);
  });
  it("is healthy for paused/completed goals and for on-track goals with a recent check-in", () => {
    expect(diagnoseGoal(goal({ status: "paused" }), [task({ dueAt: "2026-11-01T10:00:00" })], [], NOW).healthy).toBe(true);
    const checkins = [{ dateKey: dateKey(NOW) }] as Checkin[];
    expect(diagnoseGoal(goal(), [task({ dueAt: "2026-12-01T10:00:00" })], checkins, NOW).healthy).toBe(true);
  });
  it("computes outcome percent only from measured values", () => {
    expect(outcomePercent(goal())).toBeNull();
    expect(outcomePercent(goal({ outcome: { targetValue: 8, currentValue: 2 } }))).toBe(25);
    expect(outcomePercent(goal({ outcome: { targetValue: 8, currentValue: 20 } }))).toBe(100);
  });
  it("counts the check-in streak without breaking it when today is still open", () => {
    const keys = ["2026-11-08", "2026-11-07", "2026-11-06", "2026-11-03"].map((dateKey) => ({ dateKey }));
    expect(checkinStreak(keys, NOW)).toBe(3);
    expect(checkinStreak([], NOW)).toBe(0);
  });
});

describe("recovery preview", () => {
  it("spreads overdue tasks over the coming days, 3 per day, most important first", () => {
    const tasks = Array.from({ length: 4 }, (_, i) => task({ title: `o${i}`, priority: i === 3 ? "critical" : "medium", dueAt: "2026-11-01T10:00:00" }));
    const changes = previewReschedule(tasks, NOW);
    expect(changes).toHaveLength(4);
    expect(changes[0]!.title).toBe("o3");
    expect(new Date(changes[0]!.afterDueAt).getDate()).toBe(10);
    expect(new Date(changes[3]!.afterDueAt).getDate()).toBe(11);
  });
});

describe("domain actions on the local store", () => {
  it("evidence with a measured value moves the outcome; task completion does not complete the goal", async () => {
    const s = await make(); const a = actions(s);
    const g = await a.createGoal({ title: "Docs", outcome: { targetValue: 7, currentValue: 0, unit: "docs" } });
    const t = await a.addTask({ title: "x", goalId: g.id });
    await a.completeTask(t.id);
    expect(((await s.get("goals", g.id)) as Goal).status).toBe("active");
    await a.addEvidence({ goalId: g.id, note: "3 ready", value: 3 });
    expect(((await s.get("goals", g.id)) as Goal).outcome?.currentValue).toBe(3);
  });
  it("requires written evidence to complete a goal", async () => {
    const s = await make(); const a = actions(s);
    const g = await a.createGoal({ title: "G" });
    await expect(a.completeGoal(g.id, "  ")).rejects.toThrow("COMPLETION_EVIDENCE_REQUIRED");
    await a.completeGoal(g.id, "Passed with 82%");
    expect(((await s.get("goals", g.id)) as Goal).status).toBe("completed");
    expect(await s.count("evidence")).toBe(1);
  });
  it("keeps one check-in per goal per day", async () => {
    const s = await make(); const a = actions(s);
    await a.checkin({ goalId: "g", status: "on_track" });
    await a.checkin({ goalId: "g", status: "behind", blocker: "tired" });
    const all = await s.list("checkins");
    expect(all).toHaveLength(1);
    expect(all[0]).toMatchObject({ status: "behind" });
  });
  it("applies a reschedule preview", async () => {
    const s = await make(); const a = actions(s);
    const g = await a.createGoal({ title: "G" });
    const t = await a.addTask({ title: "late", goalId: g.id, dueAt: new Date(Date.now() - 5 * 86_400_000).toISOString() });
    const changes = await a.previewReschedule(g.id);
    expect(changes).toHaveLength(1);
    await a.applyReschedule(changes);
    expect(new Date(((await s.get("tasks", t.id)) as Task).dueAt!).getTime()).toBeGreaterThan(Date.now());
  });
});
