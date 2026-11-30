import { describe, expect, it } from "vitest";
import { parseNaturalDate } from "../src/domain/natural-date";

describe("parseNaturalDate", () => {
  const now = new Date(2026, 10, 10, 12, 0, 0);
  it("resolves relative day phrases", () => {
    expect(parseNaturalDate("today", now)).toBe("2026-11-10");
    expect(parseNaturalDate("tomorrow", now)).toBe("2026-11-11");
    expect(parseNaturalDate("yesterday", now)).toBe("2026-11-09");
  });
  it("resolves relative week and year phrases", () => {
    expect(parseNaturalDate("next week", now)).toBe("2026-11-17");
    expect(parseNaturalDate("next year", now)).toBe("2027-11-10");
  });
  it("resolves day-month phrases into the next occurrence", () => {
    expect(parseNaturalDate("26-june", now)).toBe("2027-06-26");
    expect(parseNaturalDate("13 march", now)).toBe("2027-03-13");
  });
  it("rejects invalid or ambiguous values", () => {
    expect(parseNaturalDate("31 February", now)).toBeNull();
    expect(parseNaturalDate("soon", now)).toBeNull();
  });
});
