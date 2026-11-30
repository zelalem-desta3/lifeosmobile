import { c, themed } from "../src/ui/theme";
import { useCallback, useEffect, useState } from "react";
import { ActivityIndicator, Alert, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from "react-native";
import { mobileApi } from "../src/api/client";
import { DateField } from "../src/ui/DateField";
import { parseNaturalDate } from "../src/domain/natural-date";

type Task = { _id: string; title: string; status: string; priority: string; dueAt?: string; scheduledStart?: string; estimatedMinutes?: number; version?: number };
export default function PlannerScreen() {
  const [tasks, setTasks] = useState<Task[]>([]);
  const [title, setTitle] = useState("");
  const [dueDate, setDueDate] = useState("");
  const [datePhrase, setDatePhrase] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const load = useCallback(async () => {
    setBusy(true); setError("");
    try { const result = await mobileApi.get<{ items: Task[] }>("/tasks?page=1&limit=100"); setTasks(result.items ?? []); }
    catch (e) { setError(e instanceof Error ? e.message : "Could not load tasks."); }
    finally { setBusy(false); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  async function createTask() {
    if (!title.trim()) return;
    setBusy(true); setError("");
    try {
      const resolvedDate = parseNaturalDate(datePhrase) ?? dueDate;
      await mobileApi.post("/tasks", { title: title.trim(), priority: "medium", ...(resolvedDate ? { dueAt: new Date(`${resolvedDate}T23:00:00`).toISOString() } : {}) });
      setTitle(""); setDueDate(""); setDatePhrase(""); await load();
    } catch (e) { setError(e instanceof Error ? e.message : "Task creation needs connectivity."); }
    finally { setBusy(false); }
  }

  async function setStatus(task: Task, status: string) {
    try {
      await mobileApi.patch(`/tasks/${task._id}`, { status, ...(task.version ? { expectedVersion: task.version } : {}) });
      await load();
    } catch (e) { Alert.alert("Task update needs review", e instanceof Error ? e.message : "The task could not be updated. Refresh before retrying."); }
  }

  return <ScrollView contentContainerStyle={s.container}>
    <Text style={s.brand}>LIFEOS · PLANNER</Text><Text style={s.title}>Turn the plan into action.</Text>
    <View style={s.card}><Text style={s.heading}>Capture a task</Text><TextInput style={s.input} value={title} onChangeText={setTitle} placeholder="What needs to be done?" placeholderTextColor={c.muted} maxLength={200} /><DateField label="Due date" value={dueDate} onChange={setDueDate} placeholder="Choose a date" /><TextInput style={s.input} value={datePhrase} onChangeText={(value) => { setDatePhrase(value); const parsed = parseNaturalDate(value); if (parsed) setDueDate(parsed); }} placeholder="Or type: today, tomorrow, next week, 26 June" placeholderTextColor={c.muted} /><Pressable style={s.primary} disabled={busy || !title.trim()} onPress={createTask}><Text style={s.primaryText}>Add task</Text></Pressable></View>
    <View style={s.sectionHead}><Text style={s.heading}>Your tasks</Text><Pressable onPress={load}><Text style={s.link}>Refresh</Text></Pressable></View>
    {error ? <Text style={s.error}>{error}</Text> : null}{busy && <ActivityIndicator color={c.accent} />}
    {tasks.map((task) => <View key={task._id} style={s.card}><Text style={s.cardTitle}>{task.title}</Text><Text style={s.meta}>{task.status.replaceAll("_", " ")} · {task.priority}{task.dueAt ? ` · Due ${new Date(task.dueAt).toLocaleString()}` : " · No due date"}</Text>{task.status !== "completed" && task.status !== "cancelled" && <View style={s.actions}><Pressable style={s.secondary} onPress={() => setStatus(task, "in_progress")}><Text style={s.secondaryText}>Start</Text></Pressable><Pressable style={s.primary} onPress={() => setStatus(task, "completed")}><Text style={s.primaryText}>Complete</Text></Pressable><Pressable style={s.secondary} onPress={() => setStatus(task, "blocked")}><Text style={s.secondaryText}>Block</Text></Pressable></View>}</View>)}
    {!busy && tasks.length === 0 && <Text style={s.empty}>No tasks yet. Approve a strategy or capture your first task.</Text>}
    <Text style={s.note}>Task status changes made during a temporary network outage are queued locally. Stale edits are marked as conflicts and require review; they are never silently forced over newer server data.</Text>
  </ScrollView>;
}
const s = themed(() => StyleSheet.create({ container: { flexGrow: 1, padding: 22, paddingTop: 58, gap: 14, backgroundColor: c.bg }, brand: { color: c.accent, fontWeight: "900", letterSpacing: 2 }, title: { color: c.text, fontSize: 30, fontWeight: "800", marginBottom: 12 }, heading: { color: c.text, fontSize: 17, fontWeight: "800" }, card: { backgroundColor: c.card, borderColor: c.cardLine, borderWidth: 1, borderRadius: 14, padding: 15, gap: 9 }, cardTitle: { color: c.text, fontSize: 15, fontWeight: "800" }, input: { borderColor: c.cardLine, borderWidth: 1, borderRadius: 10, color: c.text, padding: 13 }, primary: { backgroundColor: c.accent, borderRadius: 10, padding: 11, alignItems: "center" }, primaryText: { color: c.onAccent, fontWeight: "900" }, secondary: { borderColor: c.accent, borderWidth: 1, borderRadius: 10, padding: 10, alignItems: "center" }, secondaryText: { color: c.accent, fontWeight: "700" }, actions: { flexDirection: "row", gap: 8, flexWrap: "wrap" }, sectionHead: { flexDirection: "row", alignItems: "center", justifyContent: "space-between" }, link: { color: c.accent, fontWeight: "700" }, meta: { color: c.sub, fontSize: 11 }, empty: { color: c.sub, padding: 14, backgroundColor: c.card, borderRadius: 12 }, note: { color: c.muted, fontSize: 11, lineHeight: 17, marginTop: 12 }, error: { color: c.badText, backgroundColor: c.badBg, padding: 12, borderRadius: 8 } }));
