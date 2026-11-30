import { useState } from "react";
import { View } from "react-native";
import { Body, Btn, Card, Chip, Empty, Field, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useApp, useCollection } from "../../src/state/AppProvider";
import type { Goal, Task } from "../../src/domain/types";
import { TaskCard, useUndo, WithUndo } from "../../src/ui/records";
import { isClosedTask, isOverdue, rankOpenTasks } from "../../src/domain/logic";

const VIEWS = ["open", "overdue", "done"] as const;
export default function Planner() {
  const { act } = useApp();
  const { items: tasks } = useCollection<Task>("tasks");
  const { items: goals } = useCollection<Goal>("goals");
  const [view, setView] = useState<(typeof VIEWS)[number]>("open");
  const [title, setTitle] = useState(""); const [due, setDue] = useState(""); const [goalId, setGoalId] = useState<string | undefined>(); const [err, setErr] = useState<string | null>(null);
  const list = view === "done" ? tasks.filter((t) => t.status === "completed").sort((a, b) => (b.completedAt ?? 0) - (a.completedAt ?? 0)).slice(0, 30)
    : view === "overdue" ? rankOpenTasks(tasks.filter((t) => isOverdue(t))) : rankOpenTasks(tasks.filter((t) => !isClosedTask(t)));
  const { show, bar } = useUndo();
  const gname = (id?: string) => goals.find((g) => g.id === id)?.title;
  async function add() {
    if (!title.trim()) return setErr("Write the task first.");
    if (due && !/^\d{4}-\d{2}-\d{2}$/.test(due)) return setErr("Due date must look like 2026-12-31.");
    await act.addTask({ title: title.trim(), dueAt: due || undefined, goalId }); setTitle(""); setDue(""); setErr(null);
  }
  return (
    <WithUndo bar={bar}><Screen>
      <Title sub="Ranked: overdue first, then priority, then nearest due date.">Planner</Title>
      <Card>
        <Field label="Quick add" value={title} onChangeText={setTitle} placeholder="What needs doing?" />
        <Field label="Due date" value={due} onChangeText={setDue} placeholder="YYYY-MM-DD (optional)" />
        {goals.filter((g) => g.status === "active").length ? <Row wrap style={{ marginBottom: 10 }}>{goals.filter((g) => g.status === "active").slice(0, 6).map((g) => <Chip key={g.id} label={g.title.slice(0, 20)} on={goalId === g.id} onPress={() => setGoalId(goalId === g.id ? undefined : g.id)} />)}</Row> : null}
        {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
        <Btn label="Add task" onPress={() => void add()} />
      </Card>
      <Row wrap style={{ marginBottom: 12 }}>{VIEWS.map((v) => <Chip key={v} label={v} on={view === v} onPress={() => setView(v)} />)}</Row>
      {list.length === 0 ? <Empty title={view === "open" ? "Nothing open" : `No ${view} tasks`} /> : list.map((t) => <TaskCard key={t.id} task={t} goalName={gname(t.goalId)} undo={show} />)}
    </Screen></WithUndo>
  );
}
