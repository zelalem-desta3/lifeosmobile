import type { BurnUp, Point } from "./insights";

/** Pure chart maths: turns data into SVG path strings and tick positions. The components only draw these. */
export type Box = { w: number; h: number; padL: number; padR: number; padT: number; padB: number };
const DAY = 86_400_000;
const f = (n: number) => Math.round(n * 10) / 10;
const line = (pts: Array<{ x: number; y: number }>) => pts.map((p, i) => `${i === 0 ? "M" : "L"}${f(p.x)} ${f(p.y)}`).join(" ");

export function plotArea(b: Box) { return { x0: b.padL, x1: Math.max(b.padL + 1, b.w - b.padR), yBottom: b.h - b.padB, yTop: b.padT }; }

export type BurnUpGeometry = {
  planned: string; actual: string; area: string;
  nowX: number; endX: number | null; head: { x: number; y: number } | null;
  yTicks: Array<{ y: number; label: string }>; xLabels: Array<{ x: number; label: string; anchor: "start" | "middle" | "end" }>;
};

const shortDate = (t: number) => new Date(t).toLocaleDateString(undefined, { day: "numeric", month: "short" });

export function burnUpGeometry(burn: BurnUp, now: number, box: Box): BurnUpGeometry {
  const { x0, x1, yBottom, yTop } = plotArea(box);
  const t0 = burn.start;
  const t1 = Math.max(burn.end ?? now, now, t0 + DAY);
  const X = (t: number) => x0 + ((t - t0) / (t1 - t0)) * (x1 - x0);
  const Y = (v: number) => yBottom - Math.min(1, Math.max(0, v)) * (yBottom - yTop);
  const toXY = (p: Point) => ({ x: X(p.t), y: Y(p.v) });
  const actualPts = burn.actual.map(toXY);
  const head = actualPts.length ? actualPts[actualPts.length - 1] : null;
  const area = actualPts.length ? `${line(actualPts)} L${f(actualPts[actualPts.length - 1].x)} ${f(yBottom)} L${f(actualPts[0].x)} ${f(yBottom)} Z` : "";
  return {
    planned: burn.planned.length ? line(burn.planned.map(toXY)) : "",
    actual: actualPts.length ? line(actualPts) : "", area,
    nowX: X(now), endX: burn.end !== null ? X(burn.end) : null, head,
    yTicks: [0, 0.5, 1].map((v) => ({ y: Y(v), label: `${Math.round(v * 100)}%` })),
    xLabels: [{ x: x0, label: shortDate(t0), anchor: "start" }, ...(burn.end !== null ? [{ x: x1, label: shortDate(burn.end), anchor: "end" as const }] : [])],
  };
}

export type TrendGeometry = { paths: string[]; dots: Array<Array<{ x: number; y: number; v: number }>>; yTicks: Array<{ y: number; label: string }>; xLabels: Array<{ x: number; label: string }>; max: number };

/** Several count series on one shared scale, one point per bucket. */
export function trendGeometry(series: number[][], labels: string[], box: Box): TrendGeometry {
  const { x0, x1, yBottom, yTop } = plotArea(box);
  const n = Math.max(1, labels.length);
  const max = Math.max(1, ...series.flat());
  const niceMax = max <= 4 ? max : Math.ceil(max / 2) * 2;
  const X = (i: number) => (n === 1 ? (x0 + x1) / 2 : x0 + (i / (n - 1)) * (x1 - x0));
  const Y = (v: number) => yBottom - (v / niceMax) * (yBottom - yTop);
  const dots = series.map((s) => s.map((v, i) => ({ x: X(i), y: Y(v), v })));
  return {
    paths: dots.map((d) => line(d)), dots, max: niceMax,
    yTicks: [0, niceMax / 2, niceMax].map((v) => ({ y: Y(v), label: String(Math.round(v * 10) / 10) })),
    xLabels: labels.map((label, i) => ({ x: X(i), label })),
  };
}

/** Square cell size and gap so a weeks×7 heatmap fits the available width. */
export function heatCellSize(width: number, weeks: number, gap = 3): number {
  return Math.max(6, Math.floor((width - gap * (weeks - 1)) / weeks));
}
