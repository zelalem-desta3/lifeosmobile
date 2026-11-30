import { useMemo, useState } from "react";
import { Alert, View } from "react-native";
import { router, Stack, useLocalSearchParams } from "expo-router";
import { Bar, Body, Btn, Card, Chip, Empty, Eyebrow, Field, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useApp, useCollection, keyStore } from "../../src/state/AppProvider";
import type { Checkin, CoachMessage, Evidence, Goal, Milestone, Reminder, Task } from "../../src/domain/types";
import { checkinStreak, diagnoseGoal, isClosedTask, isOverdue, outcomePercent, previewReschedule, type RescheduleChange } from "../../src/domain/logic";
import { computeStages, lifecycleCompletion, nextLifecycleStep, type StageState } from "../../src/lib/lifecycle";
import { askGemini, buildCoachSystem, DEFAULT_MODEL } from "../../src/ai/gemini";
import { EvidenceCard, MilestoneCard, TaskCard, useUndo, WithUndo } from "../../src/ui/records";
import { cancelReminder, scheduleReminder } from "../../src/lib/reminders";

const TONE: Record<StageState, "ok" | "info" | "warn" | undefined> = { done: "ok", active: "info", attention: "warn", empty: undefined };
type Panel = "milestone" | "task" | "evidence" | "checkin" | "reminder" | "complete" | null;

