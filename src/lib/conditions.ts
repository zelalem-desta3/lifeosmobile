// Copied from packages/questionnaire-engine (kept in sync by tests) so the phone app has no workspace-package dependency.
export type ConditionOperator = "eq"|"equals"|"neq"|"notEquals"|"gt"|"greaterThan"|"gte"|"greaterThanOrEqual"|"lt"|"lessThan"|"lte"|"lessThanOrEqual"|"includes"|"contains"|"not_includes"|"exists"|"not_exists"|"isEmpty"|"in"|"not_in";
export type AnswerValue = string | number | boolean | string[] | null | undefined;
export type AnswerMap = Record<string, AnswerValue>;
export interface QuestionCondition { questionId: string; operator: ConditionOperator; value?: unknown }
export interface ConditionGroup { all?: Array<QuestionCondition | ConditionGroup>; any?: Array<QuestionCondition | ConditionGroup> }
const isNil = (v: unknown): v is null | undefined => v === null || v === undefined;
const toNum = (v: unknown): number | null => {
  if (typeof v === "number" && Number.isFinite(v)) return v;
  if (typeof v === "string" && v.trim() !== "") {
    const n = Number(v);
    return Number.isFinite(n) ? n : null;
  }
  return null;
};
const equal = (a: unknown, b: unknown): boolean => {
  const an = toNum(a), bn = toNum(b);
  return an !== null && bn !== null ? an === bn : a === b;
};

const canonical: Record<ConditionOperator, string> = {
  eq: "equals", equals: "equals", neq: "notEquals", notEquals: "notEquals",
  gt: "greaterThan", greaterThan: "greaterThan", gte: "greaterThanOrEqual", greaterThanOrEqual: "greaterThanOrEqual",
  lt: "lessThan", lessThan: "lessThan", lte: "lessThanOrEqual", lessThanOrEqual: "lessThanOrEqual",
  includes: "contains", contains: "contains", not_includes: "notContains",
  exists: "exists", not_exists: "isEmpty", isEmpty: "isEmpty", in: "in", not_in: "notIn",
};

export function evaluateCondition(cond: QuestionCondition, answers: AnswerMap): boolean {
  const actual = answers[cond.questionId];
  const expected = cond.value;
  switch (canonical[cond.operator]) {
    case "equals": return equal(actual, expected);
    case "notEquals": return !equal(actual, expected);
    case "greaterThan": { const a = toNum(actual), b = toNum(expected); return a !== null && b !== null && a > b; }
    case "greaterThanOrEqual": { const a = toNum(actual), b = toNum(expected); return a !== null && b !== null && a >= b; }
    case "lessThan": { const a = toNum(actual), b = toNum(expected); return a !== null && b !== null && a < b; }
    case "lessThanOrEqual": { const a = toNum(actual), b = toNum(expected); return a !== null && b !== null && a <= b; }
    case "contains":
      if (Array.isArray(actual)) return actual.some((x) => equal(x, expected));
      return typeof actual === "string" && typeof expected === "string" && actual.includes(expected);
    case "notContains": return !evaluateCondition({ ...cond, operator: "contains" }, answers);
    case "exists": return !isNil(actual) && !(typeof actual === "string" && !actual.trim()) && !(Array.isArray(actual) && actual.length === 0);
    case "isEmpty": return isNil(actual) || (typeof actual === "string" && !actual.trim()) || (Array.isArray(actual) && actual.length === 0);
    case "in": return Array.isArray(expected) && expected.some((x) => equal(actual, x));
    case "notIn": return !Array.isArray(expected) || !expected.some((x) => equal(actual, x));
    default: return false;
  }
}

export function evaluateConditionGroup(group: ConditionGroup | undefined, answers: AnswerMap, depth = 0): boolean {
  if (!group) return true;
  if (depth > 12) throw new Error("CONDITION_NESTING_LIMIT");
  const all = group.all ?? [];
  const any = group.any ?? [];
  if (!all.length && !any.length) return true;
  const evaluate = (item: QuestionCondition | ConditionGroup) =>
    "questionId" in item ? evaluateCondition(item, answers) : evaluateConditionGroup(item, answers, depth + 1);
  return all.every(evaluate) && (!any.length || any.some(evaluate));
}

export function evaluateConditions(conds: QuestionCondition[] | undefined, answers: AnswerMap): boolean {
  return !conds || conds.length === 0 || conds.every((c) => evaluateCondition(c, answers));
}

