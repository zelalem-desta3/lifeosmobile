/** Future value of current savings plus fixed monthly contributions, compounded monthly. */
export function calculateFutureValue(current: number, monthly: number, annualPercent: number, years: number): number {
  const months = years * 12;
  const rate = annualPercent / 100 / 12;
  if (rate === 0) return current + monthly * months;
  const growth = Math.pow(1 + rate, months);
  return current * growth + monthly * ((growth - 1) / rate);
}
export function validateScenario(input: { current: number; monthly: number; annualPercent: number; years: number }): string | null {
  if (![input.current, input.monthly, input.annualPercent, input.years].every(Number.isFinite)) return "All scenario values must be valid numbers.";
  if (input.current < 0 || input.monthly < 0) return "Savings and monthly contributions cannot be negative.";
  if (input.annualPercent < 0 || input.annualPercent > 30) return "Annual return assumption must be between 0% and 30%.";
  if (!Number.isInteger(input.years) || input.years < 1 || input.years > 50) return "Time horizon must be a whole number from 1 to 50 years.";
  return null;
}
