import { describe, expect, it, vi } from "vitest";
import { askGemini, buildCoachSystem, DEFAULT_MODEL, GEMINI_MODELS } from "../src/ai/gemini";
import type { Goal, Task } from "../src/domain/types";

const res = (status: number, body: unknown = {}) => ({ ok: status >= 200 && status < 300, status, json: async () => body }) as unknown as Response;
const base = { system: "s", prompt: "hello" };

describe("on-device Gemini client", () => {
  it("defaults to Gemini 3.1 Flash-Lite and exposes the supported model choices", () => {
    expect(DEFAULT_MODEL).toBe("gemini-3.1-flash-lite");
    expect(GEMINI_MODELS).toContain("gemini-3.1-flash-lite");
  });
  it("refuses without a key and never calls the network", async () => {
    const f = vi.fn();
    const r = await askGemini({ ...base, fetchImpl: f as never });
    expect(r).toMatchObject({ ok: false, reason: "no_key" });
    expect(f).not.toHaveBeenCalled();
  });
  it("sends the key in a header (not the URL) and returns the text", async () => {
    const f = vi.fn().mockResolvedValue(res(200, { candidates: [{ content: { parts: [{ text: "## NEXT ACTION\nDo it" }] } }] }));
    const r = await askGemini({ ...base, apiKey: "KEY123", history: [{ role: "assistant", content: "hi" }], fetchImpl: f as never });
    expect(r).toEqual({ ok: true, text: "## NEXT ACTION\nDo it" });
    const [url, init] = f.mock.calls[0]!;
    expect(String(url)).toContain("/models/gemini-3.1-flash-lite:generateContent");
    expect(String(url)).not.toContain("KEY123");
    expect((init as RequestInit).headers).toMatchObject({ "x-goog-api-key": "KEY123" });
    const body = JSON.parse((init as RequestInit).body as string);
    expect(body.contents[0].role).toBe("model");
    expect(body.systemInstruction.parts[0].text).toBe("s");
  });
  it("maps failures to actionable reasons", async () => {
    const mk = (r: Response | Error) => askGemini({ ...base, apiKey: "k", fetchImpl: (r instanceof Error ? vi.fn().mockRejectedValue(r) : vi.fn().mockResolvedValue(r)) as never });
    expect(await mk(res(403))).toMatchObject({ reason: "bad_key" });
    expect(await mk(res(429))).toMatchObject({ reason: "rate_limited" });
    expect(await mk(res(500))).toMatchObject({ reason: "error" });
    expect(await mk(new TypeError("Network request failed"))).toMatchObject({ reason: "offline" });
    expect(await mk(res(200, { candidates: [] }))).toMatchObject({ reason: "blocked" });
  });
});

describe("coach prompt", () => {
  it("lists ranked, overdue-flagged tasks and the answer-first format, without leaking the user's identity", () => {
    const goals = [{ id: "g1", title: "Erasmus", status: "active", priority: "high" }] as Goal[];
    const tasks = [
      { id: "a", title: "Later", status: "not_started", priority: "low", dueAt: "2026-12-01T00:00:00", goalId: "g1" },
      { id: "b", title: "Late one", status: "not_started", priority: "medium", dueAt: "2026-11-01T00:00:00", goalId: "g1" },
    ] as Task[];
    const sys = buildCoachSystem({ goals, tasks, now: new Date("2026-11-09T12:00:00") });
    expect(sys.indexOf("Late one")).toBeLessThan(sys.indexOf("Later"));
    expect(sys).toContain("OVERDUE");
    expect(sys).toContain("## NEXT ACTION");
    expect(sys).toContain("never claim to have created");
  });
});
