export type CloudGoalForm = {
  title: string;
  description: string;
  categoryId: string;
  motivation: string;
  outcome: string;
  metric: string;
  unit: string;
  currentValue: string;
  targetValue: string;
  startDate: string;
  targetDate: string;
  priority: "low" | "medium" | "high" | "critical";
};

export function validIsoDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const date = new Date(`${value}T12:00:00.000Z`);
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

export type CloudGoalFormContext = {
  /** Target date (YYYY-MM-DD) already stored on the server record being edited, if any. */
  originalTargetDate?: string;
};

export function validateCloudGoalForm(form: CloudGoalForm, context: CloudGoalFormContext = {}): string | null {
  if (form.title.trim().length < 3) return "Goal title must contain at least 3 characters.";
  if (form.title.trim().length > 200) return "Goal title cannot exceed 200 characters.";
  if (!form.description.trim()) return "Add a short description before saving this cloud goal.";
  if (form.description.trim().length > 5000) return "Description cannot exceed 5,000 characters.";
  if (!form.categoryId.trim()) return "Enter a goal category.";
  if (form.categoryId.trim().length > 100) return "Category cannot exceed 100 characters.";
  if (form.motivation.length > 2000) return "Motivation cannot exceed 2,000 characters.";
  if (!form.outcome.trim()) return "Describe the observable outcome you want to achieve.";
  if (!validIsoDate(form.startDate)) return "Choose a valid start date.";
  if (form.targetDate && !validIsoDate(form.targetDate)) return "Choose a valid target date.";
  if (form.targetDate && form.targetDate < form.startDate) return "Target date cannot be earlier than the start date.";
  // The server applies partial updates with $set and has no way to unset a field, so an
  // emptied target date would be silently ignored. Say so instead of pretending it was cleared.
  if (context.originalTargetDate && !form.targetDate) return "A target date cannot be removed once it is set. Choose a new date instead.";
  const values = [form.currentValue, form.targetValue].filter((v) => v.trim() !== "");
  if (values.some((v) => !Number.isFinite(Number(v)))) return "Current and target measurements must be valid numbers.";
  return null;
}

export function toCloudGoalPayload(form: CloudGoalForm, options: { editing?: boolean } = {}) {
  return {
    title: form.title.trim(),
    description: form.description.trim(),
    categoryId: form.categoryId.trim(),
    // On edit, an emptied "why it matters" must be sent as "" or the server keeps the old text.
    ...(form.motivation.trim() ? { motivation: form.motivation.trim() } : options.editing ? { motivation: "" } : {}),
    outcome: {
      description: form.outcome.trim(),
      ...(form.metric.trim() ? { metric: form.metric.trim() } : {}),
      ...(form.unit.trim() ? { unit: form.unit.trim() } : {}),
      ...(form.currentValue.trim() ? { currentValue: Number(form.currentValue) } : {}),
      ...(form.targetValue.trim() ? { targetValue: Number(form.targetValue) } : {}),
    },
    startDate: new Date(`${form.startDate}T12:00:00`).toISOString(),
    ...(form.targetDate ? { targetDate: new Date(`${form.targetDate}T12:00:00`).toISOString() } : {}),
    priority: form.priority,
  };
}

export function emptyCloudGoalForm(today = new Date()): CloudGoalForm {
  const date = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;
  return { title: "", description: "", categoryId: "personal", motivation: "", outcome: "", metric: "", unit: "", currentValue: "", targetValue: "", startDate: date, targetDate: "", priority: "medium" };
}

const FIELD_LABELS: Record<string, string> = {
  title: "Goal title", description: "Description", categoryId: "Category", motivation: "Why it matters",
  "outcome.description": "Observable outcome", "outcome.metric": "Metric", "outcome.unit": "Unit",
  "outcome.currentValue": "Current value", "outcome.targetValue": "Target value",
  startDate: "Start date", targetDate: "Target date", priority: "Priority",
};

/** Turns a failed cloud-goal request into a sentence a person can act on. */
export function describeCloudGoalError(error: unknown, fallback = "Something went wrong. Please try again."): string {
  const e = error as { message?: unknown; detail?: unknown } | null | undefined;
  const code = typeof e?.message === "string" ? e.message : "";
  if (!code) return fallback;
  if (code.includes("STALE_GOAL_VERSION") || code.includes("GOAL_CHANGED_RETRY")) {
    return "This goal changed on another device. Close this form, refresh the list, then reopen it before editing again. Your unsaved values are still here.";
  }
  if (code.includes("VALIDATION_ERROR")) {
    try {
      const issues = JSON.parse(String(e?.detail ?? "[]")) as Array<{ path?: Array<string | number>; message?: string }>;
      const lines = issues.filter((i) => i && typeof i.message === "string").slice(0, 3).map((i) => {
        const key = (i.path ?? []).join(".");
        return `${FIELD_LABELS[key] ?? (key || "A field")}: ${i.message}`;
      });
      if (lines.length) return lines.join(" ");
    } catch { /* fall through to the generic wording */ }
    return "Some fields were not accepted by the server. Check the values and try again.";
  }
  if (code.includes("GOAL_NOT_FOUND")) return "This goal no longer exists. Refresh the list.";
  if (code.includes("RATE_LIMIT") || code.includes("TOO_MANY")) return "Too many requests. Wait a moment and try again.";
  if (/network request failed|failed to fetch|network error/i.test(code)) return "Could not reach the server. Check your connection and try again.";
  if (code === "REQUEST_FAILED" || code === "INTERNAL_ERROR") return fallback;
  return code;
}
