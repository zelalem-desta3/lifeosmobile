import { router, Stack } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { Pressable, Text, View } from "react-native";
import { useCollection } from "../src/state/AppProvider";
import { Body, Card, Eyebrow, Pill, Row, Screen, Title } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import type { Goal, Task, Habit, HabitLog } from "../src/domain/types";
import { dateKey, isOverdue } from "../src/domain/logic";
import { FEATURE_LINKS } from "../src/features/catalog";
import type { Doc } from "../src/db/store";

function Tile({ title, detail, icon, href }: { title: string; detail: string; icon: keyof typeof Ionicons.glyphMap; href: string }) {
  return <Pressable accessibilityRole="button" onPress={() => router.push(href as never)} style={({ pressed }) => ({ width: "48.5%", backgroundColor: c.surface, borderColor: c.line, borderWidth: 1, borderRadius: 16, padding: 13, gap: 8, opacity: pressed ? 0.75 : 1 })}>
    <View style={{ width: 34, height: 34, borderRadius: 11, backgroundColor: c.accentSoft, alignItems: "center", justifyContent: "center" }}><Ionicons name={icon} size={18} color={c.accent} /></View>
    <View style={{ gap: 3 }}><Text style={{ color: c.text, fontWeight: "800", fontSize: 14 }}>{title}</Text><Text style={{ color: c.muted, fontSize: 11, lineHeight: 15 }}>{detail}</Text></View>
  </Pressable>;
}

export default function CommandCenter() {
  const { items: goals } = useCollection<Goal>("goals");
  const { items: tasks } = useCollection<Task>("tasks");
  const { items: habits } = useCollection<Habit>("habits");
  const { items: habitLogs } = useCollection<HabitLog>("habit_logs");
  const { items: projects } = useCollection<Doc>("execution_projects");
  const { items: notes } = useCollection<Doc>("knowledge_notes");
  const { items: sessions } = useCollection<Doc>("focus_sessions");
  const { items: finance } = useCollection<Doc>("finance_entries");
  const openTasks = tasks.filter((x) => !["completed", "skipped", "cancelled"].includes(x.status));
  const overdue = openTasks.filter((x) => isOverdue(x));
  const activeGoals = goals.filter((x) => x.status === "active");
  const todayKey = dateKey();
  const activeHabits = habits.filter((x) => x.active !== false);
  const completedHabits = activeHabits.filter((habit) => habitLogs.some((log) => log.habitId === habit.id && log.dateKey === todayKey)).length;
  const todaySessions = sessions.filter((x) => String(x.date ?? new Date(x.createdAt).toISOString().slice(0, 10)) === todayKey);
  const todayFocus = todaySessions.reduce((n, x) => n + Number(x.minutes ?? 0), 0);
  const financeTotals = Array.from(finance.reduce((map, entry) => { const currency = String(entry.currency ?? "ETB"); const row = map.get(currency) ?? { income: 0, expense: 0 }; if (entry.status === "Income") row.income += Number(entry.amount ?? 0); else if (entry.status !== "Transfer") row.expense += Number(entry.amount ?? 0); map.set(currency, row); return map; }, new Map<string, { income: number; expense: number }>()).entries());

  return <Screen>
    <Stack.Screen options={{ title: "LIFEOS Command Center" }} />
    <Eyebrow>YOUR PERSONAL OPERATING SYSTEM</Eyebrow>
    <Title sub="One calm view of your priorities, progress and resources.">Command Center</Title>
    <Card tone="accent" style={{ padding: 17 }}>
      <Row style={{ justifyContent: "space-between", alignItems: "flex-start" }}><View style={{ flex: 1, gap: 4 }}><Eyebrow>TODAY'S CONTROL PANEL</Eyebrow><Text style={{ color: c.text, fontSize: 18, fontWeight: "900" }}>{new Date().toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" })}</Text><Body muted style={{ fontSize: 12 }}>Choose fewer priorities. Finish what matters.</Body></View><Ionicons name="compass-outline" size={32} color={c.accent} /></Row>
      <Row wrap style={{ marginTop: 13, gap: 7 }}><Pill label={`${activeGoals.length} active goals`} tone="info"/><Pill label={`${openTasks.length} open tasks`} tone={overdue.length ? "warn" : "ok"}/>{overdue.length > 0 ? <Pill label={`${overdue.length} overdue`} tone="bad"/> : null}</Row>
    </Card>
    <View style={{ flexDirection: "row", flexWrap: "wrap", justifyContent: "space-between", gap: 9 }}>
      {[{ label: "Active goals", value: activeGoals.length, icon: "flag-outline" as const }, { label: "Open tasks", value: openTasks.length, icon: "checkbox-outline" as const }, { label: "Projects", value: projects.filter((x) => x.status !== "Completed").length, icon: "layers-outline" as const }, { label: "Focus today", value: `${todayFocus}m`, icon: "timer-outline" as const }, { label: "Habits today", value: `${completedHabits}/${activeHabits.length}`, icon: "repeat-outline" as const }].map((x) => <Card key={x.label} style={{ width: "48.5%", marginBottom: 0, padding: 13 }}><Row style={{ justifyContent: "space-between" }}><Body muted style={{ fontSize: 12 }}>{x.label}</Body><Ionicons name={x.icon} size={16} color={c.accent}/></Row><Text style={{ color: c.text, fontSize: 25, fontWeight: "900", marginTop: 5 }}>{x.value}</Text></Card>)}
    </View>
    <Card>
      <Eyebrow>RESOURCE SNAPSHOT</Eyebrow>
      <Row style={{ justifyContent: "space-between", marginTop: 4 }}><Body muted>Knowledge notes</Body><Body style={{ color: c.text, fontWeight: "800" }}>{notes.length}</Body></Row>
      <Row style={{ justifyContent: "space-between", marginTop: 5 }}><Body muted>Focus sessions</Body><Body style={{ color: c.text, fontWeight: "800" }}>{sessions.length}</Body></Row>
      {financeTotals.length === 0 ? <Row style={{ justifyContent: "space-between", marginTop: 5 }}><Body muted>Recorded cash flow</Body><Body style={{ color: c.text, fontWeight: "800" }}>No entries</Body></Row> : financeTotals.map(([currency, values]) => <Row key={currency} style={{ justifyContent: "space-between", marginTop: 5 }}><Body muted>{currency} net cash flow</Body><Body style={{ color: values.income - values.expense >= 0 ? c.accent : c.bad, fontWeight: "800" }}>{(values.income - values.expense).toLocaleString()}</Body></Row>)}
      <Body muted style={{ fontSize: 11, marginTop: 8 }}>Currencies are kept separate. This snapshot uses saved entries only and does not reconcile accounts.</Body>
    </Card>
    <Eyebrow>YOUR LIFEOS ENGINES</Eyebrow>
    <View style={{ flexDirection: "row", flexWrap: "wrap", justifyContent: "space-between", gap: 9, marginTop: 6 }}>
      {FEATURE_LINKS.filter((x) => x.id !== "command").map((x) => <Tile key={x.id} title={x.title} detail={x.detail} icon={x.icon} href={String(x.href)} />)}
    </View>
    <Card tone="warn" style={{ marginTop: 14 }}><Body style={{ color: c.text, fontWeight: "800" }}>Your data, your control</Body><Body muted style={{ fontSize: 12, marginTop: 4 }}>Most new modules save to this device. Secure Vault secrets are stored separately using the operating system's protected credential storage and are not included in ordinary SQLite exports.</Body></Card>
  </Screen>;
}
