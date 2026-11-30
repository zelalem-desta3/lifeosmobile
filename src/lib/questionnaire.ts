import { evaluateConditionGroup, evaluateConditions, type AnswerMap, type ConditionGroup, type QuestionCondition } from "./conditions";

export type TemplateQuestion = {
  id: string; section: string; order: number; type: string; label: string; required: boolean; description?: string;
  options?: Array<{ value: string; label: string }>; validation?: { min?: number; max?: number; maxLength?: number };
  conditions?: QuestionCondition[]; visibleWhen?: ConditionGroup;
};
export type Template = {
  familyId: string; name: string; description: string; category: string; version: number;
  sections: Array<{ id: string; title: string; order: number }>; questions: TemplateQuestion[];
};

const isBlank = (v: unknown) => v === undefined || v === null || (typeof v === "string" && !v.trim()) || (Array.isArray(v) && v.length === 0);

export function visibleQuestions(t: Template, answers: AnswerMap): TemplateQuestion[] {
  return [...t.questions].sort((a, b) => a.order - b.order)
    .filter((q) => evaluateConditions(q.conditions, answers) && evaluateConditionGroup(q.visibleWhen, answers));
}

/** Questions that need an answer: visible, required, not purely informational. */
export function missingRequired(t: Template, answers: AnswerMap): TemplateQuestion[] {
  return visibleQuestions(t, answers).filter((q) => q.required && q.type !== "info" && (q.type === "boolean" ? answers[q.id] === undefined : isBlank(answers[q.id])));
}

export function validateAnswer(q: TemplateQuestion, value: unknown): string | null {
  if (isBlank(value)) return q.required && q.type !== "boolean" ? "This answer is required." : null;
  if (["number", "currency", "rating"].includes(q.type)) {
    const n = typeof value === "number" ? value : Number(value);
    if (!Number.isFinite(n)) return "Enter a number.";
    if (q.validation?.min !== undefined && n < q.validation.min) return `Must be at least ${q.validation.min}.`;
    if (q.validation?.max !== undefined && n > q.validation.max) return `Must be at most ${q.validation.max}.`;
  }
  if (typeof value === "string" && q.validation?.maxLength && value.length > q.validation.maxLength) return `Keep it under ${q.validation.maxLength} characters.`;
  return null;
}

export function progress(t: Template, answers: AnswerMap) {
  const answerable = visibleQuestions(t, answers).filter((q) => q.type !== "info");
  const answered = answerable.filter((q) => !isBlank(answers[q.id]) || (q.type === "boolean" && answers[q.id] !== undefined));
  return { answered: answered.length, total: answerable.length, percent: answerable.length ? Math.round((answered.length / answerable.length) * 100) : 0, missing: missingRequired(t, answers).length };
}

export function sectionsWithQuestions(t: Template, answers: AnswerMap) {
  const visible = visibleQuestions(t, answers);
  return [...t.sections].sort((a, b) => a.order - b.order)
    .map((s) => ({ ...s, questions: visible.filter((q) => q.section === s.id) })).filter((s) => s.questions.length > 0);
}

/** Plain-text summary of answers, suitable for storing as a goal note or sending to the AI coach. */
export function summarize(t: Template, answers: AnswerMap): string {
  return visibleQuestions(t, answers).filter((q) => q.type !== "info" && !isBlank(answers[q.id])).map((q) => {
    const v = answers[q.id];
    const label = (val: unknown) => q.options?.find((o) => o.value === val)?.label ?? String(val);
    return `${q.label} ${Array.isArray(v) ? v.map(label).join(", ") : typeof v === "boolean" ? (v ? "Yes" : "No") : label(v)}`;
  }).join("\n");
}