export default function GoalScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { store, act } = useApp();
  const { items: goals } = useCollection<Goal>("goals");
  const { items: allMs } = useCollection<Milestone>("milestones");
  const { items: allTasks } = useCollection<Task>("tasks");
  const { items: allEv } = useCollection<Evidence>("evidence");
  const { items: allCk } = useCollection<Checkin>("checkins");
  const { items: allRem } = useCollection<Reminder>("reminders");
  const { items: allMsg } = useCollection<CoachMessage>("coach_messages");
  const goal = goals.find((g) => g.id === id);
  const ms = allMs.filter((m) => m.goalId === id);
  const tasks = allTasks.filter((t) => t.goalId === id);
  const ev = allEv.filter((e) => e.goalId === id).sort((a, b) => b.createdAt - a.createdAt);
  const ck = allCk.filter((x) => x.goalId === id);
  const rem = allRem.filter((r) => r.refId === id && !r.cancelled);
  const reviews = allMsg.filter((m) => m.goalId === id && m.role === "assistant");

  const { show, bar } = useUndo();
  const [panel, setPanel] = useState<Panel>(null);
  const [text, setText] = useState(""); const [extra, setExtra] = useState(""); const [extra2, setExtra2] = useState("");
  const [msId, setMsId] = useState<string | undefined>();
  const [status, setStatus] = useState<Checkin["status"]>("on_track");
  const [repeat, setRepeat] = useState<"none" | "daily" | "weekly">("none"); const [when, setWhen] = useState<"hour" | "tomorrow">("tomorrow");
  const [busy, setBusy] = useState(false); const [note, setNote] = useState<string | null>(null);
  const [preview, setPreview] = useState<RescheduleChange[] | null>(null);
  const [review, setReview] = useState<string | null>(null);

  const diagnosis = useMemo(() => goal ? diagnoseGoal(goal, tasks, ck) : undefined, [goal, tasks, ck]);
  if (!goal) return <Screen><Stack.Screen options={{ title: "Goal" }} /><Empty title="Goal not found" /></Screen>;

  const streak = checkinStreak(ck);
  const stages = computeStages({ goal: { outcomeDescription: goal.outcome?.description, targetDate: goal.targetDate, status: goal.status }, milestones: ms, tasks, evidenceCount: ev.length, checkinCount: ck.length, checkinStreak: streak, diagnosisHealthy: diagnosis?.healthy, reminderCount: rem.length, reviewCount: reviews.length });
  const next = nextLifecycleStep(stages, goal.status);
  const pct = outcomePercent(goal);
  const closed = goal.status !== "active";
  const reset = () => { setPanel(null); setText(""); setExtra(""); setExtra2(""); setMsId(undefined); setNote(null); };
  const open = (p: Panel) => { reset(); setPanel(p); };

  async function submit() {
    const t = text.trim();
    try {
      if (panel === "milestone") { if (!t) return setNote("Write the milestone."); await act.addMilestone(goal!.id, t, extra || undefined); }
      else if (panel === "task") { if (!t) return setNote("Write the task."); await act.addTask({ title: t, goalId: goal!.id, milestoneId: msId, dueAt: extra || undefined }); }
      else if (panel === "evidence") {
        const v = extra.trim() === "" ? undefined : Number(extra);
        if (v !== undefined && !Number.isFinite(v)) return setNote("Value must be a number.");
        if (!t && v === undefined) return setNote("Add a note or a measured value.");
        await act.addEvidence({ goalId: goal!.id, note: t || undefined, value: v, unit: goal!.outcome?.unit });
      } else if (panel === "checkin") await act.checkin({ goalId: goal!.id, status, nextAction: t || undefined, blocker: extra || undefined });
      else if (panel === "reminder") {
        const title = t || `Work on: ${goal!.title}`;
        const at = new Date(); if (when === "hour") at.setHours(at.getHours() + 1); else { at.setDate(at.getDate() + 1); at.setHours(9, 0, 0, 0); }
        const nid = await scheduleReminder(title, at, repeat);
        if (!nid) { setNote("Notifications are not allowed. Enable them in phone settings, then try again."); return; }
        await store.put("reminders", { title, refKind: "goal", refId: goal!.id, fireAt: at.toISOString(), repeat, notificationId: nid });
      } else if (panel === "complete") { await act.completeGoal(goal!.id, t); }
      reset();
    } catch (e) { setNote(e instanceof Error && e.message === "COMPLETION_EVIDENCE_REQUIRED" ? "Describe the evidence that the outcome was achieved." : "Could not save. Try again."); }
  }

  async function askReview() {
    setBusy(true); setReview(null);
    const key = await keyStore.get();
    const model = (await store.getMeta("gemini.model")) ?? DEFAULT_MODEL;
    const diag = diagnosis?.findings.map((f) => f.detail).join("; ") || "none";
    const prompt = `Review this goal: "${goal!.title}". Outcome: ${goal!.outcome?.description ?? "not written"}. Target date: ${goal!.targetDate ?? "none"}. Milestones ${ms.filter((m) => m.completed).length}/${ms.length} done. Tasks open ${tasks.filter((t) => !isClosedTask(t)).length}, overdue ${tasks.filter((t) => isOverdue(t)).length}. Evidence items ${ev.length}. Check-in streak ${streak}. Detected issues: ${diag}.`;
    const res = await askGemini({ apiKey: key ?? undefined, model, system: buildCoachSystem({ goals: [goal!], tasks }), prompt });
    setBusy(false);
    if (!res.ok) return setReview(res.message);
    await store.put("coach_messages", { role: "user", content: prompt, status: "sent", goalId: goal!.id });
    await store.put("coach_messages", { role: "assistant", content: res.text, status: "sent", goalId: goal!.id });
    setReview(res.text);
  }

  function setStatusConfirm(s: "archived" | "active") {
    if (s === "active") { void act.reopenGoal(goal!.id); return; }
    void store.patch("goals", goal!.id, { status: s }); show("Goal archived", () => act.reopenGoal(goal!.id));
  }
  function del() { Alert.alert("Delete goal?", "This removes the goal, its milestones, tasks, evidence and check-ins from this phone.", [{ text: "Cancel", style: "cancel" }, { text: "Delete", style: "destructive", onPress: async () => {
    for (const col of ["milestones", "tasks", "evidence", "checkins"]) for (const d of (await store.list(col))) if (d.goalId === goal!.id) await store.remove(col, d.id);
    for (const r of rem) await cancelReminder(r.notificationId);
    for (const r of rem) await store.remove("reminders", r.id);
    await store.remove("goals", goal!.id); router.back();
  } }]); }

  const placeholder = { milestone: "Checkpoint that proves progress", task: "Concrete action under 60 minutes", evidence: "What happened, link or proof", checkin: "Next action", reminder: "Reminder text (optional)", complete: "Evidence that the outcome was achieved" } as const;

  return (
    <WithUndo bar={bar}><Screen>
      <Stack.Screen options={{ title: "Goal" }} />
      <Title sub={goal.outcome?.description}>{goal.title}</Title>
      <Row wrap style={{ marginBottom: 12 }}><Pill label={goal.status} tone={goal.status === "completed" ? "ok" : undefined} /><Pill label={goal.priority} />{goal.targetDate ? <Pill label={`target ${goal.targetDate.slice(0, 10)}`} /> : null}</Row>

      <Card>
        <Eyebrow>Lifecycle · {lifecycleCompletion(stages)}% proven</Eyebrow>
        {stages.map((s, i) => <Row key={s.key} style={{ paddingVertical: 5 }}>
          <View style={{ width: 22, height: 22, borderRadius: 11, alignItems: "center", justifyContent: "center", backgroundColor: s.state === "done" ? c.accent : c.surface2, borderWidth: 1, borderColor: s.state === "attention" ? c.warn : c.line }}><Body style={{ color: s.state === "done" ? c.onAccent : c.sub, fontSize: 11, fontWeight: "800" }}>{i + 1}</Body></View>
          <Body style={{ flex: 1, color: c.text, fontWeight: "600" }}>{s.label}</Body><Pill label={s.metric} tone={TONE[s.state]} />
        </Row>)}
        {next ? <Body muted style={{ marginTop: 8 }}>Next: {next.hint}</Body> : null}
      </Card>

      {pct !== null ? <Card><Eyebrow>Measured outcome</Eyebrow><Bar value={pct} /><Body muted>{goal.outcome?.currentValue ?? 0} / {goal.outcome?.targetValue} {goal.outcome?.unit ?? ""} ({pct}%)</Body></Card> : null}

      {!closed ? <Row wrap style={{ marginBottom: 12 }}>
        {(["milestone", "task", "evidence", "checkin", "reminder"] as const).map((p) => <Chip key={p} label={p === "checkin" ? "Check in" : `+ ${p}`} on={panel === p} onPress={() => open(panel === p ? null : p)} />)}
      </Row> : null}

      {panel && panel !== "complete" ? <Card>
        <Field label={panel === "evidence" ? "Note" : panel === "checkin" ? "Next action" : "Text"} value={text} onChangeText={setText} placeholder={placeholder[panel]} multiline={panel === "evidence"} />
        {panel === "milestone" ? <Field label="Target date" value={extra} onChangeText={setExtra} placeholder="YYYY-MM-DD" /> : null}
        {panel === "task" ? <>
          <Field label="Due date" value={extra} onChangeText={setExtra} placeholder="YYYY-MM-DD (optional)" />
          {ms.length ? <Row wrap style={{ marginBottom: 10 }}>{ms.map((m) => <Chip key={m.id} label={m.title.slice(0, 22)} on={msId === m.id} onPress={() => setMsId(msId === m.id ? undefined : m.id)} />)}</Row> : null}
        </> : null}
        {panel === "evidence" ? <Field label={`Measured value${goal.outcome?.unit ? ` (${goal.outcome.unit})` : ""}`} value={extra} onChangeText={setExtra} keyboardType="decimal-pad" hint="Updates the measured outcome." /> : null}
        {panel === "checkin" ? <>
          <Row wrap style={{ marginBottom: 10 }}>{(["on_track", "behind", "blocked"] as const).map((x) => <Chip key={x} label={x.replace("_", " ")} on={status === x} onPress={() => setStatus(x)} />)}</Row>
          {status === "blocked" ? <Field label="Blocker" value={extra} onChangeText={setExtra} /> : null}
        </> : null}
        {panel === "reminder" ? <>
          <Row wrap style={{ marginBottom: 8 }}><Chip label="In 1 hour" on={when === "hour"} onPress={() => setWhen("hour")} /><Chip label="Tomorrow 9:00" on={when === "tomorrow"} onPress={() => setWhen("tomorrow")} /></Row>
          <Row wrap style={{ marginBottom: 10 }}>{(["none", "daily", "weekly"] as const).map((x) => <Chip key={x} label={x === "none" ? "once" : x} on={repeat === x} onPress={() => setRepeat(x)} />)}</Row>
        </> : null}
        {note ? <Body style={{ color: c.bad, marginBottom: 8 }}>{note}</Body> : null}
        <Row><Btn label="Save" onPress={() => void submit()} /><Btn kind="quiet" label="Cancel" onPress={reset} /></Row>
      </Card> : null}

      <Eyebrow>Milestones</Eyebrow>
      {ms.length === 0 ? <Card><Body muted>None yet.</Body></Card> : ms.map((m) => <MilestoneCard key={m.id} milestone={m} locked={closed} undo={show} />)}

      <Eyebrow>Tasks</Eyebrow>
      {tasks.length === 0 ? <Card><Body muted>None yet.</Body></Card> : tasks.map((t) => <TaskCard key={t.id} task={t} undo={show} />)}

      <Eyebrow>Evidence</Eyebrow>
      {ev.length === 0 ? <Card><Body muted>No evidence recorded. Task completion alone does not prove the outcome.</Body></Card> : ev.slice(0, 8).map((e) => <EvidenceCard key={e.id} evidence={e} unit={goal.outcome?.unit} />)}

      <Eyebrow>Recovery</Eyebrow>
      <Card tone={diagnosis?.healthy ? undefined : "warn"}>
        {diagnosis?.healthy ? <Body>No problems detected.</Body> : diagnosis?.findings.map((f) => <Body key={f.code} style={{ marginBottom: 4 }}>• {f.detail}</Body>)}
        {!closed ? <Btn small kind="secondary" label="Preview reschedule" onPress={() => setPreview(previewReschedule(tasks))} /> : null}
        {preview ? (preview.length === 0 ? <Body muted style={{ marginTop: 8 }}>Nothing to reschedule.</Body> : <View style={{ marginTop: 10 }}>
          {preview.map((p) => <Body key={p.taskId} style={{ fontSize: 13 }}>{p.title}: {p.beforeDueAt.slice(0, 10)} → {p.afterDueAt.slice(0, 10)}</Body>)}
          <Row style={{ marginTop: 8 }}><Btn small label={`Apply ${preview.length} change${preview.length === 1 ? "" : "s"}`} onPress={async () => { await act.applyReschedule(preview); setPreview(null); }} /><Btn small kind="quiet" label="Discard" onPress={() => setPreview(null)} /></Row>
        </View>) : null}
      </Card>

      <Eyebrow>AI review</Eyebrow>
      <Card>
        <Body muted style={{ marginBottom: 8 }}>Sends this goal's summary to Gemini using your key. Needs internet.</Body>
        <Btn small label="Ask the coach to review" busy={busy} onPress={() => void askReview()} />
        {review ? <Body style={{ marginTop: 10 }}>{review}</Body> : reviews[0] ? <Body muted style={{ marginTop: 10 }}>Last review: {(reviews[reviews.length - 1]?.content ?? "").slice(0, 600)}</Body> : null}
      </Card>

      {rem.length ? <><Eyebrow>Reminders</Eyebrow>{rem.map((r) => <Card key={r.id}><Row><Body style={{ flex: 1, color: c.text }}>{r.title}{"\n"}<Body muted style={{ fontSize: 12 }}>{new Date(r.fireAt).toLocaleString()} · {r.repeat === "none" ? "once" : r.repeat}</Body></Body><Btn small kind="danger" label="Cancel" onPress={async () => { await cancelReminder(r.notificationId); await store.patch("reminders", r.id, { cancelled: true }); }} /></Row></Card>)}</> : null}

      <Eyebrow>Controls</Eyebrow>
      <Row wrap style={{ marginBottom: 10 }}>
        <Btn small kind="secondary" label="Edit goal details" onPress={() => router.push(`/goal/edit/${goal!.id}`)} />
      </Row>
      {panel === "complete" ? <Card>
        <Field label="Completion evidence" value={text} onChangeText={setText} multiline placeholder={placeholder.complete} hint="Required. Finishing tasks never completes a goal by itself." />
        {note ? <Body style={{ color: c.bad, marginBottom: 8 }}>{note}</Body> : null}
        <Row><Btn label="Mark completed" onPress={() => void submit()} /><Btn kind="quiet" label="Cancel" onPress={reset} /></Row>
      </Card> : null}
      <Row wrap>
        {goal.status === "active" ? <><Btn small kind="secondary" label="Complete goal" onPress={() => open("complete")} /><Btn small kind="secondary" label="Archive" onPress={() => setStatusConfirm("archived")} /></> : <Btn small kind="secondary" label={goal.status === "completed" ? "Reopen (undo complete)" : "Restore"} onPress={() => setStatusConfirm("active")} />}
        <Btn small kind="danger" label="Delete" onPress={del} />
      </Row>
    </Screen></WithUndo>
  );
}
