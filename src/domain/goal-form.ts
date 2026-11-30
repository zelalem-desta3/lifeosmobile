export type GoalEditValues = {
  title: string;
  description: string;
  motivation: string;
  targetDate: string;
  currentValue: string;
  targetValue: string;
};

export function isValidGoalDate(value: string): boolean {
  if (!value) return true;
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const [y, m, d] = value.split("-").map(Number);
  const parsed = new Date(y, m - 1, d, 12);
  // Compare local calendar parts. toISOString() is UTC and rejected valid dates in zones at UTC+13/+14 or UTC-12.
  return parsed.getFullYear() === y && parsed.getMonth() === m - 1 && parsed.getDate() === d;
}

export function validateGoalEdit(values: GoalEditValues): string | null {
  if (values.title.trim().length < 3) return "Enter a title with at least 3 characters.";
  if (values.title.trim().length > 200) return "The title cannot exceed 200 characters.";
  if (values.description.trim().length > 5000 || values.motivation.trim().length > 2000) return "Description or motivation is too long.";
  if (!isValidGoalDate(values.targetDate)) return "Choose a valid target date.";
  const numeric = [values.currentValue, values.targetValue].filter((value) => value.trim() !== "");
  if (numeric.some((value) => !Number.isFinite(Number(value)))) return "Current and target measurements must be valid numbers.";
  if (values.currentValue.trim() && values.targetValue.trim() && Number(values.targetValue) < Number(values.currentValue)) {
    return "The target cannot be lower than the current measurement. Adjust it if this is intentional.";
  }
  return null;
}
