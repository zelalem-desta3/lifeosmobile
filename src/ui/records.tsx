import { useEffect, useRef, useState, type ReactNode } from "react";
import { Alert, View } from "react-native";
import { Body, Btn, Card, Chip, Field, Pill, Row } from "./kit";
import { c } from "./theme";
import { useApp } from "../state/AppProvider";
import { isClosedTask, isOverdue } from "../domain/logic";
import type { Evidence, Milestone, Task } from "../domain/types";

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const PRIORITIES: Task["priority"][] = ["low", "medium", "high", "critical"];

/** "Done" and other quick changes show an Undo bar for a few seconds. */
export function useUndo() {
  const [u, setU] = useState<{ label: string; undo: () => Promise<unknown> } | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const clear = () => { if (timer.current) clearTimeout(timer.current); timer.current = null; };
  useEffect(() => clear, []);
  const show = (label: string, undo: () => Promise<unknown>) => { clear(); setU({ label, undo }); timer.current = setTimeout(() => setU(null), 8000); };
  const bar = u ? <View style={{ position: "absolute", left: 12, right: 12, bottom: 12 }}>
    <Card tone="accent"><Row style={{ alignItems: "center" }}>
      <Body style={{ flex: 1, color: c.text }}>{u.label}</Body>
      <Btn small label="Undo" onPress={() => { const f = u.undo; clear(); setU(null); void f(); }} />
    </Row></Card>
  </View> : null;
  return { show, bar };
}

/** Wraps a screen so the undo bar floats above its content. */
export function WithUndo({ children, bar }: { children: ReactNode; bar: ReactNode }) {
  return <View style={{ flex: 1 }}>{children}{bar}</View>;
}

const confirm = (title: string, message: string, onYes: () => void) =>
  Alert.alert(title, message, [{ text: "Cancel", style: "cancel" }, { text: "Delete", style: "destructive", onPress: onYes }]);

