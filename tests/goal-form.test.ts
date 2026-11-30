import { describe, expect, it } from "vitest";
import { isValidGoalDate, validateGoalEdit } from "../src/domain/goal-form";

const valid = { title: "Learn Spanish", description: "Reach conversational level", motivation: "Travel", targetDate: "2027-06-26", currentValue: "2", targetValue: "8" };

describe("mobile goal edit validation", () => {
  it("accepts a complete goal edit", () => expect(validateGoalEdit(valid)).toBeNull());
  it("rejects a short title", () => expect(validateGoalEdit({ ...valid, title: "No" })).toMatch(/3 characters/));
  it("rejects malformed and impossible calendar dates", () => {
    expect(isValidGoalDate("2027-02-29")).toBe(false);
    expect(isValidGoalDate("2028-02-29")).toBe(true);
    expect(isValidGoalDate("26 June")).toBe(false);
    expect(isValidGoalDate("2026-13-01")).toBe(false);
    expect(isValidGoalDate("2026-11-15")).toBe(true);
  });
  it("rejects non-numeric measurements", () => expect(validateGoalEdit({ ...valid, currentValue: "many" })).toMatch(/valid numbers/));
  it("rejects a target below the current measurement", () => expect(validateGoalEdit({ ...valid, currentValue: "9", targetValue: "8" })).toMatch(/cannot be lower/));
  it("allows an empty optional target date and measurements", () => expect(validateGoalEdit({ ...valid, targetDate: "", currentValue: "", targetValue: "" })).toBeNull());
});
