import { describe, expect, it } from "vitest";
import { vi } from "vitest";
vi.mock("expo-file-system", () => ({ cacheDirectory: "/tmp/", writeAsStringAsync: async () => undefined }));
vi.mock("expo-sharing", () => ({ isAvailableAsync: async () => false, shareAsync: async () => undefined }));
import { burnUpGeometry, heatCellSize, trendGeometry, type Box } from "../src/domain/chart-geometry";
import { csvCell, buildProgressCsv } from "../src/lib/export-csv";
import type { BurnUp } from "../src/domain/insights";

const DAY = 86_400_000;
const box: Box = { w: 300, h: 170, padL: 30, padR: 10, padT: 10, padB: 20 };
const burn = { mode: "outcome", status: "behind", label: "x", start: 0, end: 10 * DAY, planned: [{ t: 0, v: 0 }, { t: 10 * DAY, v: 1 }], actual: [{ t: 0, v: 0 }, { t: 5 * DAY, v: 0.25 }], actualNow: 0.25, expectedNow: 0.5 } as unknown as BurnUp;

describe("chart geometry", () => {
  it("maps time and progress into the plot area", () => {
    const g = burnUpGeometry(burn, 5 * DAY, box);
    expect(g.nowX).toBeCloseTo(30 + 0.5 * 260, 0);
    expect(g.head).toEqual({ x: 160, y: 150 - 0.25 * 140 });
    expect(g.planned.startsWith("M30 150")).toBe(true);
    expect(g.yTicks.map((t) => t.label)).toEqual(["0%", "50%", "100%"]);
    expect(g.area.endsWith("Z")).toBe(true);
  });
  it("clamps values outside 0..1 and tolerates empty data", () => {
    const over = { ...burn, actual: [{ t: 0, v: 3 }] } as BurnUp;
    expect(burnUpGeometry(over, 0, box).head!.y).toBe(10);
    const empty = burnUpGeometry({ ...burn, actual: [], planned: [] } as BurnUp, 0, box);
    expect(empty).toMatchObject({ actual: "", planned: "", area: "", head: null });
  });
  it("scales trend series on one axis and handles a single bucket", () => {
    const g = trendGeometry([[0, 4, 8], [1, 1, 1]], ["a", "b", "c"], box);
    expect(g.max).toBe(8);
    expect(g.dots[0][2].y).toBe(10);
    expect(trendGeometry([[0]], ["a"], box).dots[0][0].x).toBe(160);
    expect(trendGeometry([[0, 0]], ["a", "b"], box).max).toBe(1);
  });
  it("fits the heatmap to the width", () => {
    const cell = heatCellSize(300, 17, 3);
    expect(cell * 17 + 3 * 16).toBeLessThanOrEqual(300);
    expect(heatCellSize(10, 17, 3)).toBe(6);
  });
});

describe("csv export", () => {
  it("quotes, escapes and neutralises formulas", () => {
    expect(csvCell('a,"b"')).toBe('"a,""b"""');
    expect(csvCell("=SUM(A1)")).toBe("'=SUM(A1)");
    expect(csvCell(undefined)).toBe("");
    expect(csvCell(0)).toBe("0");
  });
  it("writes a header and one row per record", () => {
    const csv = buildProgressCsv({ goals: [{ id: "g", title: "Run", status: "active" } as never], tasks: [{ id: "t", title: "Long, run", goalId: "g", status: "completed", completedAt: Date.UTC(2026, 10, 3) } as never], evidence: [], habits: [{ id: "h", title: "Read" } as never], habitLogs: [{ habitId: "h", dateKey: "2026-11-03" } as never] });
    const lines = csv.trim().split("\r\n");
    expect(lines[0]).toBe("type,title,goal,status_or_value,date");
    expect(lines).toContain('task,"Long, run",Run,completed,2026-11-03');
    expect(lines).toContain("habit_checkin,Read,,done,2026-11-03");
  });
});

import { shouldRelock } from "../src/lib/app-lock";
vi.mock("expo-secure-store", () => ({ getItemAsync: async () => null, setItemAsync: async () => undefined }));
vi.mock("expo-local-authentication", () => ({}));
describe("app lock rule", () => {
  it("relocks only after the grace period away", () => {
    expect(shouldRelock(null, 100000)).toBe(false);
    expect(shouldRelock(0, 20000)).toBe(false);
    expect(shouldRelock(0, 31000)).toBe(true);
  });
});
