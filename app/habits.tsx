import { useEffect, useState } from "react";
import { Alert, Text, View } from "react-native";
import { Stack } from "expo-router";
import { Body, Btn, Card, Chip, Empty, Field, Pill, Row, Screen, Title, Bar } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import { ArchivedHabit, HabitControls } from "../src/ui/records";
import { useApp, useCollection } from "../src/state/AppProvider";
import type { Habit, HabitLog } from "../src/domain/types";
import { dateKey } from "../src/domain/logic";
import { habitJourneyProgress, type HabitJourneyDays, isValidHabitTitle, FIVE_SECOND_START_COUNTDOWN_SECONDS, FIVE_MINUTE_ACTION_SECONDS, resolveHabitEntryValue } from "../src/domain/habit-rules";

function streak(logs: HabitLog[], habitId: string): number {
  const days = new Set(logs.filter((l) => l.habitId === habitId).map((l) => l.dateKey));
  const d = new Date(); if (!days.has(dateKey(d))) d.setDate(d.getDate() - 1);
  let n = 0; while (days.has(dateKey(d))) { n++; d.setDate(d.getDate() - 1); }
  return n;
}

export default function Habits() {
  const { store } = useApp();
  const { items: habitRecords, loading } = useCollection<Habit>("habits");
  const habits = habitRecords.filter((habit) => habit.active !== false);
  const { items: logs } = useCollection<HabitLog>("habit_logs");
  const [title, setTitle] = useState(""); const [why, setWhy] = useState(""); const [minimumAction, setMinimumAction] = useState(""); const [entryValues, setEntryValues] = useState<Record<string, string>>({});
  const [cad, setCad] = useState<"daily" | "weekly">("daily"); const [journeyDays, setJourneyDays] = useState<HabitJourneyDays>(21);
  const [measurement, setMeasurement] = useState<"checkbox" | "count" | "minutes">("checkbox"); const [target, setTarget] = useState("1");
  const [error, setError] = useState(""); const [saving, setSaving] = useState(false); const [logBusyHabit, setLogBusyHabit] = useState("");
  const [countdownHabit, setCountdownHabit] = useState(""); const [countdown, setCountdown] = useState<number | null>(null); const [startReady, setStartReady] = useState(false); const [startedNowHabit, setStartedNowHabit] = useState("");
  const [focusHabit, setFocusHabit] = useState(""); const [focusSeconds, setFocusSeconds] = useState<number | null>(null); const [focusDone, setFocusDone] = useState(false);
  const today = dateKey();

  useEffect(() => { if (countdown === null) return; const id = setTimeout(() => { if (countdown <= 1) { setCountdown(null); setStartReady(true); } else setCountdown(countdown - 1); }, 1000); return () => clearTimeout(id); }, [countdown]);
  useEffect(() => { if (focusSeconds === null) return; const id = setTimeout(() => { if (focusSeconds <= 1) { setFocusSeconds(null); setFocusDone(true); } else setFocusSeconds(focusSeconds - 1); }, 1000); return () => clearTimeout(id); }, [focusSeconds]);

  async function createHabit() {
    if (!isValidHabitTitle(title)) { setError("Habit name must contain 2–120 characters."); return; }
    const amount = Number(target); if (!Number.isFinite(amount) || amount <= 0) { setError("Target must be a number greater than zero."); return; }
    setSaving(true); setError("");
    try {
      await store.put("habits", { title: title.trim(), why: why.trim(), cadence: cad, startedAt: new Date().toISOString(), journeyDays, minimumAction: minimumAction.trim(), measurementMethod: measurement, target: amount });
      setTitle(""); setWhy(""); setMinimumAction(""); setCad("daily"); setJourneyDays(21); setMeasurement("checkbox"); setTarget("1");
    } catch (e) { setError(e instanceof Error ? e.message : "Could not save this habit. Your local data was not confirmed as saved."); }
    finally { setSaving(false); }
  }
  async function record(h: Habit, note?: string) {
    const existing = logs.find((l) => l.habitId === h.id && l.dateKey === today);
    const method = h.measurementMethod ?? "checkbox";
    const value = resolveHabitEntryValue(method, entryValues[h.id] ?? "", Boolean(note?.includes("five-minute")));
    if (value === null) { setError("Enter the actual count or minutes completed before logging."); return; }
    setLogBusyHabit(h.id);
    try { await store.put("habit_logs", { ...(existing ? { id: existing.id } : {}), habitId: h.id, dateKey: today, value, note }); setError(""); }
    catch (e) { setError(e instanceof Error ? e.message : "Could not save today's habit entry."); }
    finally { setLogBusyHabit(""); }
  }
  async function archiveHabit(h: Habit) {
    try { const updated = await store.patch("habits", h.id, { active: false }); if (!updated) throw new Error("This habit could not be found. Refresh the list and try again."); setError(""); }
    catch (e) { setError(e instanceof Error ? e.message : "Could not archive this habit."); }
  }
  function startFiveSeconds(h: Habit) { setCountdownHabit(h.id); setStartReady(false); setCountdown(FIVE_SECOND_START_COUNTDOWN_SECONDS); }
  function startFiveMinutes(h: Habit) { setFocusHabit(h.id); setFocusDone(false); setFocusSeconds(FIVE_MINUTE_ACTION_SECONDS); }

  return (
    <Screen>
      <Stack.Screen options={{ title: "Habits" }} />
      <Title sub="Build consistency through 21–63-day milestones, tiny actions, and immediate starts.">Habits</Title>
      <Card>
        <Text style={{ color: c.accent, fontWeight: "800", letterSpacing: 1, marginBottom: 8 }}>CREATE A ROUTINE</Text>
        <Field label="Habit name" value={title} onChangeText={setTitle} placeholder="e.g. Read for 20 minutes" maxLength={120} error={title.length > 0 && !isValidHabitTitle(title) ? "Use 2–120 characters." : undefined} />
        <Field label="Why does this matter?" value={why} onChangeText={setWhy} placeholder="Connect this habit to something meaningful" multiline maxLength={1000} />
        <Field label="Smallest useful action" value={minimumAction} onChangeText={setMinimumAction} placeholder="e.g. Read one page" maxLength={240} />
        <Body muted>Frequency</Body><Row wrap style={{ marginTop: 8, marginBottom: 12 }}>{(["daily", "weekly"] as const).map((x) => <Chip key={x} label={x} on={cad === x} onPress={() => setCad(x)} />)}</Row>
        <Body muted>Journey length</Body><Row wrap style={{ marginTop: 8, marginBottom: 12 }}>{([21, 42, 63] as const).map((x) => <Chip key={x} label={`${x} days`} on={journeyDays === x} onPress={() => setJourneyDays(x)} />)}</Row>
        <Body muted>Measurement</Body><Row wrap style={{ marginTop: 8, marginBottom: 12 }}>{(["checkbox", "count", "minutes"] as const).map((x) => <Chip key={x} label={x === "checkbox" ? "Done / not done" : x} on={measurement === x} onPress={() => setMeasurement(x)} />)}</Row>
        {measurement !== "checkbox" && <Field label="Target" value={target} onChangeText={setTarget} keyboardType="decimal-pad" placeholder="1" />}
        {error ? <Body style={{ color: c.bad, marginBottom: 10 }}>{error}</Body> : null}
        <Btn label="Add habit" busy={saving} disabled={!isValidHabitTitle(title) || !Number.isFinite(Number(target)) || Number(target) <= 0} onPress={() => void createHabit()} />
        <Body muted style={{ marginTop: 10, fontSize: 12 }}>21, 42, and 63 days are flexible checkpoints, not guaranteed habit-formation deadlines. A missed day is feedback, not failure.</Body>
      </Card>
      {loading ? <Card><Body muted>Loading your habits…</Body></Card> : habits.length === 0 ? <Empty title="No habits yet" hint="Create one small routine above. Start with a minimum action you can repeat." /> : habits.map((h) => {
        const done = logs.some((l) => l.habitId === h.id && l.dateKey === today); const s = streak(logs, h.id);
        const journey = habitJourneyProgress(h.startedAt, h.journeyDays ?? 21); const method = h.measurementMethod ?? "checkbox";
        const isCountdown = countdownHabit === h.id && countdown !== null; const ready = countdownHabit === h.id && startReady;
        const isFocus = focusHabit === h.id && focusSeconds !== null; const focusFinished = focusHabit === h.id && focusDone;
        return <Card key={h.id}>
          <Row><Body style={{ flex: 1, color: c.text, fontWeight: "700" }}>{h.title}</Body><Pill label={s ? `${s}-day streak` : h.cadence} tone={s ? "ok" : undefined} /></Row>
          {h.why ? <Body muted style={{ marginTop: 6 }}>{h.why}</Body> : null}
          <View style={{ marginTop: 14, marginBottom: 8 }}><Row style={{ justifyContent: "space-between" }}><Body style={{ color: c.accent, fontWeight: "700" }}>{h.journeyDays ?? 21}-day journey</Body><Body muted>Day {journey.day} / {journey.journeyDays}</Body></Row><View style={{ marginTop: 8 }}><Bar value={journey.percent} /></View><Body muted style={{ fontSize: 12, marginTop: 6 }}>{journey.complete ? "Milestone reached. Review and choose your next checkpoint." : `${journey.journeyDays - journey.day} days to your selected milestone. Keep the next action small.`}</Body></View>
          <Body muted style={{ marginTop: 8 }}>Minimum action: {h.minimumAction || "Do the smallest useful version of this habit."}</Body>
          {method !== "checkbox" ? <Field label={`Today's actual ${method}`} value={entryValues[h.id] ?? ""} onChangeText={(value) => setEntryValues((old) => ({ ...old, [h.id]: value }))} keyboardType="decimal-pad" placeholder={`Enter actual ${method}`} /> : null}
          <Row wrap style={{ marginTop: 12 }}><Btn small kind={done ? "secondary" : "primary"} label={done ? "Update today's log ✓" : "Log today"} busy={logBusyHabit === h.id} onPress={() => void record(h)} /><Btn small kind="secondary" label="5-second start" disabled={isCountdown} onPress={() => startFiveSeconds(h)} /><Btn small kind="secondary" label="5-minute action" disabled={isFocus} onPress={() => startFiveMinutes(h)} /><Btn small kind="quiet" label="Archive" onPress={() => Alert.alert("Archive habit?", `${h.title} and its history will be retained.`, [{ text: "Cancel", style: "cancel" }, { text: "Archive", style: "destructive", onPress: () => void archiveHabit(h) }])} /></Row>
          {isCountdown ? <Body style={{ color: c.warn, marginTop: 12 }}>Take one breath. Start in {countdown}…</Body> : null}
          {ready ? <View style={{ marginTop: 10 }}><Body style={{ color: c.accent }}>Five seconds are up. Begin the first tiny action now.</Body><Btn small label="I am starting now" onPress={() => { setStartReady(false); setStartedNowHabit(h.id); }} /></View> : null}
          {startedNowHabit === h.id ? <Body style={{ color: c.accent, marginTop: 10 }}>You have started. Keep going, then log the habit when you complete it.</Body> : null}
          {isFocus ? <Row style={{ marginTop: 12, justifyContent: "space-between" }}><Body style={{ color: c.warn, flex: 1 }}>Five-minute focus: {String(Math.floor(focusSeconds / 60)).padStart(2, "0")}:{String(focusSeconds % 60).padStart(2, "0")} remaining</Body><Btn small kind="quiet" label="Stop timer" onPress={() => setFocusSeconds(null)} /></Row> : null}
          {focusFinished ? <View style={{ marginTop: 10 }}><Body style={{ color: c.accent }}>Five minutes complete. {method === "count" ? "Enter the actual count above, then record it." : "Record your minimum action?"}</Body><Btn small label="Record 5-minute action" onPress={() => { if (method === "count" && !(Number(entryValues[h.id]) > 0)) { void record(h, "Completed a five-minute minimum action."); return; } setFocusDone(false); void record(h, "Completed a five-minute minimum action."); }} /></View> : null}
          {done ? <Body muted style={{ marginTop: 10 }}>Today's entry: {logs.find((l) => l.habitId === h.id && l.dateKey === today)?.value ?? 1} · {logs.find((l) => l.habitId === h.id && l.dateKey === today)?.note ?? "Recorded"}</Body> : null}
          <HabitControls habit={h} checkedToday={done} today={today} />
        </Card>;
      })}
      {habitRecords.some((h) => h.active === false) ? <><Title sub="Restore a habit you archived by mistake.">Archived</Title>{habitRecords.filter((h) => h.active === false).map((h) => <ArchivedHabit key={h.id} habit={h} />)}</> : null}
    </Screen>
  );
}
