import { useMemo, useState } from "react";
import { Pressable, View } from "react-native";
import { router } from "expo-router";
import { Body, Btn, Card, Eyebrow, Empty, Pill, Row, Screen, Title } from "../src/ui/kit";
import { BurnUpChart, Heatmap, TrendChart, WeekdayBars, statusColor } from "../src/ui/charts";
import { c, heatColors } from "../src/ui/theme";
import { useApp, useCollection } from "../src/state/AppProvider";
import { WEEKDAY_NAMES, bestCompletionHour, bestWeekdays, forecastGoal, goalBurnUp, overallProgress, habitHeatmap, habitStreaks, weeklyDigest, weeklyTrend } from "../src/domain/insights";
import type { Checkin, Evidence, Goal, Habit, HabitLog, Task } from "../src/domain/types";
import { scheduleReminder } from "../src/lib/reminders";
import { exportProgressCsv } from "../src/lib/export-csv";
import { SyncBadge } from "../src/ui/SyncBadge";

const HEAT_WEEKS = 17;
const TREND_WEEKS = 8;
const paceTone = (s: string) => (s === "behind" ? "bad" : s === "ahead" || s === "done" ? "ok" : s === "on_track" ? "info" : undefined) as "bad" | "ok" | "info" | undefined;
const riskTone = (r: string) => (r === "off_track" ? "bad" : r === "at_risk" ? "warn" : r === "on_track" || r === "done" ? "ok" : undefined) as "bad" | "warn" | "ok" | undefined;

