/**
 * Goal lifecycle model: Goal → Milestone → Task → Execution → Evidence → Progress → AI Review → Recovery → Reminder.
 * Pure functions so the same rules can be tested without a browser. Nothing here fabricates progress:
 * a stage is "done" only when the underlying records prove it.
 */
export type StageKey = "goal" | "milestone" | "task" | "execution" | "evidence" | "progress" | "review" | "recovery" | "reminder";
export type StageState = "done" | "active" | "attention" | "empty";

export interface LifecycleInput {
  goal: { outcomeDescription?: string; targetDate?: string; status: string };
  milestones: Array<{ completed: boolean }>;
  tasks: Array<{ status: string; dueAt?: string }>;
  evidenceCount: number;
  checkinCount: number;
  checkinStreak: number;
  diagnosisHealthy?: boolean;
  reminderCount: number;
  reviewCount: number;
  now?: Date;
}

export interface Stage {
  key: StageKey;
  label: string;
  state: StageState;
  metric: string;
  hint: string;
  cta: string;
}

const CLOSED_TASK = new Set(["completed", "skipped", "cancelled"]);
export const STAGE_ORDER: StageKey[] = ["goal", "milestone", "task", "execution", "evidence", "progress", "review", "recovery", "reminder"];

export function overdueTasks(tasks: LifecycleInput["tasks"], now = new Date()) {
  const startOfToday = new Date(now); startOfToday.setHours(0, 0, 0, 0);
  return tasks.filter((t) => !CLOSED_TASK.has(t.status) && t.dueAt && new Date(t.dueAt).getTime() < startOfToday.getTime());
}

export function computeStages(input: LifecycleInput): Stage[] {
  const now = input.now ?? new Date();
  const { goal, milestones, tasks } = input;
  const doneMilestones = milestones.filter((m) => m.completed).length;
  const completedTasks = tasks.filter((t) => t.status === "completed").length;
  const openTasks = tasks.filter((t) => !CLOSED_TASK.has(t.status)).length;
  const overdue = overdueTasks(tasks, now).length;
  const goalDefined = Boolean(goal.outcomeDescription?.trim()) && Boolean(goal.targetDate);

  const stages: Stage[] = [
    { key: "goal", label: "Goal", state: goalDefined ? "done" : "attention", metric: goalDefined ? "Defined" : "Incomplete",
      hint: goalDefined ? "Outcome and target date are set." : "Write an observable outcome and a target date.", cta: "Define outcome" },
    { key: "milestone", label: "Milestones", state: milestones.length === 0 ? "empty" : doneMilestones === milestones.length ? "done" : "active",
      metric: milestones.length ? `${doneMilestones}/${milestones.length}` : "None",
      hint: milestones.length ? "Checkpoints that prove you are on the path." : "Add 2–5 verifiable checkpoints.", cta: "Add milestone" },
    { key: "task", label: "Tasks", state: tasks.length === 0 ? "empty" : openTasks === 0 ? "done" : "active",
      metric: tasks.length ? `${openTasks} open` : "None",
      hint: tasks.length ? "Concrete actions under each milestone." : "Break the first milestone into actions under 60 minutes.", cta: "Add task" },
    { key: "execution", label: "Execution", state: tasks.length === 0 ? "empty" : overdue > 0 ? "attention" : completedTasks === tasks.length ? "done" : "active",
      metric: tasks.length ? `${completedTasks}/${tasks.length} done` : " - ",
      hint: overdue > 0 ? `${overdue} overdue task${overdue === 1 ? " needs" : "s need"} a decision.` : "Completion of tasks is activity, not proof of outcome.", cta: overdue > 0 ? "Review overdue" : "Open tasks" },
    { key: "evidence", label: "Evidence", state: input.evidenceCount === 0 ? "empty" : "done",
      metric: input.evidenceCount ? `${input.evidenceCount} item${input.evidenceCount === 1 ? "" : "s"}` : "None",
      hint: input.evidenceCount ? "Measured values, links and notes that support progress." : "Record the first measurement or proof.", cta: "Log evidence" },
    { key: "progress", label: "Progress", state: input.checkinCount === 0 && input.evidenceCount === 0 ? "empty" : "active",
      metric: input.checkinStreak ? `${input.checkinStreak}-day streak` : `${input.checkinCount} check-in${input.checkinCount === 1 ? "" : "s"}`,
      hint: "Measured outcome plus daily check-ins.", cta: "Check in today" },
    { key: "review", label: "AI review", state: input.reviewCount > 0 ? "done" : "empty",
      metric: input.reviewCount ? `${input.reviewCount} review${input.reviewCount === 1 ? "" : "s"}` : "None yet",
      hint: "Weekly review and coach analysis of this goal.", cta: "Ask the coach" },
    { key: "recovery", label: "Recovery", state: input.diagnosisHealthy === undefined ? "empty" : input.diagnosisHealthy ? "done" : "attention",
      metric: input.diagnosisHealthy === undefined ? "Checking" : input.diagnosisHealthy ? "Healthy" : "Needs action",
      hint: input.diagnosisHealthy === false ? "A recovery plan is available  -  preview before applying." : "No recovery needed right now.", cta: "Review recovery" },
    { key: "reminder", label: "Reminders", state: input.reminderCount > 0 ? "done" : "empty",
      metric: input.reminderCount ? `${input.reminderCount} set` : "None",
      hint: input.reminderCount ? "Scheduled nudges tied to this goal." : "Schedule a nudge so the plan survives busy days.", cta: "Add reminder" },
  ];
  return stages;
}

/** The single most useful next step: attention items first, then the earliest empty stage in lifecycle order. */
export function nextLifecycleStep(stages: Stage[], goalStatus: string): Stage | undefined {
  if (["completed", "archived", "cancelled"].includes(goalStatus)) return undefined;
  return stages.find((s) => s.state === "attention") ?? stages.find((s) => s.state === "empty");
}

export function lifecycleCompletion(stages: Stage[]): number {
  return Math.round((stages.filter((s) => s.state === "done").length / stages.length) * 100);
}