export function TaskCard({ task, goalName, undo }: { task: Task; goalName?: string; undo: (label: string, fn: () => Promise<unknown>) => void }) {
  const { act } = useApp();
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(task.title);
  const [due, setDue] = useState(task.dueAt?.slice(0, 10) ?? "");
  const [priority, setPriority] = useState<Task["priority"]>(task.priority);
  const [err, setErr] = useState<string | null>(null);
  const closed = isClosedTask(task);

  function begin() { setTitle(task.title); setDue(task.dueAt?.slice(0, 10) ?? ""); setPriority(task.priority); setErr(null); setEditing(true); }
  async function save() {
    if (!title.trim()) return setErr("Write the task first.");
    if (due && !DATE_RE.test(due)) return setErr("Due date must look like 2026-12-31.");
    try { await act.updateTask(task.id, { title, dueAt: due || null, priority }); setEditing(false); } catch { setErr("Could not save. Try again."); }
  }
  const done = async () => { await act.completeTask(task.id); undo("Task marked done", () => act.reopenTask(task.id)); };

  if (editing) return <Card>
    <Field label="Task" value={title} onChangeText={setTitle} />
    <Field label="Due date" value={due} onChangeText={setDue} placeholder="YYYY-MM-DD (optional)" />
    <Row wrap style={{ marginBottom: 10 }}>{PRIORITIES.map((p) => <Chip key={p} label={p} on={priority === p} onPress={() => setPriority(p)} />)}</Row>
    {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
    <Row><Btn small label="Save" onPress={() => void save()} /><Btn small kind="quiet" label="Cancel" onPress={() => setEditing(false)} /></Row>
  </Card>;

  return <Card>
    <Body style={{ color: c.text, fontWeight: "600", textDecorationLine: closed ? "line-through" : "none" }}>{task.title}</Body>
    <Row wrap style={{ marginTop: 4 }}>
      <Pill label={task.priority} tone={task.priority === "critical" || task.priority === "high" ? "warn" : undefined} />
      {isOverdue(task) ? <Pill label="overdue" tone="bad" /> : null}
      {task.dueAt ? <Pill label={task.dueAt.slice(0, 10)} /> : null}
      {goalName ? <Pill label={goalName.slice(0, 24)} /> : null}
      {task.status === "completed" ? <Pill label="done" tone="ok" /> : null}
    </Row>
    <Row wrap style={{ marginTop: 10 }}>
      {closed ? <Btn small kind="secondary" label="Undo done" onPress={() => void act.reopenTask(task.id)} /> : <Btn small label="Done" onPress={() => void done()} />}
      <Btn small kind="secondary" label="Edit" onPress={begin} />
      <Btn small kind="danger" label="Delete" onPress={() => confirm("Delete task?", `“${task.title}” will be removed from this phone.`, () => void act.deleteTask(task.id))} />
    </Row>
  </Card>;
}

export function MilestoneCard({ milestone, locked, undo }: { milestone: Milestone; locked?: boolean; undo: (label: string, fn: () => Promise<unknown>) => void }) {
  const { act } = useApp();
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(milestone.title);
  const [date, setDate] = useState(milestone.targetDate?.slice(0, 10) ?? "");
  const [err, setErr] = useState<string | null>(null);
  async function save() {
    if (!title.trim()) return setErr("Write the milestone first.");
    if (date && !DATE_RE.test(date)) return setErr("Target date must look like 2026-12-31.");
    try { await act.updateMilestone(milestone.id, { title, targetDate: date || null }); setEditing(false); } catch { setErr("Could not save. Try again."); }
  }
  if (editing) return <Card>
    <Field label="Milestone" value={title} onChangeText={setTitle} />
    <Field label="Target date" value={date} onChangeText={setDate} placeholder="YYYY-MM-DD (optional)" />
    {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
    <Row><Btn small label="Save" onPress={() => void save()} /><Btn small kind="quiet" label="Cancel" onPress={() => setEditing(false)} /></Row>
  </Card>;
  return <Card>
    <Body style={{ color: c.text, textDecorationLine: milestone.completed ? "line-through" : "none" }}>{milestone.title}</Body>
    {milestone.targetDate ? <Body muted style={{ fontSize: 12 }}>target {milestone.targetDate.slice(0, 10)}</Body> : null}
    <Row wrap style={{ marginTop: 8 }}>
      {milestone.completed
        ? <Btn small kind="secondary" label="Undo done" onPress={() => void act.uncompleteMilestone(milestone.id)} />
        : locked ? null : <Btn small label="Done" onPress={() => { void act.completeMilestone(milestone.id); undo("Milestone marked done", () => act.uncompleteMilestone(milestone.id)); }} />}
      <Btn small kind="secondary" label="Edit" onPress={() => { setTitle(milestone.title); setDate(milestone.targetDate?.slice(0, 10) ?? ""); setErr(null); setEditing(true); }} />
      <Btn small kind="danger" label="Delete" onPress={() => confirm("Delete milestone?", "Its tasks stay, but are no longer linked to it.", () => void act.deleteMilestone(milestone.id))} />
    </Row>
  </Card>;
}

export function EvidenceCard({ evidence, unit }: { evidence: Evidence; unit?: string }) {
  const { act } = useApp();
  const [editing, setEditing] = useState(false);
  const [note, setNote] = useState(evidence.note ?? "");
  const [value, setValue] = useState(evidence.value === undefined ? "" : String(evidence.value));
  const [err, setErr] = useState<string | null>(null);
  async function save() {
    const v = value.trim() === "" ? null : Number(value);
    if (v !== null && !Number.isFinite(v)) return setErr("Value must be a number.");
    if (!note.trim() && v === null) return setErr("Keep a note or a measured value.");
    try { await act.updateEvidence(evidence.id, { note, value: v }); setEditing(false); } catch { setErr("Could not save. Try again."); }
  }
  if (editing) return <Card>
    <Field label="Note" value={note} onChangeText={setNote} multiline />
    <Field label={`Measured value${unit ? ` (${unit})` : ""}`} value={value} onChangeText={setValue} keyboardType="decimal-pad" />
    {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
    <Row><Btn small label="Save" onPress={() => void save()} /><Btn small kind="quiet" label="Cancel" onPress={() => setEditing(false)} /></Row>
  </Card>;
  return <Card>
    <Body style={{ color: c.text }}>{evidence.note ?? "Measurement"}{evidence.value !== undefined ? ` · ${evidence.value} ${evidence.unit ?? ""}` : ""}</Body>
    <Body muted style={{ fontSize: 12 }}>{new Date(evidence.createdAt).toLocaleDateString()}</Body>
    <Row wrap style={{ marginTop: 8 }}>
      <Btn small kind="secondary" label="Edit" onPress={() => { setNote(evidence.note ?? ""); setValue(evidence.value === undefined ? "" : String(evidence.value)); setErr(null); setEditing(true); }} />
      <Btn small kind="danger" label="Delete" onPress={() => confirm("Delete this entry?", "If it was a measured reading, the goal's current value goes back to the previous reading.", () => void act.deleteEvidence(evidence.id))} />
    </Row>
  </Card>;
}

import type { Habit } from "../domain/types";
export function HabitControls({ habit, checkedToday, today }: { habit: Habit; checkedToday: boolean; today: string }) {
  const { act } = useApp();
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(habit.title);
  const [why, setWhy] = useState(habit.why ?? "");
  const [min, setMin] = useState(habit.minimumAction ?? "");
  const [target, setTarget] = useState(String(habit.target ?? 1));
  const [err, setErr] = useState<string | null>(null);
  async function save() {
    const t = Number(target);
    if (title.trim().length < 2) return setErr("Habit name needs at least 2 characters.");
    if (habit.measurementMethod && habit.measurementMethod !== "checkbox" && !(t > 0)) return setErr("Target must be greater than zero.");
    try { await act.updateHabit(habit.id, { title, why, minimumAction: min, ...(t > 0 ? { target: t } : {}) }); setEditing(false); } catch { setErr("Could not save. Try again."); }
  }
  if (editing) return <View style={{ marginTop: 12 }}>
    <Field label="Habit name" value={title} onChangeText={setTitle} maxLength={120} />
    <Field label="Why does this matter?" value={why} onChangeText={setWhy} multiline />
    <Field label="Smallest useful action" value={min} onChangeText={setMin} />
    {habit.measurementMethod && habit.measurementMethod !== "checkbox" ? <Field label="Target" value={target} onChangeText={setTarget} keyboardType="decimal-pad" /> : null}
    {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
    <Row><Btn small label="Save" onPress={() => void save()} /><Btn small kind="quiet" label="Cancel" onPress={() => setEditing(false)} /></Row>
  </View>;
  return <Row wrap style={{ marginTop: 10 }}>
    {checkedToday ? <Btn small kind="secondary" label="Undo today's check-in" onPress={() => void act.removeHabitLog(habit.id, today)} /> : null}
    <Btn small kind="secondary" label="Edit" onPress={() => { setTitle(habit.title); setWhy(habit.why ?? ""); setMin(habit.minimumAction ?? ""); setTarget(String(habit.target ?? 1)); setErr(null); setEditing(true); }} />
    <Btn small kind="danger" label="Delete" onPress={() => confirm("Delete habit?", "The habit and all its check-ins will be removed from this phone. Archive it instead to keep the history.", () => void act.deleteHabit(habit.id))} />
  </Row>;
}

export function ArchivedHabit({ habit }: { habit: Habit }) {
  const { act } = useApp();
  return <Card>
    <Row style={{ alignItems: "center" }}>
      <Body style={{ flex: 1, color: c.text }}>{habit.title}</Body>
      <Btn small kind="secondary" label="Restore" onPress={() => void act.restoreHabit(habit.id)} />
    </Row>
  </Card>;
}
