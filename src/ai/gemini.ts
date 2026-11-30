import { rankOpenTasks, isOverdue } from "../domain/logic";
import type { CoachMessage, Goal, Task } from "../domain/types";

/**
 * Gemini models exposed by the mobile app. Keep this list explicit so the UI
 * cannot accidentally submit arbitrary model identifiers from local metadata.
 */
export const GEMINI_MODELS = [
  "gemini-3.1-flash-lite",
  "gemini-2.5-flash",
  "gemini-2.5-flash-lite",
  "gemini-2.5-pro",
] as const;

export type GeminiModel = (typeof GEMINI_MODELS)[number];
export const DEFAULT_MODEL: GeminiModel = "gemini-3.1-flash-lite";

export function isGeminiModel(value: string): value is GeminiModel {
  return (GEMINI_MODELS as readonly string[]).includes(value);
}

export type AskResult =
  | { ok: true; text: string }
  | { ok: false; reason: "no_key" | "offline" | "bad_key" | "rate_limited" | "blocked" | "error"; message: string };

export const COACH_REPLY_FORMAT = `Answer first. Use exactly these markdown sections, in this order, omitting any that do not apply:
## NEXT ACTION
One concrete action that fits in the stated time. No options unless the data is genuinely ambiguous.
## ESTIMATED EFFORT
A realistic duration.
## LIFEOS DATA
2-4 short bullets citing ONLY facts from the data below (task titles, priorities, due dates, overdue flags).
## ASSUMPTION
Only if you had to assume something; state it plainly and do not guess the user's feelings.
## ALTERNATIVE
Only if a genuinely different option exists.
## QUESTION
At most one short question, only if the answer would change your advice.`;

export const COACH_SAFETY_RULES = `Rules: you only advise. You never claim to have created, changed, completed or scheduled anything; the user does that in the app. Never invent tasks, deadlines or facts that are not in the data. If asked for medical, legal or financial decisions, give general information and suggest a qualified professional. If the user seems in crisis, respond with care and encourage contacting local emergency services or a trusted person.`;

export function buildCoachSystem(data: { goals: Goal[]; tasks: Task[]; now?: Date; extra?: string }): string {
  const now = data.now ?? new Date();
  const ranked = rankOpenTasks(data.tasks, now).slice(0, 12);
  const goalTitle = (id?: string) => data.goals.find((g) => g.id === id)?.title ?? "no goal";
  const lines = ranked.map((t, i) => `${i + 1}. "${t.title}"  -  priority ${t.priority}${t.dueAt ? `, due ${t.dueAt.slice(0, 10)}` : ", no due date"}${isOverdue(t, now) ? ", OVERDUE" : ""}${t.estimatedMinutes ? `, ~${t.estimatedMinutes} min` : ""} (goal: ${goalTitle(t.goalId)})`);
  const goals = data.goals.filter((g) => g.status === "active").slice(0, 8).map((g) => `- "${g.title}" (${g.priority}${g.targetDate ? `, target ${g.targetDate.slice(0, 10)}` : ""})`);
  return [
    "You are the LIFEOS coach: practical, warm, concise.",
    `Today is ${now.toISOString().slice(0, 10)}.`,
    COACH_REPLY_FORMAT, COACH_SAFETY_RULES,
    "USER DATA (ranked: overdue first, then priority, then nearest due date):",
    lines.length ? lines.join("\n") : "No open tasks.",
    goals.length ? `Active goals:\n${goals.join("\n")}` : "No active goals.",
    data.extra ?? "",
  ].filter(Boolean).join("\n\n");
}

type Fetch = typeof fetch;

/** Direct, on-device Gemini call. The key never leaves the phone except in the request to Google. */
export async function askGemini(opts: {
  apiKey?: string; system: string; history?: Array<Pick<CoachMessage, "role" | "content">>; prompt: string;
  model?: string; fetchImpl?: Fetch; timeoutMs?: number;
}): Promise<AskResult> {
  if (!opts.apiKey?.trim()) return { ok: false, reason: "no_key", message: "Add your Gemini API key in Settings to use the coach." };
  const requestedModel = opts.model ?? DEFAULT_MODEL;
  const model = isGeminiModel(requestedModel) ? requestedModel : DEFAULT_MODEL;
  const doFetch = opts.fetchImpl ?? fetch;
  const contents = [
    ...(opts.history ?? []).slice(-10).map((m) => ({ role: m.role === "assistant" ? "model" : "user", parts: [{ text: m.content.slice(0, 4000) }] })),
    { role: "user", parts: [{ text: opts.prompt.slice(0, 4000) }] },
  ];
  const ctrl = typeof AbortController !== "undefined" ? new AbortController() : undefined;
  const timer = ctrl ? setTimeout(() => ctrl.abort(), opts.timeoutMs ?? 30_000) : undefined;
  try {
    const res = await doFetch(`https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`, {
      method: "POST", signal: ctrl?.signal,
      headers: { "content-type": "application/json", "x-goog-api-key": opts.apiKey.trim() },
      body: JSON.stringify({ systemInstruction: { parts: [{ text: opts.system }] }, contents, generationConfig: { temperature: 0.5, maxOutputTokens: 900 } }),
    });
    if (res.status === 400 || res.status === 401 || res.status === 403) return { ok: false, reason: "bad_key", message: "Gemini rejected the key. Check it in Settings." };
    if (res.status === 429) return { ok: false, reason: "rate_limited", message: "Gemini is rate limiting this key. Try again in a minute." };
    if (!res.ok) return { ok: false, reason: "error", message: `Gemini returned an error (${res.status}).` };
    const json = (await res.json()) as { candidates?: Array<{ content?: { parts?: Array<{ text?: string }> }; finishReason?: string }>; promptFeedback?: { blockReason?: string } };
    const text = json.candidates?.[0]?.content?.parts?.map((p) => p.text ?? "").join("").trim();
    if (!text) return { ok: false, reason: "blocked", message: json.promptFeedback?.blockReason ? "Gemini declined to answer that." : "Gemini returned an empty answer. Try rephrasing." };
    return { ok: true, text };
  } catch (e) {
    const aborted = e instanceof Error && e.name === "AbortError";
    return { ok: false, reason: "offline", message: aborted ? "Gemini took too long. Your question is saved and can be sent again." : "You appear to be offline. Your question is saved and can be sent when you are back online." };
  } finally { if (timer) clearTimeout(timer); }
}
