import { describe, expect, it } from "vitest";
import { createStore } from "../src/db/store";
import { actions } from "../src/domain/actions";
import type { Goal, HabitLog, Milestone, Task } from "../src/domain/types";
import { memoryDriver } from "./helpers/memory-driver";

let clock = 1000;
const make = async () => { const store = await createStore(memoryDriver(), () => (clock += 1)); return { store, act: actions(store) }; };

describe("tasks: edit, delete, undo done", () => {
  it("edits a task and clears the due date", async () => {
    const { store, act } = await make();
    const t = await act.addTask({ title: "Write plan", dueAt: "2026-12-01", priority: "low" });
    await act.updateTask(t.id, { title: "  Write the plan  ", priority: "high", dueAt: "2026-12-05" });
    expect(await store.get("tasks", t.id)).toMatchObject({ title: "Write the plan", priority: "high", dueAt: "2026-12-05" });
    await act.updateTask(t.id, { dueAt: null });
    expect(((await store.get("tasks", t.id)) as Task).dueAt).toBeUndefined();
    await expect(act.updateTask(t.id, { title: "   " })).rejects.toThrow("TITLE_REQUIRED");
  });
  it("undoes a mistaken Done completely", async () => {
    const { store, act } = await make();
    const t = await act.addTask({ title: "Call bank" });
    await act.completeTask(t.id);
    expect(((await store.get("tasks", t.id)) as Task).status).toBe("completed");
    await act.reopenTask(t.id);
    const back = (await store.get("tasks", t.id)) as Task;
    expect(back.status).toBe("not_started");
    expect(back.completedAt).toBeUndefined();
    expect(back.title).toBe("Call bank");
  });
  it("deletes a task so it no longer lists", async () => {
    const { store, act } = await make();
    const t = await act.addTask({ title: "Oops" });
    await act.deleteTask(t.id);
    expect(await store.get("tasks", t.id)).toBeUndefined();
    expect(await store.list("tasks")).toHaveLength(0);
  });
});

describe("milestones", () => {
  it("undoes done, edits, and detaches tasks when deleted", async () => {
    const { store, act } = await make();
    const g = await act.createGoal({ title: "G" });
    const m = await act.addMilestone(g.id, "Draft", "2026-12-01");
    await act.completeMilestone(m.id);
    await act.uncompleteMilestone(m.id);
    expect(((await store.get("milestones", m.id)) as Milestone)).toMatchObject({ completed: false });
    expect(((await store.get("milestones", m.id)) as Milestone).completedAt).toBeUndefined();
    await act.updateMilestone(m.id, { title: "First draft", targetDate: null });
    expect(await store.get("milestones", m.id)).toMatchObject({ title: "First draft" });
    const t = await act.addTask({ title: "Under it", goalId: g.id, milestoneId: m.id });
    await act.deleteMilestone(m.id);
    expect(await store.get("milestones", m.id)).toBeUndefined();
    expect(((await store.get("tasks", t.id)) as Task).milestoneId).toBeUndefined();
  });
});

describe("evidence readings", () => {
  const setup = async () => {
    const ctx = await make();
    const g = await ctx.act.createGoal({ title: "Run", outcome: { description: "d", targetValue: 100, currentValue: 5, unit: "km" } } as never);
    return { ...ctx, g };
  };
  const cur = async (store: Awaited<ReturnType<typeof make>>["store"], id: string) => ((await store.get("goals", id)) as Goal).outcome?.currentValue;

  it("deleting the newest reading restores the previous value", async () => {
    const { store, act, g } = await setup();
    await act.addEvidence({ goalId: g.id, value: 20 });
    const e2 = await act.addEvidence({ goalId: g.id, value: 90 });
    expect(await cur(store, g.id)).toBe(90);
    await act.deleteEvidence(e2.id);
    expect(await cur(store, g.id)).toBe(20);
  });
  it("deleting the only reading returns to the value before it", async () => {
    const { store, act, g } = await setup();
    const e = await act.addEvidence({ goalId: g.id, value: 40 });
    await act.deleteEvidence(e.id);
    expect(await cur(store, g.id)).toBe(5);
  });
  it("editing a reading updates the goal's current value", async () => {
    const { store, act, g } = await setup();
    const e = await act.addEvidence({ goalId: g.id, value: 40 });
    await act.updateEvidence(e.id, { value: 44, note: " felt good " });
    expect(await cur(store, g.id)).toBe(44);
    expect(await store.get("evidence", e.id)).toMatchObject({ note: "felt good" });
  });
});

describe("goals and habits", () => {
  it("reopens a goal completed or archived by mistake", async () => {
    const { store, act } = await make();
    const g = await act.createGoal({ title: "G" });
    await act.completeGoal(g.id, "did it");
    await act.reopenGoal(g.id);
    const back = (await store.get("goals", g.id)) as Goal;
    expect(back.status).toBe("active");
    expect(back.completedAt).toBeUndefined();
  });
  it("edits, archives, restores and deletes a habit with its check-ins", async () => {
    const { store, act } = await make();
    const h = await store.put("habits", { title: "Read", cadence: "daily", active: true });
    await store.put("habit_logs", { habitId: h.id, dateKey: "2026-11-14" });
    await store.put("habit_logs", { habitId: h.id, dateKey: "2026-11-15" });
    await act.updateHabit(h.id, { title: "Read 20 min", target: 20 });
    expect(await store.get("habits", h.id)).toMatchObject({ title: "Read 20 min", target: 20 });
    await expect(act.updateHabit(h.id, { target: 0 })).rejects.toThrow("TARGET_INVALID");
    await act.removeHabitLog(h.id, "2026-11-15");
    expect(((await store.list("habit_logs")) as HabitLog[]).map((l) => l.dateKey)).toEqual(["2026-11-14"]);
    await store.patch("habits", h.id, { active: false });
    await act.restoreHabit(h.id);
    expect(await store.get("habits", h.id)).toMatchObject({ active: true });
    await act.deleteHabit(h.id);
    expect(await store.list("habits")).toHaveLength(0);
    expect(await store.list("habit_logs")).toHaveLength(0);
  });
});
