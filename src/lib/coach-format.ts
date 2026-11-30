/**
 * Splits an AI Coach reply into LIFEOS' labelled sections so the UI can show an
 * answer-first "Do this next" card instead of a wall of markdown.
 *
 * Recognised labels (case-insensitive; as `## LABEL`, `**LABEL**`, `**LABEL:** text`
 * or `LABEL:`):
 *   NEXT ACTION · LIFEOS DATA / WHY · ASSUMPTION(S) · PROPOSAL(S) / ALTERNATIVE(S) /
 *   OPTIONS · ESTIMATED EFFORT · QUESTION
 * Replies without any label are returned as a plain `intro` and rendered as normal chat.
 */
import { inlineToText, normalizeDisplayMarkdown, parseMarkdown, type Block, type Inline } from "./markdown";

export type CoachSectionKind = "next" | "data" | "assumption" | "alternative" | "question" | "effort";
export type CoachSection = { kind: CoachSectionKind; body: string };
export type ParsedCoachReply = { intro: string; sections: CoachSection[]; effort?: string };

const LABELS: Record<string, CoachSectionKind> = {
  "NEXT ACTION": "next", "NEXT ACTIONS": "next", "NEXT STEP": "next", "NEXT STEPS": "next",
  "RECOMMENDED NEXT STEP": "next", "RECOMMENDED ACTION": "next", "RECOMMENDATION": "next",
  "DO THIS NEXT": "next", "START HERE": "next", "DO THIS FIRST": "next",
  "LIFEOS DATA": "data", "WHY": "data", "WHY THIS FIRST": "data", "WHY THIS": "data", "WHY THIS NEXT": "data",
  "YOUR DATA": "data", "FROM YOUR RECORDS": "data", "EVIDENCE": "data", "WHAT I SEE": "data",
  "WHAT THE DATA SHOWS": "data", "DATA": "data", "WHAT LIFEOS SHOWS": "data",
  "ASSUMPTION": "assumption", "ASSUMPTIONS": "assumption", "ASSUMING": "assumption", "WHAT I'M ASSUMING": "assumption",
  "PROPOSAL": "alternative", "PROPOSALS": "alternative", "ALTERNATIVE": "alternative", "ALTERNATIVES": "alternative",
  "OPTIONS": "alternative", "OTHER OPTIONS": "alternative", "BACKUP OPTION": "alternative", "BACKUP OPTIONS": "alternative",
  "IF THAT DOESN'T FIT": "alternative", "IF THIS DOESN'T FIT": "alternative",
  "ESTIMATED EFFORT": "effort", "EFFORT": "effort", "TIME ESTIMATE": "effort", "ESTIMATE": "effort",
  "QUESTION": "question", "QUESTIONS": "question", "ONE QUESTION": "question", "QUESTION FOR YOU": "question",
  "BEFORE I REFINE THIS": "question",
};

