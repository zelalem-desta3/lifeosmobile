export type DecisionCriterionDraft = {
  id: string;
  name: string;
  weight: number;
  direction: "maximize" | "minimize";
};

export type DecisionOptionDraft = {
  id: string;
  name: string;
  ratings: Record<string, number>;
};

export type DecisionDraft = {
  title: string;
  context: string;
  criteria: DecisionCriterionDraft[];
  options: DecisionOptionDraft[];
};

/** Returns the first actionable validation message, or null for a valid draft. */
export function validateDecisionDraft(draft: DecisionDraft): string | null {
  if (draft.title.trim().length < 3 || draft.title.trim().length > 160) return "Decision title must be between 3 and 160 characters.";
  if (draft.context.trim().length < 10 || draft.context.trim().length > 5000) return "Decision context must be between 10 and 5,000 characters.";
  if (draft.criteria.length < 2 || draft.criteria.length > 20) return "Add between 2 and 20 evaluation criteria.";
  if (draft.options.length < 2 || draft.options.length > 12) return "Add between 2 and 12 options.";

  const criterionIds = draft.criteria.map((item) => item.id);
  if (criterionIds.some((id) => !id.trim()) || new Set(criterionIds).size !== criterionIds.length) return "Each evaluation criterion needs a unique ID.";
  if (draft.criteria.some((item) => !item.name.trim() || item.name.trim().length > 120)) return "Each criterion needs a name of at most 120 characters.";
  if (draft.criteria.some((item) => !Number.isFinite(item.weight) || item.weight <= 0 || item.weight > 100)) return "Each criterion weight must be greater than 0 and no more than 100.";

  const optionIds = draft.options.map((item) => item.id);
  if (optionIds.some((id) => !id.trim()) || new Set(optionIds).size !== optionIds.length) return "Each option needs a unique ID.";
  if (draft.options.some((item) => !item.name.trim() || item.name.trim().length > 120)) return "Each option needs a name of at most 120 characters.";
  for (const option of draft.options) {
    const ratingIds = Object.keys(option.ratings);
    if (ratingIds.length !== criterionIds.length || criterionIds.some((id) => !Object.prototype.hasOwnProperty.call(option.ratings, id)) || ratingIds.some((id) => !criterionIds.includes(id))) {
      return "Every option must have exactly one rating for every criterion.";
    }
    if (Object.values(option.ratings).some((rating) => !Number.isFinite(rating) || rating < 0 || rating > 10)) return "Ratings must be valid numbers from 0 to 10.";
  }
  return null;
}
