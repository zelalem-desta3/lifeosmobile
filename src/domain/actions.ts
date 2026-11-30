import type { Store } from "../db/store";
import { dateKey, previewReschedule, type RescheduleChange } from "./logic";
import type { Checkin, Evidence, Goal, Habit, HabitLog, Milestone, Task } from "./types";

export const actions = (s: Store) => {
  /** The goal's current value follows its newest remaining measured reading; with none left it returns to the pre-reading value. */
  async function syncCurrentValue(goalId: string, fallback?: number) {
    const goal = (await s.get("goals", goalId)) as Goal | undefined;
    if (!goal?.outcome || goal.outcome.targetValue === undefined) return;
    const readings = ((await s.list("evidence")) as Evidence[]).filter((e) => e.goalId === goalId && typeof e.value === "number").sort((a, b) => b.createdAt - a.createdAt);
    const next = readings.length ? readings[0].value : fallback;
    await s.patch("goals", goalId, { outcome: { ...goal.outcome, currentValue: next } });
  }
  async function removeLog(habitId: string, key: string) {
    for (const l of (await s.list("habit_logs")) as HabitLog[]) if (l.habitId === habitId && l.dateKey === key) await s.remove("habit_logs", l.id);
  }
  return {
  createGoal: (g: Partial<Goal> & { title: string }) => s.put("goals", { category: "personal", priority: "medium", status: "active", ...g }),
  addMilestone: (goalId: string, title: string, targetDate?: string) => s.put("milestones", { goalId, title, targetDate, completed: false }),
  completeMilestone: (id: string) => s.patch("milestones", id, { completed: true, completedAt: Date.now() }),
  addTask: (t: Partial<Task> & { title: string }) => s.put("tasks", { status: "not_started", priority: "medium", ...t }),
  startTask: (id: string) => s.patch("tasks", id, { status: "in_progress" }),
  completeTask: (id: string) => s.patch("tasks", id, { status: "completed", completedAt: Date.now() }),
  addEvidence: async (e: { goalId: string; note?: string; value?: number; unit?: string; link?: string }) => {
    const goal = typeof e.value === "number" ? ((await s.get("goals", e.goalId)) as Goal | undefined) : undefined;
    // prevCurrent lets "delete this reading" restore the number the goal showed before it.
    const saved = await s.put("evidence", { ...e, ...(goal?.outcome ? { prevCurrent: goal.outcome.currentValue } : {}) });
    // A measured value updates the goal's current outcome value (the only way outcome progress moves).
    if (typeof e.value === "number") {
      if (goal?.outcome?.targetValue !== undefined) await s.patch("goals", goal.id, { outcome: { ...goal.outcome, currentValue: e.value } });
    }
    return saved;
  },
  /** One check-in per goal per day: saving again replaces it. */
  checkin: async (c: { goalId: string; status: Checkin["status"]; nextAction?: string; blocker?: string; dateKey?: string }) => {
    const key = c.dateKey ?? dateKey();
    const existing = ((await s.list("checkins")) as Checkin[]).find((x) => x.goalId === c.goalId && x.dateKey === key);
    return s.put("checkins", { ...c, dateKey: key, ...(existing ? { id: existing.id } : {}) });
  },
  applyReschedule: async (changes: RescheduleChange[]) => {
    for (const c of changes) await s.patch("tasks", c.taskId, { dueAt: c.afterDueAt });
    return changes.length;
  },
  previewReschedule: async (goalId: string) => previewReschedule(((await s.list("tasks")) as Task[]).filter((t) => t.goalId === goalId)),
  /** Goal completion requires written evidence; finishing tasks never completes a goal. */
  completeGoal: async (id: string, reason: string) => {
    if (!reason.trim()) throw new Error("COMPLETION_EVIDENCE_REQUIRED");
    await s.put("evidence", { goalId: id, note: `Outcome achieved: ${reason.trim()}` });
    return s.patch("goals", id, { status: "completed", completedAt: Date.now() });
  },
  milestonesOf: async (goalId: string) => ((await s.list("milestones")) as Milestone[]).filter((m) => m.goalId === goalId),

  // ---- Edit, delete and undo. Nothing the person creates is permanent by accident. ----
  updateTask: async (id: string, c: { title?: string; dueAt?: string | null; priority?: Task["priority"] }) => {
    const changes: Record<string, unknown> = {};
    if (c.title !== undefined) { const t = c.title.trim(); if (!t) throw new Error("TITLE_REQUIRED"); changes.title = t; }
    if (c.dueAt !== undefined) changes.dueAt = c.dueAt || undefined;
    if (c.priority !== undefined) changes.priority = c.priority;
    return s.patch("tasks", id, changes);
  },
  /** Undo "Done" (or "Start"): back to not started, completion time cleared. */
  reopenTask: (id: string) => s.patch("tasks", id, { status: "not_started", completedAt: undefined }),
  deleteTask: (id: string) => s.remove("tasks", id),
  uncompleteMilestone: (id: string) => s.patch("milestones", id, { completed: false, completedAt: undefined }),
  updateMilestone: async (id: string, c: { title?: string; targetDate?: string | null }) => {
    const changes: Record<string, unknown> = {};
    if (c.title !== undefined) { const t = c.title.trim(); if (!t) throw new Error("TITLE_REQUIRED"); changes.title = t; }
    if (c.targetDate !== undefined) changes.targetDate = c.targetDate || undefined;
    return s.patch("milestones", id, changes);
  },
  /** Tasks under a deleted milestone are kept and simply detached. */
  deleteMilestone: async (id: string) => {
    for (const t of (await s.list("tasks")) as Task[]) if (t.milestoneId === id) await s.patch("tasks", t.id, { milestoneId: undefined });
    await s.remove("milestones", id);
  },
  updateEvidence: async (id: string, c: { note?: string; value?: number | null }) => {
    const ev = (await s.get("evidence", id)) as Evidence | undefined;
    if (!ev) return undefined;
    const changes: Record<string, unknown> = {};
    if (c.note !== undefined) changes.note = c.note.trim() || undefined;
    if (c.value !== undefined) changes.value = c.value ?? undefined;
    const saved = await s.patch("evidence", id, changes);
    await syncCurrentValue(ev.goalId);
    return saved;
  },
  deleteEvidence: async (id: string) => {
    const ev = (await s.get("evidence", id)) as (Evidence & { prevCurrent?: number }) | undefined;
    if (!ev) return;
    await s.remove("evidence", id);
    await syncCurrentValue(ev.goalId, ev.prevCurrent);
  },
  /** Back to active, e.g. after completing or archiving by mistake. */
  reopenGoal: (id: string) => s.patch("goals", id, { status: "active", completedAt: undefined }),
  updateHabit: async (id: string, c: { title?: string; why?: string; minimumAction?: string; target?: number }) => {
    const changes: Record<string, unknown> = {};
    if (c.title !== undefined) { const t = c.title.trim(); if (t.length < 2) throw new Error("TITLE_REQUIRED"); changes.title = t; }
    if (c.why !== undefined) changes.why = c.why.trim();
    if (c.minimumAction !== undefined) changes.minimumAction = c.minimumAction.trim();
    if (c.target !== undefined) { if (!(c.target > 0)) throw new Error("TARGET_INVALID"); changes.target = c.target; }
    return s.patch("habits", id, changes);
  },
  restoreHabit: (id: string) => s.patch("habits", id, { active: true }),
  deleteHabit: async (id: string) => {
    for (const l of (await s.list("habit_logs")) as HabitLog[]) if (l.habitId === id) await s.remove("habit_logs", l.id);
    await s.remove("habits", id);
  },
  /** Undo a habit check-in for one day. */
  removeHabitLog: (habitId: string, key: string) => removeLog(habitId, key),
};
};