function normalizeLabel(raw: string): string {
  return raw.replace(/\([^)]*\)/g, " ").replace(/[*_`#:：.\-– - ]+$/g, "").replace(/^[*_`#\s\d.)]+/, "").replace(/\s+/g, " ").trim().toUpperCase();
}

/** Returns the label kind and any inline text that followed the label on the same line. */
function matchLabelLine(rawLine: string): { kind: CoachSectionKind; rest: string } | null {
  const line = rawLine.trim();
  if (!line || line.length > 220) return null;

  // 1) markdown heading: "## NEXT ACTION" (optionally "## Next action: do X")
  const heading = /^#{1,6}\s+(.*)$/.exec(line);
  if (heading) {
    const headingText = heading[1] ?? "";
    const [labelPart = "", ...restParts] = headingText.split(/[:：]/);
    const kind = LABELS[normalizeLabel(headingText)] ?? LABELS[normalizeLabel(labelPart)];
    if (kind) return { kind, rest: LABELS[normalizeLabel(headingText)] ? "" : restParts.join(":").trim() };
    return null;
  }

  // 2) bold-wrapped label at the start: "**Next Action**", "**Question:** text", "**Estimated Effort:** 30 min"
  const bold = /^(\*\*|__)\s*([^*_\n]{2,60}?)\s*(\*\*|__)\s*[:：]?\s*(.*)$/.exec(line);
  if (bold) {
    const kind = LABELS[normalizeLabel(bold[2] ?? "")];
    if (kind) return { kind, rest: (bold[4] ?? "").trim() };
    return null;
  }

  // 3) UPPERCASE label with optional colon: "NEXT ACTION:" / "LIFEOS DATA"
  const upper = /^([A-Z][A-Z '’()/&-]{2,40}?)\s*(?:[:：]\s*(.*))?$/.exec(line);
  if (upper) {
    const kind = LABELS[normalizeLabel(upper[1] ?? "")];
    if (kind) return { kind, rest: (upper[2] ?? "").trim() };
  }
  return null;
}

export function parseCoachReply(content: string): ParsedCoachReply {
  const normalizedContent = normalizeDisplayMarkdown(content);
  const lines = normalizedContent.split("\n");
  const intro: string[] = [];
  const sections: CoachSection[] = [];
  let current: { kind: CoachSectionKind; body: string[] } | null = null;
  let inFence = false;

  const close = () => { if (current) sections.push({ kind: current.kind, body: current.body.join("\n").trim() }); current = null; };

  for (const line of lines) {
    if (/^\s*(```|~~~)/.test(line)) inFence = !inFence;
    const label = inFence ? null : matchLabelLine(line);
    if (label) {
      close();
      current = { kind: label.kind, body: label.rest ? [label.rest] : [] };
      continue;
    }
    if (current) current.body.push(line); else intro.push(line);
  }
  close();

  const nonEmpty = sections.filter((section) => section.body.length > 0);
  if (nonEmpty.length === 0) return { intro: normalizedContent.trim(), sections: [] };

  const effortSection = nonEmpty.find((section) => section.kind === "effort");
  const effort = effortSection ? inlineToText(firstInline(parseMarkdown(effortSection.body))).replace(/\.$/, "").trim() : undefined;
  const merged: CoachSection[] = [];
  for (const section of nonEmpty) {
    if (section.kind === "effort") continue;
    const existing = merged.find((item) => item.kind === section.kind);
    if (existing) existing.body = `${existing.body}\n\n${section.body}`; else merged.push({ ...section });
  }
  // Answer-first ordering: next action, evidence, assumptions, alternatives, question.
  const order: CoachSectionKind[] = ["next", "data", "assumption", "alternative", "question"];
  merged.sort((a, b) => order.indexOf(a.kind) - order.indexOf(b.kind));
  return { intro: intro.join("\n").trim(), sections: merged, effort: effort || undefined };
}

function firstInline(blocks: Block[]): Inline[] {
  for (const block of blocks) {
    if (block.t === "p" || block.t === "h") return block.c;
    if (block.t === "list" && block.items[0]) return block.items[0].c;
  }
  return [];
}

/** A short, plain-text task title derived from a "next action" section body. */
export function nextActionTitle(body: string): string {
  const blocks = parseMarkdown(body);
  let text = inlineToText(firstInline(blocks)).replace(/^\s*(action|step|do this|next action)\s*[:\-–]\s*/i, "").replace(/\s+/g, " ").trim();
  if (!text) text = body.replace(/[*_`#>]/g, "").replace(/\s+/g, " ").trim();
  if (text.length <= 140) return text.replace(/[.\s]+$/, "") || "Next action from LIFEOS Coach";
  const cut = text.slice(0, 140);
  const sentence = cut.search(/[.!?]\s[^.!?]*$/);
  return (sentence > 40 ? cut.slice(0, sentence) : cut.replace(/\s+\S*$/, "")).replace(/[.\s]+$/, "") + "…";
}
