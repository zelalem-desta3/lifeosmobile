import { c } from "../../src/ui/theme";
import { router } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { Pressable, View } from "react-native";
import { Body, Bar, Btn, Card, Eyebrow, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { useApp, useCollection } from "../../src/state/AppProvider";
import type { Checkin, Goal, Habit, HabitLog, Task } from "../../src/domain/types";
import { checkinStreak, dateKey, isClosedTask, isOverdue, nextBestAction, outcomePercent } from "../../src/domain/logic";

export default function Today() {
  const { act } = useApp();
  const { items: goals } = useCollection<Goal>("goals");
  const { items: tasks } = useCollection<Task>("tasks");
  const { items: checkins } = useCollection<Checkin>("checkins");
  const { items: habits } = useCollection<Habit>("habits");
  const { items: logs } = useCollection<HabitLog>("habit_logs");
  const active = goals.filter((g) => g.status === "active");
  const next = nextBestAction(tasks);
  const open = tasks.filter((t) => !isClosedTask(t));
  const overdue = open.filter((t) => isOverdue(t));
  const today = dateKey();
  const habitsDone = habits.filter((h) => logs.some((l) => l.habitId === h.id && l.dateKey === today)).length;
  const hour = new Date().getHours();

  return (
    <Screen>
      <Row style={{ justifyContent: "space-between", alignItems: "center", marginBottom: 6 }}><View><Eyebrow>{new Date().toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" })}</Eyebrow><Title sub="A clear view of what matters today.">{hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening"}</Title></View><Pressable accessibilityRole="button" accessibilityLabel="Open settings" onPress={() => router.push("/settings")} style={{ width: 42, height: 42, borderRadius: 21, backgroundColor: c.surface2, alignItems: "center", justifyContent: "center", marginBottom: 14 }}><Ionicons name="settings-outline" size={20} color={c.accent} /></Pressable></Row>
      <Row wrap style={{ marginBottom: 12 }}><Btn small label="New goal" onPress={() => router.push("/goal/new")} /><Btn small kind="secondary" label="Command Center" onPress={() => router.push("/command-center")} /><Btn small kind="secondary" label="Ask coach" onPress={() => router.push("/(tabs)/coach")} /></Row>

      <Card tone="accent" style={{ padding: 18 }}>
        <Eyebrow>Next best action</Eyebrow>
        {next ? <>
          <Body style={{ color: c.text, fontWeight: "700", fontSize: 18 }}>{next.title}</Body>
          <Row wrap style={{ marginVertical: 8 }}><Pill label={next.priority} tone={next.priority === "critical" || next.priority === "high" ? "warn" : undefined} />{isOverdue(next) ? <Pill label="overdue" tone="bad" /> : null}{next.dueAt ? <Pill label={`due ${next.dueAt.slice(0, 10)}`} /> : null}</Row>
          <Row><Btn small label="Done" onPress={() => void act.completeTask(next.id)} />{next.status === "not_started" ? <Btn small kind="secondary" label="Start" onPress={() => void act.startTask(next.id)} /> : null}</Row>
        </> : <><Body>No open tasks. Create a goal and break it into actions.</Body><Btn small label="New goal" onPress={() => router.push("/goal/new")} /></>}
      </Card>

      <Row gap={10} style={{ marginBottom: 12 }}>
        {[["Open tasks", String(open.length)], ["Overdue", String(overdue.length)], ["Habits", habits.length ? `${habitsDone}/${habits.length}` : "–"]].map(([k, v]) =>
          <Card key={k} style={{ flex: 1, marginBottom: 0, alignItems: "center" }}><Body style={{ fontSize: 24, fontWeight: "800", color: k === "Overdue" && overdue.length ? c.bad : c.text }}>{v}</Body><Body muted style={{ fontSize: 12 }}>{k}</Body></Card>)}
      </Row>

      <Eyebrow>Active goals</Eyebrow>
      {active.length === 0 ? <Card><Body muted>No active goals yet.</Body></Card> : active.slice(0, 5).map((g) => {
        const pct = outcomePercent(g);
        const streak = checkinStreak(checkins.filter((x) => x.goalId === g.id));
        return <Card key={g.id}>
          <Body style={{ color: c.text, fontWeight: "700" }} >{g.title}</Body>
          {pct !== null ? <><Bar value={pct} /><Body muted style={{ fontSize: 12 }}>{pct}% of measured outcome</Body></> : <Body muted style={{ fontSize: 12 }}>No measurable outcome set</Body>}
          <Row style={{ marginTop: 8 }}><Pill label={streak ? `${streak}-day streak` : "no streak"} tone={streak ? "ok" : undefined} /><Btn small kind="quiet" label="Open lifecycle" onPress={() => router.push(`/goal/${g.id}`)} /></Row>
        </Card>;
      })}
    </Screen>
  );
}
