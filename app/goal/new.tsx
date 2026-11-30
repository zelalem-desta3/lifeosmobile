import { c } from "../../src/ui/theme";
import { useState } from "react";
import { router, Stack } from "expo-router";
import { Btn, Chip, Field, Row, Screen, Title, Body } from "../../src/ui/kit";
import { useApp } from "../../src/state/AppProvider";
import { DateField } from "../../src/ui/DateField";

const CATS = ["personal", "career", "education", "health", "finance", "relationships", "business", "habit"];
const PRI = ["low", "medium", "high", "critical"] as const;
const isDate = (s: string) => /^\d{4}-\d{2}-\d{2}$/.test(s) && !Number.isNaN(Date.parse(s));

export default function NewGoal() {
  const { act } = useApp();
  const [title, setTitle] = useState(""); const [why, setWhy] = useState(""); const [outcome, setOutcome] = useState("");
  const [date, setDate] = useState(""); const [cat, setCat] = useState("personal"); const [pri, setPri] = useState<(typeof PRI)[number]>("medium");
  const [metric, setMetric] = useState(""); const [unit, setUnit] = useState(""); const [target, setTarget] = useState(""); const [start, setStart] = useState("");
  const [err, setErr] = useState<string | null>(null);

  async function save() {
    if (title.trim().length < 3) return setErr("Give the goal a title (3+ characters).");
    if (date && !isDate(date)) return setErr("Target date must look like 2026-12-31.");
    const hasMeasure = target.trim() !== "";
    if (hasMeasure && !Number.isFinite(Number(target))) return setErr("Target value must be a number.");
    const g = await act.createGoal({
      title: title.trim(), motivation: why.trim() || undefined, category: cat, priority: pri, targetDate: date || undefined,
      outcome: { description: outcome.trim() || undefined, metric: metric.trim() || undefined, unit: unit.trim() || undefined,
        targetValue: hasMeasure ? Number(target) : undefined, currentValue: hasMeasure && start.trim() !== "" && Number.isFinite(Number(start)) ? Number(start) : undefined },
    });
    router.replace(`/goal/${g.id}`);
  }
  return (
    <Screen>
      <Stack.Screen options={{ title: "New goal" }} />
      <Title sub="Write an outcome you could prove to someone else.">New goal</Title>
      <Field label="Title" value={title} onChangeText={setTitle} placeholder="e.g. Run a 10K" />
      <Field label="Observable outcome" value={outcome} onChangeText={setOutcome} multiline placeholder="What will be true when this is done?" />
      <Field label="Why it matters" value={why} onChangeText={setWhy} multiline />
      <DateField label="Target date" value={date} onChange={setDate} placeholder="Choose target date" />
      <Body style={{ marginBottom: 6, fontWeight: "700" }}>Category</Body>
      <Row wrap style={{ marginBottom: 12 }}>{CATS.map((x) => <Chip key={x} label={x} on={cat === x} onPress={() => setCat(x)} />)}</Row>
      <Body style={{ marginBottom: 6, fontWeight: "700" }}>Priority</Body>
      <Row wrap style={{ marginBottom: 12 }}>{PRI.map((x) => <Chip key={x} label={x} on={pri === x} onPress={() => setPri(x)} />)}</Row>
      <Body style={{ marginBottom: 6, fontWeight: "700" }}>Measurement (optional)</Body>
      <Field label="Metric" value={metric} onChangeText={setMetric} placeholder="Weekly distance" />
      <Row gap={10}><View2><Field label="Unit" value={unit} onChangeText={setUnit} placeholder="km" /></View2><View2><Field label="Start" value={start} onChangeText={setStart} keyboardType="decimal-pad" /></View2><View2><Field label="Target" value={target} onChangeText={setTarget} keyboardType="decimal-pad" /></View2></Row>
      {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
      <Btn label="Create goal" onPress={() => void save()} />
    </Screen>
  );
}
import { View } from "react-native";
const View2 = ({ children }: { children: React.ReactNode }) => <View style={{ flex: 1 }}>{children}</View>;
