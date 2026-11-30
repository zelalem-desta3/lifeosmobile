/** Resolve common human date phrases to a local YYYY-MM-DD date. Ambiguous phrases are rejected. */
const fmt = (d: Date) => `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,"0")}-${String(d.getDate()).padStart(2,"0")}`;
const MONTHS: Record<string, number> = { january:0, jan:0, february:1, feb:1, march:2, mar:2, april:3, apr:3, may:4, june:5, jun:5, july:6, jul:6, august:7, aug:7, september:8, sep:8, sept:8, october:9, oct:9, november:10, nov:10, december:11, dec:11 };
export function parseNaturalDate(input: string, now = new Date()): string | null {
  const value = input.trim().toLowerCase().replace(/,/g, " ").replace(/\s+/g, " "); if (!value) return null;
  const base = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  if (["today", "tonight"].includes(value)) return fmt(base);
  if (value === "tomorrow") { base.setDate(base.getDate()+1); return fmt(base); }
  if (value === "yesterday") { base.setDate(base.getDate()-1); return fmt(base); }
  if (value === "next week") { base.setDate(base.getDate()+7); return fmt(base); }
  if (value === "next year") { base.setFullYear(base.getFullYear()+1); return fmt(base); }
  if (value === "next month") { base.setMonth(base.getMonth()+1); return fmt(base); }
  const iso = value.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/); if (iso) { const d = new Date(+iso[1], +iso[2]-1, +iso[3]); return d.getFullYear()===+iso[1] && d.getMonth()===+iso[2]-1 && d.getDate()===+iso[3] ? fmt(d) : null; }
  const named = value.match(/^(\d{1,2})[ -]([a-z]+)(?:[ -](\d{4}))?$/); if (!named || MONTHS[named[2]] === undefined) return null;
  const day = +named[1], month = MONTHS[named[2]]; let year = named[3] ? +named[3] : now.getFullYear();
  let date = new Date(year, month, day); if (date.getDate() !== day || date.getMonth() !== month) return null;
  if (!named[3] && date < base) { year += 1; date = new Date(year, month, day); }
  return fmt(date);
}
