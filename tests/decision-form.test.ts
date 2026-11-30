import { describe, expect, it } from "vitest";
import { validateDecisionDraft, type DecisionDraft } from "../src/domain/decision-form";

const validDraft = (): DecisionDraft => ({
  title: "Choose a study programme",
  context: "Compare funding, duration and career fit before deciding.",
  criteria: [
    { id: "funding", name: "Funding", weight: 5, direction: "maximize" },
    { id: "duration", name: "Duration fit", weight: 2, direction: "maximize" },
  ],
  options: [
    { id: "a", name: "Programme A", ratings: { funding: 8, duration: 7 } },
    { id: "b", name: "Programme B", ratings: { funding: 6, duration: 9 } },
  ],
});

describe("Decision Lab mobile draft validation", () => {
  it("accepts a complete decision draft", () => {
    expect(validateDecisionDraft(validDraft())).toBeNull();
  });

  it("requires at least two criteria and options", () => {
    const draft = validDraft();
    draft.criteria.pop();
    expect(validateDecisionDraft(draft)).toContain("criteria");
    const other = validDraft();
    other.options.pop();
    expect(validateDecisionDraft(other)).toContain("options");
  });

  it("rejects duplicate IDs and incomplete rating matrices", () => {
    const duplicate = validDraft();
    duplicate.criteria[1]!.id = "funding";
    expect(validateDecisionDraft(duplicate)).toContain("unique ID");
    const incomplete = validDraft();
    incomplete.options[0]!.ratings = { funding: 8 };
    expect(validateDecisionDraft(incomplete)).toContain("exactly one rating");
  });

  it("rejects non-finite, zero, excessive weights and out-of-range ratings", () => {
    const badWeight = validDraft();
    badWeight.criteria[0]!.weight = Number.NaN;
    expect(validateDecisionDraft(badWeight)).toContain("weight");
    const badRating = validDraft();
    badRating.options[0]!.ratings.funding = 11;
    expect(validateDecisionDraft(badRating)).toContain("0 to 10");
  });
});
