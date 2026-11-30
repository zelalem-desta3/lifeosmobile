import { useEffect, useRef, useState } from "react";
import { Alert, Text, View } from "react-native";
import { Stack } from "expo-router";
import { Body, Btn, Card, Chip, Eyebrow, Field, Row, Screen, Title, Pill, Empty } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import { useApp, useCollection } from "../src/state/AppProvider";
import type { Doc } from "../src/db/store";
import { dateKey } from "../src/domain/logic";


function FocusTimer() {
  const { store } = useApp();
  const { items } = useCollection<Doc>("focus_sessions");
  const [minutes, setMinutes] = useState(25);
  const [remaining, setRemaining] = useState(25 * 60);
  const [running, setRunning] = useState(false);
  const [title, setTitle] = useState("");
  const [startedAt, setStartedAt] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  const interval = useRef<ReturnType<typeof setInterval> | null>(null);
  useEffect(() => {
    if (!running) return;
    interval.current = setInterval(() => setRemaining((value) => Math.max(0, value - 1)), 1000);
    return () => { if (interval.current) clearInterval(interval.current); };
  }, [running]);
  useEffect(() => { if (remaining === 0 && startedAt !== null) { setRunning(false); Alert.alert("Focus block complete", "Your timer reached zero. Save the session to your focus history."); } }, [remaining, startedAt]);
  const elapsed = Math.max(0, minutes * 60 - remaining);
  const today = dateKey();
  const todayMinutes = items.filter((x) => String(x.date ?? "") === today).reduce((n, x) => n + Number(x.minutes ?? 0), 0);
  function reset(next = minutes) { setRunning(false); setMinutes(next); setRemaining(next * 60); setStartedAt(null); }
  async function finish() {
    const actual = Math.max(1, Math.round(elapsed / 60));
    setSaving(true);
    try { await store.put("focus_sessions", { title: title.trim() || "Focused work", minutes: actual, plannedMinutes: minutes, category: "Deep work", date: today, status: remaining === 0 ? "Completed" : "Interrupted", note: "Recorded from LIFEOS focus timer." }); reset(); setTitle(""); }
    catch (e) { Alert.alert("Session not saved", e instanceof Error ? e.message : "Please retry."); }
    finally { setSaving(false); }
  }
  const clock = `${String(Math.floor(remaining / 60)).padStart(2, "0")}:${String(remaining % 60).padStart(2, "0")}`;
  return <Card tone="accent">
    <Eyebrow>FOCUS TIMER</Eyebrow>
    <Field label="What will you focus on?" value={title} onChangeText={setTitle} placeholder="One outcome, one session" maxLength={140}/>
    <Row wrap style={{ gap: 7, marginBottom: 10 }}>{[15, 25, 50].map((n) => <Chip key={n} label={`${n} min`} on={minutes === n} onPress={() => reset(n)}/>)}</Row>
    <View style={{ alignItems: "center", paddingVertical: 14 }}><Text style={{ color: c.text, fontSize: 54, fontWeight: "900", fontVariant: ["tabular-nums"] }}>{clock}</Text><Body muted style={{ fontSize: 12 }}>{running ? "Stay with one task. You can pause whenever needed." : remaining === 0 ? "Time is up. Save your session." : "Choose one meaningful task and begin."}</Body></View>
    <Row wrap style={{ gap: 8 }}>
      {!running && remaining > 0 ? <Btn label={startedAt ? "Resume" : "Start focus"} onPress={() => { if (!startedAt) setStartedAt(Date.now()); setRunning(true); }}/> : null}
      {running ? <Btn label="Pause" kind="secondary" onPress={() => setRunning(false)}/> : null}
      {startedAt !== null ? <Btn label="Save session" busy={saving} onPress={() => void finish()}/> : null}
      <Btn label="Reset" kind="quiet" onPress={() => reset()}/>
    </Row>
    <Body muted style={{ fontSize: 11, marginTop: 8 }}>A timer session is saved only when you choose Save session. Leaving this screen may stop the timer; the app does not run a guaranteed background timer.</Body>
    <Row style={{ justifyContent: "space-between", marginTop: 12 }}><Body muted>Focus logged today</Body><Body style={{ color: c.text, fontWeight: "900" }}>{todayMinutes} min</Body></Row>
  </Card>;
}
function FocusHistory() {
  const { items, loading } = useCollection<Doc>("focus_sessions");
  return <View style={{ marginTop: 14 }}><Eyebrow>SESSION HISTORY</Eyebrow>{loading ? <Card><Body muted>Loading sessions…</Body></Card> : items.length === 0 ? <Empty title="No focus sessions yet" hint="Complete a timer block to start building your attention history."/> : items.slice(0, 30).map((item) => <Card key={item.id}><Row style={{ justifyContent: "space-between" }}><Body style={{ color: c.text, fontWeight: "800", flex: 1 }}>{String(item.title ?? "Focus session")}</Body><Pill label={String(item.status ?? "Completed")} tone={item.status === "Completed" ? "ok" : "warn"}/></Row><Body muted style={{ fontSize: 12, marginTop: 4 }}>{Number(item.minutes ?? 0)} minutes · {String(item.date ?? "")}</Body>{typeof item.note === "string" ? <Body muted style={{ fontSize: 12, marginTop: 4 }}>{item.note}</Body> : null}</Card>)}</View>;
}
export default function Focus() { return <Screen><Stack.Screen options={{ title: "Time & Focus" }}/><Title sub="Protect attention with deliberate, measurable work blocks.">Time & Focus</Title><FocusTimer/><FocusHistory/></Screen>; }
