import { describe, expect, it, vi } from "vitest";
vi.mock("expo-file-system", () => ({ cacheDirectory: "/tmp/", writeAsStringAsync: async () => undefined }));
vi.mock("expo-sharing", () => ({ isAvailableAsync: async () => false, shareAsync: async () => undefined }));
import { dueTime, isOverdue, rankOpenTasks } from "../src/domain/logic";
import { csvCell } from "../src/lib/export-csv";
import type { Task } from "../src/domain/types";

const task = (o: Partial<Task>): Task => ({ id: "t", title: "x", status: "not_started", priority: "medium", createdAt: 0, updatedAt: 0, ...o } as Task);

describe("due dates are calendar days in the person's own time zone", () => {
  it("parses a plain day as local midnight, not UTC", () => {
    const t = dueTime("2026-11-15"); const d = new Date(t);
    expect([d.getFullYear(), d.getMonth(), d.getDate(), d.getHours()]).toEqual([2026, 10, 15, 0]);
  });
  it("a task due today is not overdue today, but is overdue tomorrow", () => {
    const today = new Date(2026, 10, 15, 9, 30); const tomorrow = new Date(2026, 10, 16, 0, 5);
    expect(isOverdue(task({ dueAt: "2026-11-15" }), today)).toBe(false);
    expect(isOverdue(task({ dueAt: "2026-11-15" }), new Date(2026, 10, 15, 23, 59))).toBe(false);
    expect(isOverdue(task({ dueAt: "2026-11-15" }), tomorrow)).toBe(true);
  });
  it("still understands full ISO timestamps and sorts by real due day", () => {
    expect(dueTime("2026-11-15T17:00:00.000Z")).toBe(new Date("2026-11-15T17:00:00.000Z").getTime());
    const a = task({ id: "a", dueAt: "2026-11-20" }), b = task({ id: "b", dueAt: "2026-11-18" });
    expect(rankOpenTasks([a, b], new Date(2026, 10, 15)).map((t) => t.id)).toEqual(["b", "a"]);
  });
});
describe("csv", () => {
  it("keeps negative numbers as numbers but still defuses text that starts like a formula", () => {
    expect(csvCell(-5)).toBe("-5");
    expect(csvCell("=SUM(A1)")).toBe("'=SUM(A1)");
    expect(csvCell("-cmd")).toBe("'-cmd");
    expect(csvCell('a,"b"')).toBe('"a,""b"""');
  });
});
