import { useEffect, useMemo, useRef, useState } from "react";
import { Switch, View } from "react-native";
import { router, Stack, useLocalSearchParams } from "expo-router";
import { Bar, Body, Btn, Card, Chip, Empty, Eyebrow, Field, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useApp, useCollection } from "../../src/state/AppProvider";
import type { Goal, QuestionnaireRun } from "../../src/domain/types";
import templatesJson from "../../src/data/templates.json";
import type { AnswerMap } from "../../src/lib/conditions";
import { missingRequired, progress, sectionsWithQuestions, summarize, validateAnswer, type Template, type TemplateQuestion } from "../../src/lib/questionnaire";

const TEMPLATES = templatesJson as unknown as Template[];
type Answers = AnswerMap;

function Input({ q, value, onChange, error }: { q: TemplateQuestion; value: unknown; onChange: (v: unknown) => void; error: string | null }) {
  const label = q.label + (q.required ? " *" : "");
  if (q.type === "info") return <Card><Body muted>{q.label}{q.description ? `\n${q.description}` : ""}</Body></Card>;
  if (q.type === "boolean") return <Row style={{ marginBottom: 14 }}><Body style={{ flex: 1, color: c.text }}>{label}</Body><Switch value={value === true} onValueChange={onChange} trackColor={{ true: c.accentDim, false: c.surface2 }} thumbColor={value === true ? c.accent : c.muted} /></Row>;
  if (q.type === "single_select" || q.type === "radio" || q.type === "multi_select") {
    const multi = q.type === "multi_select"; const cur = multi ? (Array.isArray(value) ? (value as string[]) : []) : value;
    return <View style={{ marginBottom: 14 }}><Body style={{ color: c.text, fontWeight: "700", marginBottom: 4 }}>{label}</Body>{q.description ? <Body muted style={{ fontSize: 13, marginBottom: 6 }}>{q.description}</Body> : null}
      <Row wrap>{(q.options ?? []).map((o) => { const on = multi ? (cur as string[]).includes(o.value) : cur === o.value;
        return <Chip key={o.value} label={o.label} on={on} onPress={() => onChange(multi ? (on ? (cur as string[]).filter((x) => x !== o.value) : [...(cur as string[]), o.value]) : (on ? undefined : o.value))} />; })}</Row>
      {error ? <Body style={{ color: c.bad, fontSize: 12, marginTop: 4 }}>{error}</Body> : null}</View>;
  }
  if (q.type === "rating") {
    const max = q.validation?.max ?? 10; const min = q.validation?.min ?? 1;
    return <View style={{ marginBottom: 14 }}><Body style={{ color: c.text, fontWeight: "700", marginBottom: 6 }}>{label}</Body><Row wrap gap={6}>{Array.from({ length: max - min + 1 }, (_, i) => min + i).map((n) => <Chip key={n} label={String(n)} on={value === n} onPress={() => onChange(n)} />)}</Row></View>;
  }
  const numeric = q.type === "number" || q.type === "currency";
  return <Field label={label} hint={q.description} error={error} value={value === undefined || value === null ? "" : String(value)} multiline={q.type === "textarea"}
    keyboardType={numeric ? "decimal-pad" : q.type === "date" ? "numbers-and-punctuation" : "default"} placeholder={q.type === "date" ? "YYYY-MM-DD" : undefined}
    onChangeText={(t) => onChange(numeric ? (t.trim() === "" ? undefined : Number.isFinite(Number(t)) ? Number(t) : t) : t)} />;
}

