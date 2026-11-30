import { useState } from "react";
import { View, type LayoutChangeEvent } from "react-native";
import Svg, { Circle, Line, Path, Rect, Text as SvgText } from "react-native-svg";
import { burnUpGeometry, heatCellSize, trendGeometry, type Box } from "../domain/chart-geometry";
import { WEEKDAY_NAMES, type BurnUp, type HeatCell } from "../domain/insights";
import { c, heatColors } from "./theme";

/** Measures its own width so charts fill any phone. Renders nothing until measured. */
function Measured({ height, children }: { height: number; children: (width: number) => React.ReactNode }) {
  const [w, setW] = useState(0);
  return <View style={{ width: "100%", height }} onLayout={(e: LayoutChangeEvent) => setW(Math.floor(e.nativeEvent.layout.width))}>{w > 0 ? children(w) : null}</View>;
}

const statusColor = (s: BurnUp["status"]) => (s === "behind" ? c.bad : s === "ahead" || s === "done" ? c.accent : s === "on_track" ? c.info : c.muted);
export { statusColor };

export function BurnUpChart({ burn, now, height = 170 }: { burn: BurnUp; now: number; height?: number }) {
  return <Measured height={height}>{(w) => {
    const box: Box = { w, h: height, padL: 34, padR: 10, padT: 10, padB: 22 };
    const g = burnUpGeometry(burn, now, box);
    const color = statusColor(burn.status);
    return <Svg width={w} height={height} accessibilityLabel={`Progress chart. ${burn.label}.`}>
      {g.yTicks.map((t) => <Line key={t.label} x1={box.padL} x2={w - box.padR} y1={t.y} y2={t.y} stroke={c.line} strokeWidth={1} />)}
      {g.yTicks.map((t) => <SvgText key={`l${t.label}`} x={box.padL - 6} y={t.y + 4} fontSize={10} fill={c.muted} textAnchor="end">{t.label}</SvgText>)}
      {g.area ? <Path d={g.area} fill={color} opacity={0.14} /> : null}
      {g.planned ? <Path d={g.planned} stroke={c.muted} strokeWidth={1.5} strokeDasharray="5 4" fill="none" /> : null}
      {g.actual ? <Path d={g.actual} stroke={color} strokeWidth={2.5} fill="none" strokeLinejoin="round" strokeLinecap="round" /> : null}
      <Line x1={g.nowX} x2={g.nowX} y1={box.padT} y2={height - box.padB} stroke={c.sub} strokeWidth={1} opacity={0.5} />
      {g.head ? <Circle cx={g.head.x} cy={g.head.y} r={4.5} fill={color} stroke={c.bg} strokeWidth={2} /> : null}
      {g.xLabels.map((l) => <SvgText key={l.label + l.x} x={l.x} y={height - 6} fontSize={10} fill={c.muted} textAnchor={l.anchor}>{l.label}</SvgText>)}
    </Svg>;
  }}</Measured>;
}


export function Heatmap({ grid }: { grid: HeatCell[][] }) {
  const weeks = grid.length;
  const [w, setW] = useState(0);
  const gap = 3; const label = 24;
  const cell = w > 0 ? heatCellSize(w - label, weeks, gap) : 0;
  const height = cell * 7 + gap * 6;
  return <View style={{ width: "100%" }} onLayout={(e: LayoutChangeEvent) => setW(Math.floor(e.nativeEvent.layout.width))}>
    {w > 0 ? <Svg width={w} height={height} accessibilityLabel="Habit check-in heatmap, one square per day, darker means more habits done">
      {[0, 2, 4].map((d) => <SvgText key={d} x={0} y={d * (cell + gap) + cell * 0.75} fontSize={9} fill={c.muted}>{WEEKDAY_NAMES[d]}</SvgText>)}
      {grid.map((col, wi) => col.map((cellData, di) => cellData.future ? null : <Rect key={cellData.key} x={label + wi * (cell + gap)} y={di * (cell + gap)} width={cell} height={cell} rx={3} fill={heatColors()[cellData.level]} />))}
    </Svg> : null}
  </View>;
}

export function WeekdayBars({ counts, best }: { counts: number[]; best: number | null }) {
  const max = Math.max(1, ...counts);
  return <Measured height={86}>{(w) => {
    const slot = w / 7; const bw = Math.min(26, slot * 0.6); const base = 66;
    return <Svg width={w} height={86} accessibilityLabel="Check-ins by weekday">
      {counts.map((n, i) => {
        const h = Math.max(n === 0 ? 2 : 4, (n / max) * 54);
        return <Rect key={i} x={i * slot + (slot - bw) / 2} y={base - h} width={bw} height={h} rx={4} fill={i === best ? c.accent : c.accentDim} opacity={n === 0 ? 0.35 : 1} />;
      })}
      {WEEKDAY_NAMES.map((d, i) => <SvgText key={d} x={i * slot + slot / 2} y={82} fontSize={10} fill={i === best ? c.accent : c.muted} textAnchor="middle" fontWeight={i === best ? "700" : "400"}>{d}</SvgText>)}
    </Svg>;
  }}</Measured>;
}

export type TrendSeries = { name: string; color: string; values: number[] };
export function TrendChart({ series, labels, height = 160 }: { series: TrendSeries[]; labels: string[]; height?: number }) {
  return <Measured height={height}>{(w) => {
    const box: Box = { w, h: height, padL: 26, padR: 10, padT: 10, padB: 22 };
    const g = trendGeometry(series.map((s) => s.values), labels, box);
    const every = labels.length > 6 ? 2 : 1;
    return <Svg width={w} height={height} accessibilityLabel={`Weekly trend of ${series.map((s) => s.name).join(", ")}`}>
      {g.yTicks.map((t, i) => <Line key={i} x1={box.padL} x2={w - box.padR} y1={t.y} y2={t.y} stroke={c.line} strokeWidth={1} />)}
      {g.yTicks.map((t, i) => <SvgText key={`y${i}`} x={box.padL - 5} y={t.y + 4} fontSize={10} fill={c.muted} textAnchor="end">{t.label}</SvgText>)}
      {g.paths.map((d, i) => <Path key={series[i].name} d={d} stroke={series[i].color} strokeWidth={2.2} fill="none" strokeLinejoin="round" strokeLinecap="round" />)}
      {g.dots.map((ds, i) => ds.map((p, j) => <Circle key={`${i}-${j}`} cx={p.x} cy={p.y} r={j === ds.length - 1 ? 4 : 2.5} fill={series[i].color} />))}
      {g.xLabels.map((l, i) => i % every === (labels.length - 1) % every ? <SvgText key={l.label} x={l.x} y={height - 6} fontSize={10} fill={c.muted} textAnchor="middle">{l.label}</SvgText> : null)}
    </Svg>;
  }}</Measured>;
}
