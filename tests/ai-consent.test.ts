import { describe, expect, it, vi } from "vitest";
vi.mock("../src/api/client", () => ({ mobileApi: { get: async () => ({ privacy: { aiProviderConsent: true } }), patch: async (_p: string, b: any) => ({ privacy: b.privacy }) } }));
import { friendlyAiError, getAiConsent, setAiConsent } from "../src/lib/ai-consent";

describe("AI consent", () => {
  it("reads and writes the preference through the same endpoint the web uses", async () => {
    expect(await getAiConsent()).toBe(true);
    expect(await setAiConsent(false)).toBe(false);
  });
  it("tells the person what to do for the consent error", () => {
    expect(friendlyAiError(new Error("AI_PROVIDER_CONSENT_REQUIRED"))).toMatch(/Cloud account.*Allow AI/);
    expect(friendlyAiError(new Error("QUESTIONNAIRE_DRAFT_ALREADY_EXISTS"))).toMatch(/publish it on the web/);
    expect(friendlyAiError(Object.assign(new Error("X"), { status: 429 }))).toMatch(/Too many/);
    expect(friendlyAiError(Object.assign(new Error("BAD"), { detail: "why" }))).toBe("BAD: why");
  });
});
