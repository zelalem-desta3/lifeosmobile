import { describe, expect, it } from "vitest";
import { calculateFutureValue, validateScenario } from "../src/features/simulator";

describe("Future Simulator", () => {
  it("calculates zero-return contributions", () => {
    expect(calculateFutureValue(100, 10, 0, 2)).toBe(340);
  });
  it("compounds monthly contributions", () => {
    expect(calculateFutureValue(1000, 100, 6, 1)).toBeGreaterThan(2200);
  });
  it("rejects unsafe or invalid assumptions", () => {
    expect(validateScenario({ current: -1, monthly: 10, annualPercent: 5, years: 1 })).toMatch(/negative/i);
    expect(validateScenario({ current: 0, monthly: 10, annualPercent: 50, years: 1 })).toMatch(/0% and 30%/i);
    expect(validateScenario({ current: 0, monthly: 10, annualPercent: 5, years: 1.5 })).toMatch(/whole number/i);
  });
});
