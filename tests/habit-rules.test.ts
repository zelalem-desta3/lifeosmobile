import { describe, expect, it } from "vitest";
import { habitJourneyDay, habitJourneyProgress, isValidHabitTitle, FIVE_SECOND_START_COUNTDOWN_SECONDS, FIVE_MINUTE_ACTION_SECONDS, resolveHabitEntryValue } from "../src/domain/habit-rules";
/** Local-time date builder so these tests pass in every time zone. */
const at = (day: string, hour: number) => { const [y, m, d] = day.split("-").map(Number); return new Date(y, m - 1, d, hour); };

describe("habit journey rules", () => {
  it("resolves habit log values without assuming the planned target was achieved", () => {
    expect(resolveHabitEntryValue("checkbox", "")).toBe(1);
    expect(resolveHabitEntryValue("minutes", "", true)).toBe(5);
    expect(resolveHabitEntryValue("minutes", "8")).toBe(8);
    expect(resolveHabitEntryValue("count", "3")).toBe(3);
    expect(resolveHabitEntryValue("count", "")).toBeNull();
    expect(resolveHabitEntryValue("count", "-1")).toBeNull();
    expect(resolveHabitEntryValue("minutes", "abc")).toBeNull();
  });
  it("uses a five-second launch countdown and a five-minute minimum-action timer", () => {
    expect(FIVE_SECOND_START_COUNTDOWN_SECONDS).toBe(5);
    expect(FIVE_MINUTE_ACTION_SECONDS).toBe(300);
  });
  it("counts the start date as day one and advances by local calendar day", () => {
    expect(habitJourneyDay(at("2026-11-01", 12).toISOString(), at("2026-11-01", 9))).toBe(1);
    expect(habitJourneyDay(at("2026-11-01", 12).toISOString(), at("2026-11-02", 9))).toBe(2);
  });
  it("recognizes the 42-day milestone exactly", () => {
    expect(habitJourneyProgress(at("2026-09-09", 12).toISOString(), 42, at("2026-10-20", 9))).toMatchObject({ day: 42, elapsedDays: 42, percent: 100, complete: true });
  });
  it("recognizes the 63-day milestone exactly", () => {
    expect(habitJourneyProgress(at("2026-08-09", 12).toISOString(), 63, at("2026-10-10", 9))).toMatchObject({ day: 63, elapsedDays: 63, percent: 100, complete: true });
  });
  it("does not produce day zero for a future start date", () => {
    expect(habitJourneyDay(at("2026-11-20", 12).toISOString(), at("2026-11-10", 9))).toBe(1);
  });
  it("caps journey progress at the selected 21, 42, or 63 day milestone", () => {
    expect(habitJourneyProgress(at("2026-10-20", 12).toISOString(), 21, at("2026-11-10", 9))).toMatchObject({ day: 21, elapsedDays: 22, journeyDays: 21, percent: 100, complete: true });
    expect(habitJourneyProgress(at("2026-11-01", 12).toISOString(), 63, at("2026-11-10", 9))).toMatchObject({ day: 10, percent: 16, complete: false });
  });
  it("validates trimmed habit names at both boundaries", () => {
    expect(isValidHabitTitle("  Read  ")).toBe(true);
    expect(isValidHabitTitle(" ")).toBe(false);
    expect(isValidHabitTitle("a")).toBe(false);
    expect(isValidHabitTitle("a".repeat(121))).toBe(false);
  });
});
