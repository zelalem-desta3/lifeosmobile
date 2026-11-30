import { describe, expect, it } from "vitest";
import { describeCloudGoalError, emptyCloudGoalForm, toCloudGoalPayload, validIsoDate, validateCloudGoalForm } from "../src/domain/cloud-goal-form";

describe("cloud goal form contract", () => {
  it("requires server-required title, description, category, outcome and start date", () => {
    const form = emptyCloudGoalForm(new Date("2026-11-10T08:00:00Z"));
    expect(validateCloudGoalForm(form)).toContain("title");
    expect(validateCloudGoalForm({ ...form, title: "Build platform" })).toContain("description");
    expect(validateCloudGoalForm({ ...form, title: "Build platform", description: "A measurable project" })).toContain("outcome");
    expect(validateCloudGoalForm({ ...form, title: "Build platform", description: "A measurable project", outcome: "Launch beta" })).toBeNull();
  });
  it("rejects impossible dates and target dates before start", () => {
    expect(validIsoDate("2026-02-30")).toBe(false);
    const form = { ...emptyCloudGoalForm(new Date("2026-11-10T08:00:00Z")), title: "Build platform", description: "A measurable project", outcome: "Launch beta", startDate: "2026-11-10", targetDate: "2026-11-09" };
    expect(validateCloudGoalForm(form)).toContain("earlier");
  });
  it("maps optional numeric values to numbers and omits empty fields", () => {
    const form = { ...emptyCloudGoalForm(new Date("2026-11-10T08:00:00Z")), title: "Build platform", description: "A measurable project", outcome: "Launch beta", currentValue: "2.5", targetValue: "10", metric: "features", unit: "items" };
    const payload = toCloudGoalPayload(form);
    expect(payload.outcome.currentValue).toBe(2.5);
    expect(payload.outcome.targetValue).toBe(10);
    expect(payload.outcome.metric).toBe("features");
    expect(payload).not.toHaveProperty("motivation");
    expect(payload).not.toHaveProperty("targetDate");
  });

  const base = () => ({ ...emptyCloudGoalForm(new Date("2026-11-10T08:00:00Z")), title: "Build platform", description: "A measurable project", outcome: "Launch beta" });

  it("sends an empty motivation on edit so the server actually clears it, but still omits it on create", () => {
    expect(toCloudGoalPayload(base(), { editing: true })).toHaveProperty("motivation", "");
    expect(toCloudGoalPayload(base())).not.toHaveProperty("motivation");
    expect(toCloudGoalPayload({ ...base(), motivation: " keep me " }, { editing: true }).motivation).toBe("keep me");
  });

  it("refuses to silently drop an existing target date because the server cannot unset it", () => {
    expect(validateCloudGoalForm(base(), { originalTargetDate: "2027-01-01" })).toContain("cannot be removed");
    expect(validateCloudGoalForm({ ...base(), targetDate: "2027-02-01" }, { originalTargetDate: "2027-01-01" })).toBeNull();
    expect(validateCloudGoalForm(base(), { originalTargetDate: "" })).toBeNull();
  });
});

describe("cloud goal error messages", () => {
  const zod = JSON.stringify([{ code: "too_small", path: ["title"], message: "String must contain at least 3 character(s)" }, { path: ["outcome", "description"], message: "Required" }]);
  it("explains server validation failures field by field instead of showing a bare code", () => {
    const err = Object.assign(new Error("VALIDATION_ERROR"), { detail: zod });
    expect(describeCloudGoalError(err)).toBe("Goal title: String must contain at least 3 character(s) Observable outcome: Required");
    expect(describeCloudGoalError(Object.assign(new Error("VALIDATION_ERROR"), { detail: "not json" }))).toContain("not accepted");
  });
  it("keeps the version-conflict guidance and translates offline and missing-goal failures", () => {
    expect(describeCloudGoalError(new Error("STALE_GOAL_VERSION"))).toContain("changed on another device");
    expect(describeCloudGoalError(new Error("GOAL_CHANGED_RETRY"))).toContain("changed on another device");
    expect(describeCloudGoalError(new TypeError("Network request failed"))).toContain("Could not reach the server");
    expect(describeCloudGoalError(new Error("GOAL_NOT_FOUND"))).toContain("no longer exists");
    expect(describeCloudGoalError(new Error("REQUEST_FAILED"), "Could not save this goal.")).toBe("Could not save this goal.");
  });
  it("passes authentication messages through untouched", () => {
    expect(describeCloudGoalError(new Error("AUTH_SESSION_EXPIRED: Your LIFEOS session has expired. Sign in again."))).toContain("Sign in again");
    expect(describeCloudGoalError("weird", "fallback")).toBe("fallback");
  });
});