export default function Insights() {
  const { store } = useApp();
  const { items: goals } = useCollection<Goal>("goals");
  const { items: tasks } = useCollection<Task>("tasks");
  const { items: evidence } = useCollection<Evidence>("evidence");
  const { items: checkins } = useCollection<Checkin>("checkins");
  const { items: habits } = useCollection<Habit>("habits");
  const { items: habitLogs } = useCollection<HabitLog>("habit_logs");
  const [msg, setMsg] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const nowDate = new Date();
  const now = nowDate.getTime();
  const data = useMemo(() => {
    const d = new Date();
    const activeGoals = goals.filter((g) => g.status === "active");
    const paces = activeGoals.map((g) => { const burn = goalBurnUp(g, evidence, tasks, d.getTime()); return { goal: g, burn, forecast: forecastGoal(burn, d.getTime()) }; });
    const activeHabits = habits.filter((h) => h.active !== false);
    return {
      paces, overall: overallProgress(paces.map((p) => p.burn)),
      digest: weeklyDigest({ goals, tasks, evidence, checkins, habits, habitLogs }, d),
      grid: habitHeatmap(habitLogs, activeHabits.length, HEAT_WEEKS, d),
      streak: habitStreaks(habitLogs, d),
      weekdays: bestWeekdays(habitLogs, d, 12),
      trend: weeklyTrend({ tasks, habitLogs, checkins }, TREND_WEEKS, d),
      bestHour: bestCompletionHour(tasks, habitLogs),
    };
  }, [goals, tasks, evidence, checkins, habits, habitLogs]);

  const hasAnything = goals.length + tasks.length + habits.length > 0;
  const trendLabels = data.trend.map((w) => w.weekStart.slice(5));

  async function remindAtBestTime() {
    if (!data.bestHour) return;
    const at = new Date(); at.setHours(Math.max(0, data.bestHour.hour - 1), 45, 0, 0); if (at.getTime() < Date.now()) at.setDate(at.getDate() + 1);
    const nid = await scheduleReminder("Your best time to get things done is coming up. Pick one task.", at, "daily");
    if (!nid) { setMsg("Notifications are not allowed. Enable them in phone settings, then try again."); return; }
    await store.put("reminders", { title: "Best-time nudge", refKind: "custom", fireAt: at.toISOString(), repeat: "daily", notificationId: nid });
    setMsg(`Daily reminder set for ${String(at.getHours()).padStart(2, "0")}:${String(at.getMinutes()).padStart(2, "0")}.`);
  }
  async function exportCsv() {
    setBusy(true); setMsg(null);
    try { setMsg(await exportProgressCsv({ goals, evidence, tasks, habits, habitLogs })); } catch (e) { setMsg(e instanceof Error ? e.message : "Could not export."); } finally { setBusy(false); }
  }

  return <Screen>
    <Eyebrow>INSIGHTS</Eyebrow>
    <Title sub="Drawn from what is stored on this phone, so it works offline.">Your progress</Title>
    <SyncBadge />
    {!hasAnything ? <Empty title="Nothing to chart yet" hint="Create a goal with a target value and date, add a few tasks, or start a habit. Charts appear as you log progress." /> : null}

    <Card tone="accent">
      <Eyebrow>THIS WEEK</Eyebrow>
      <Body style={{ color: c.text, fontWeight: "800", fontSize: 16, marginTop: 4 }}>{data.digest.headline}</Body>
      <Row wrap style={{ marginTop: 8 }}>
        <Pill label={`${data.digest.stats.tasksDone} tasks done (${data.digest.stats.tasksDonePrev} before)`} tone="info" />
        <Pill label={`${data.digest.stats.habitCheckins} habit check-ins`} tone="info" />
        {habits.length ? <Pill label={`${data.digest.stats.consistencyPct}% consistency`} tone={data.digest.stats.consistencyPct >= 70 ? "ok" : "warn"} /> : null}
      </Row>
      {data.digest.wins.map((w) => <Body key={w} style={{ color: c.accent, marginTop: 6, fontSize: 13 }}>✓ {w}</Body>)}
      {data.digest.risks.map((r) => <Body key={r} style={{ color: c.warn, marginTop: 6, fontSize: 13 }}>! {r}</Body>)}
      {data.digest.actions.length ? <View style={{ marginTop: 10, gap: 6 }}>
        <Eyebrow>NEXT ACTIONS</Eyebrow>
        {data.digest.actions.map((a, i) => <Pressable key={i} disabled={!a.goalId} onPress={() => a.goalId && router.push({ pathname: "/goal/[id]", params: { id: a.goalId } })} accessibilityRole={a.goalId ? "button" : "text"}>
          <Body style={{ color: c.text, fontSize: 13.5 }}>{i + 1}. {a.text}{a.goalId ? "  ›" : ""}</Body>
        </Pressable>)}
      </View> : null}
    </Card>

    <Card>
      <Eyebrow>OVERALL PROGRESS</Eyebrow>
      {data.overall.measured === 0 ? <Body muted style={{ fontSize: 13 }}>Give your goals a target value and target date to see overall progress.</Body> : <>
        <Row style={{ alignItems: "baseline", gap: 8 }}><Body style={{ color: c.text, fontWeight: "900", fontSize: 32 }}>{data.overall.actualPct}%</Body><Body muted style={{ fontSize: 12.5 }}>done · plan says {data.overall.expectedPct}% by today</Body></Row>
        <View style={{ height: 12, borderRadius: 6, backgroundColor: c.line, overflow: "hidden" }}>
          <View style={{ position: "absolute", left: 0, top: 0, bottom: 0, width: `${Math.min(100, data.overall.actualPct)}%`, backgroundColor: data.overall.actualPct + 10 < data.overall.expectedPct ? c.bad : c.accent }} />
          <View style={{ position: "absolute", top: 0, bottom: 0, width: 2, left: `${Math.min(99, data.overall.expectedPct)}%`, backgroundColor: c.text }} />
        </View>
        <Body muted style={{ fontSize: 11.5 }}>White marker = where the plan says you should be today.</Body>
        <Row wrap>
          {data.overall.done ? <Pill label={`${data.overall.done} done`} tone="ok" /> : null}
          {data.overall.ahead ? <Pill label={`${data.overall.ahead} ahead`} tone="ok" /> : null}
          {data.overall.onTrack ? <Pill label={`${data.overall.onTrack} on track`} tone="info" /> : null}
          {data.overall.behind ? <Pill label={`${data.overall.behind} behind`} tone="bad" /> : null}
        </Row>
        {data.overall.measured < data.overall.goals ? <Body muted style={{ fontSize: 11.5 }}>{data.overall.goals - data.overall.measured} goal(s) not counted: no target date or no progress data yet.</Body> : null}
      </>}
    </Card>

    <Eyebrow>GOAL PACE</Eyebrow>
    {data.paces.length === 0 ? <Empty title="No active goals" hint="Active goals show a progress line against the plan to the target date." /> : null}
    {data.paces.map(({ goal, burn, forecast }) => <Card key={goal.id}>
      <Pressable onPress={() => router.push({ pathname: "/goal/[id]", params: { id: goal.id } })} accessibilityRole="button" accessibilityLabel={`Open goal ${goal.title}`}>
        <Row style={{ justifyContent: "space-between", alignItems: "center" }}>
          <Body style={{ color: c.text, fontWeight: "800", flex: 1 }}>{goal.title}</Body>
          <Pill label={burn.label} tone={paceTone(burn.status)} />
        </Row>
      </Pressable>
      {burn.mode !== "none" && burn.end !== null ? <>
        <BurnUpChart burn={burn} now={now} />
        <Row wrap style={{ gap: 14 }}>
          <Body muted style={{ fontSize: 11.5 }}><Body style={{ color: statusColor(burn.status), fontSize: 11.5 }}>━</Body> actual</Body>
          <Body muted style={{ fontSize: 11.5 }}>┅ plan to target date</Body>
          <Body muted style={{ fontSize: 11.5 }}>│ today</Body>
        </Row>
        {burn.mode === "outcome" && burn.current !== undefined ? <Body muted style={{ fontSize: 12 }}>Now {burn.current}{burn.unit ? ` ${burn.unit}` : ""} · target {burn.target}{burn.unit ? ` ${burn.unit}` : ""}</Body> : null}
        {burn.mode === "tasks" ? <Body muted style={{ fontSize: 12 }}>Measured by tasks completed, because this goal has no target value.</Body> : null}
        <Row style={{ alignItems: "center", gap: 8 }}><Pill label={forecast.risk.replace("_", " ")} tone={riskTone(forecast.risk)} /><Body style={{ color: c.sub, fontSize: 12.5, flex: 1 }}>{forecast.message}</Body></Row>
      </> : <Body muted style={{ fontSize: 12.5 }}>{burn.reason ?? burn.label}</Body>}
    </Card>)}

    <Eyebrow>HABIT CONSISTENCY</Eyebrow>
    <Card>
      {habits.length === 0 ? <Empty title="No habits yet" hint="Start a habit and check in daily to build your heatmap." /> : <>
        <Row style={{ gap: 18 }}>
          <View><Body style={{ color: c.accent, fontWeight: "900", fontSize: 24 }}>{data.streak.current}</Body><Body muted style={{ fontSize: 11 }}>day streak</Body></View>
          <View><Body style={{ color: c.text, fontWeight: "900", fontSize: 24 }}>{data.streak.longest}</Body><Body muted style={{ fontSize: 11 }}>longest streak</Body></View>
          <View><Body style={{ color: c.text, fontWeight: "900", fontSize: 24 }}>{data.weekdays.best === null ? "—" : WEEKDAY_NAMES[data.weekdays.best]}</Body><Body muted style={{ fontSize: 11 }}>best day</Body></View>
        </Row>
        <Heatmap grid={data.grid} />
        <Row style={{ alignItems: "center", gap: 4, justifyContent: "flex-end" }}>
          <Body muted style={{ fontSize: 10 }}>Less</Body>{heatColors().map((col) => <View key={col} style={{ width: 11, height: 11, borderRadius: 3, backgroundColor: col }} />)}<Body muted style={{ fontSize: 10 }}>More</Body>
        </Row>
        <Eyebrow>CHECK-INS BY WEEKDAY · LAST 12 WEEKS</Eyebrow>
        <WeekdayBars counts={data.weekdays.counts} best={data.weekdays.best} />
      </>}
    </Card>

    <Eyebrow>WEEKLY TREND</Eyebrow>
    <Card>
      <TrendChart labels={trendLabels} series={[
        { name: "Tasks done", color: c.accent, values: data.trend.map((w) => w.tasksCompleted) },
        { name: "Habit check-ins", color: c.info, values: data.trend.map((w) => w.habitCheckins) },
        { name: "Goal check-ins", color: c.warn, values: data.trend.map((w) => w.goalCheckins) },
      ]} />
      <Row wrap style={{ gap: 14 }}>{[["Tasks done", c.accent], ["Habit check-ins", c.info], ["Goal check-ins", c.warn]].map(([n, col]) => <Body key={n} muted style={{ fontSize: 11.5 }}><Body style={{ color: col, fontSize: 11.5 }}>●</Body> {n}</Body>)}</Row>
      <Body muted style={{ fontSize: 11.5 }}>Mood and focus time are not tracked in this version of the app, so they are not charted.</Body>
    </Card>

    <Card tone="warn">
      <Eyebrow>SMART REMINDER</Eyebrow>
      {data.bestHour ? <>
        <Body style={{ color: c.text, fontSize: 13.5 }}>You most often finish things around {String(data.bestHour.hour).padStart(2, "0")}:00 (from {data.bestHour.samples} completions). Get a daily nudge 15 minutes before.</Body>
        <Btn label="Remind me daily at my best time" onPress={() => void remindAtBestTime()} small />
      </> : <Body muted style={{ fontSize: 13 }}>Complete a few more tasks or habit check-ins and LIFEOS will suggest the time you work best.</Body>}
    </Card>

    <Btn label="Export progress as CSV" kind="quiet" onPress={() => void exportCsv()} busy={busy} />
    {msg ? <Body style={{ color: c.sub, fontSize: 12.5 }}>{msg}</Body> : null}
  </Screen>;
}
