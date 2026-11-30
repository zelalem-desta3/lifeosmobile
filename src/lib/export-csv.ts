import * as FileSystem from "expo-file-system";
import * as Sharing from "expo-sharing";
import type { Evidence, Goal, Habit, HabitLog, Task } from "../domain/types";

/** RFC 4180 field quoting, plus a guard so spreadsheets never run a cell as a formula. */
export function csvCell(v: unknown): string {
  let s = v === undefined || v === null ? "" : String(v);
  if (typeof v !== "number" && /^[=+\-@\t\r]/.test(s)) s = `'${s}`; // real numbers (e.g. -5) are not formulas
  return /[",\r\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}
const line = (cells: unknown[]) => cells.map(csvCell).join(",");
const day = (t?: number) => (t ? new Date(t).toISOString().slice(0, 10) : "");

export type ExportInput = { goals: Goal[]; evidence: Evidence[]; tasks: Task[]; habits: Habit[]; habitLogs: HabitLog[] };

export function buildProgressCsv(i: ExportInput): string {
  const goalTitle = new Map(i.goals.map((g) => [g.id, g.title]));
  const habitTitle = new Map(i.habits.map((h) => [h.id, h.title]));
  const rows: string[] = [line(["type", "title", "goal", "status_or_value", "date"])];
  for (const g of i.goals) rows.push(line(["goal", g.title, "", g.status, g.targetDate ?? ""]));
  for (const t of i.tasks) rows.push(line(["task", t.title, goalTitle.get(t.goalId ?? "") ?? "", t.status, t.completedAt ? day(t.completedAt) : t.dueAt ?? ""]));
  for (const e of i.evidence) rows.push(line(["evidence", "", goalTitle.get(e.goalId) ?? "", e.value ?? "", day(e.createdAt)]));
  for (const l of i.habitLogs) rows.push(line(["habit_checkin", habitTitle.get(l.habitId) ?? "", "", l.value ?? "done", l.dateKey]));
  return rows.join("\r\n") + "\r\n";
}

export async function exportProgressCsv(i: ExportInput): Promise<string> {
  const path = `${FileSystem.cacheDirectory}lifeos-progress-${new Date().toISOString().slice(0, 10)}.csv`;
  await FileSystem.writeAsStringAsync(path, buildProgressCsv(i));
  if (!(await Sharing.isAvailableAsync())) return `Saved to ${path}`;
  await Sharing.shareAsync(path, { mimeType: "text/csv", dialogTitle: "Export LIFEOS progress" });
  return "Export ready.";
}
