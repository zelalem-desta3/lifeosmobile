import { mobileApi } from "../api/client";

type Prefs = { privacy?: { aiProviderConsent?: boolean } };
export async function getAiConsent(): Promise<boolean> {
  const p = await mobileApi.get<Prefs>("/users/me/preferences");
  return p?.privacy?.aiProviderConsent === true;
}
export async function setAiConsent(on: boolean): Promise<boolean> {
  const p = await mobileApi.patch<Prefs>("/users/me/preferences", { privacy: { aiProviderConsent: on } });
  return p?.privacy?.aiProviderConsent === true;
}

/** Turns server AI error codes into instructions a person can act on. */
export function friendlyAiError(e: unknown, fallback = "Something went wrong."): string {
  const code = e instanceof Error ? e.message : "";
  if (code.includes("AI_PROVIDER_CONSENT_REQUIRED")) return "AI data sharing is off. Open More > Cloud account, turn on \"Allow AI to read my goal data\", then try again.";
  if (code.includes("QUESTIONNAIRE_DRAFT_ALREADY_EXISTS")) return "A follow-up draft already exists for this questionnaire. Review and publish it on the web (Questionnaire Studio) before creating another.";
  if (code.includes("QUESTIONNAIRE_SESSION_NOT_FOUND")) return "This questionnaire session is no longer in progress.";
  if (code.includes("RATE_LIMIT") || (e as { status?: number })?.status === 429) return "Too many AI requests. Wait a minute and try again.";
  if (code.includes("AI_FOLLOWUP_TEMPLATE_INVALID") || code.includes("AI_FOLLOWUP_DUPLICATE_QUESTION")) return "The AI produced questions that did not pass validation. Try again.";
  const detail = (e as { detail?: string })?.detail;
  return detail ? `${code}: ${detail}` : code || fallback;
}