export default function Wizard() {
  const { familyId } = useLocalSearchParams<{ familyId: string }>();
  const { store, act } = useApp();
  const t = TEMPLATES.find((x) => x.familyId === familyId);
  const { items: runs } = useCollection<QuestionnaireRun>("questionnaire_runs");
  const { items: goals } = useCollection<Goal>("goals");
  const run = runs.find((r) => r.familyId === familyId);
  const [answers, setAnswers] = useState<Answers>({}); const [loaded, setLoaded] = useState(false);
  const [step, setStep] = useState(0); const [showErr, setShowErr] = useState(false); const [done, setDone] = useState(false);
  const runId = useRef<string | undefined>(undefined); const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  useEffect(() => { if (!loaded && run) { setAnswers(run.answers as Answers); runId.current = run.id; setLoaded(true); } }, [run, loaded]);
  useEffect(() => { if (!loaded) { const tm = setTimeout(() => setLoaded(true), 400); return () => clearTimeout(tm); } return undefined; }, [loaded]);

  function change(id: string, v: unknown) {
    const val = v as AnswerMap[string];
    const next = { ...answers, [id]: val }; if (v === undefined) delete next[id];
    setAnswers(next);
    clearTimeout(timer.current);
    timer.current = setTimeout(async () => { const saved = await store.put("questionnaire_runs", { familyId: t!.familyId, answers: next, status: "draft", ...(runId.current ? { id: runId.current } : {}) }); runId.current = saved.id; }, 500);
  }
  const sections = useMemo(() => (t ? sectionsWithQuestions(t, answers) : []), [t, answers]);
  if (!t) return <Screen><Empty title="Template not found" /></Screen>;
  const idx = Math.min(step, Math.max(0, sections.length - 1)); const sec = sections[idx];
  const p = progress(t, answers); const missing = missingRequired(t, answers);
  const secMissing = sec ? sec.questions.filter((q) => missing.some((m) => m.id === q.id)) : [];

  async function finish(goalId?: string) {
    const saved = await store.put("questionnaire_runs", { familyId: t!.familyId, answers, status: "completed", goalId, ...(runId.current ? { id: runId.current } : {}) });
    runId.current = saved.id;
    if (goalId) await act.addEvidence({ goalId, note: `${t!.name} questionnaire\n${summarize(t!, answers)}`.slice(0, 3000) });
    setDone(true);
  }
  if (done) return <Screen><Stack.Screen options={{ title: t.name }} /><Title sub="Saved on this phone.">Completed</Title>
    <Card><Body>{summarize(t, answers).slice(0, 1200)}</Body></Card>
    {goals.filter((g) => g.status === "active").length ? <><Eyebrow>Attach to a goal as evidence</Eyebrow>{goals.filter((g) => g.status === "active").map((g) => <Btn key={g.id} kind="secondary" label={g.title} onPress={async () => { await finish(g.id); router.replace(`/goal/${g.id}`); }} />)}</> : null}
    <Btn label="Back to questionnaires" onPress={() => router.replace("/questionnaires")} /></Screen>;

  const last = idx >= sections.length - 1;
  return (
    <Screen>
      <Stack.Screen options={{ title: t.name }} />
      <Eyebrow>{`Section ${idx + 1} of ${sections.length}`}</Eyebrow>
      <Title sub={t.description}>{sec?.title ?? t.name}</Title>
      <Bar value={p.percent} /><Body muted style={{ fontSize: 12, marginBottom: 14 }}>{p.answered}/{p.total} answered · {p.missing} required left</Body>
      {sec?.questions.map((q) => <Input key={q.id} q={q} value={answers[q.id]} onChange={(v) => change(q.id, v)} error={showErr ? (missing.some((m) => m.id === q.id) ? "This answer is required." : validateAnswer(q, answers[q.id])) : validateAnswer(q, answers[q.id]) && answers[q.id] !== undefined ? validateAnswer(q, answers[q.id]) : null} />)}
      <Row style={{ marginTop: 8 }}>
        {idx > 0 ? <Btn kind="secondary" label="Back" onPress={() => { setShowErr(false); setStep(idx - 1); }} /> : null}
        {!last ? <Btn label="Next" onPress={() => { if (secMissing.length) return setShowErr(true); setShowErr(false); setStep(idx + 1); }} /> :
          <Btn label="Finish" onPress={() => { if (missing.length) { setShowErr(true); return; } void finish(); }} />}
      </Row>
      {showErr && (last ? missing.length : secMissing.length) ? <Body style={{ color: c.bad, marginTop: 10 }}>Answer the required questions marked * to continue.</Body> : null}
      <Body muted style={{ marginTop: 14, fontSize: 12 }}>Progress is saved automatically. You can leave and come back.</Body>
    </Screen>
  );
}
