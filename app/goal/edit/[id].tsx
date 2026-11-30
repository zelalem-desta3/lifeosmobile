import { c } from "../../../src/ui/theme";
import { useEffect, useMemo, useState } from "react";
import { View } from "react-native";
import { router, Stack, useLocalSearchParams } from "expo-router";
import { Body, Btn, Chip, Field, Row, Screen, Title } from "../../../src/ui/kit";
import { useApp, useCollection } from "../../../src/state/AppProvider";
import type { Goal } from "../../../src/domain/types";
import { DateField } from "../../../src/ui/DateField";
import { validateGoalEdit } from "../../../src/domain/goal-form";

const CATEGORIES = ["personal", "career", "education", "health", "finance", "relationships", "business", "habit"] as const;
const PRIORITIES = ["low", "medium", "high", "critical"] as const;
export default function EditGoalScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { store } = useApp();
  const { items } = useCollection<Goal>("goals");
  const goal = useMemo(() => items.find((item) => item.id === id), [items, id]);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [why, setWhy] = useState("");
  const [outcome, setOutcome] = useState("");
  const [date, setDate] = useState("");
  const [category, setCategory] = useState<(typeof CATEGORIES)[number]>("personal");
  const [priority, setPriority] = useState<(typeof PRIORITIES)[number]>("medium");
  const [metric, setMetric] = useState("");
  const [unit, setUnit] = useState("");
  const [current, setCurrent] = useState("");
  const [target, setTarget] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!goal) return;
    setTitle(goal.title ?? "");
    setDescription(goal.description ?? "");
    setWhy(goal.motivation ?? "");
    setOutcome(goal.outcome?.description ?? "");
    setDate(goal.targetDate?.slice(0, 10) ?? "");
    setCategory((CATEGORIES as readonly string[]).includes(goal.category) ? goal.category as (typeof CATEGORIES)[number] : "personal");
    setPriority((PRIORITIES as readonly string[]).includes(goal.priority) ? goal.priority : "medium");
    setMetric(goal.outcome?.metric ?? "");
    setUnit(goal.outcome?.unit ?? "");
    setCurrent(goal.outcome?.currentValue === undefined ? "" : String(goal.outcome.currentValue));
    setTarget(goal.outcome?.targetValue === undefined ? "" : String(goal.outcome.targetValue));
  }, [goal?.id]);

  async function save() {
    setError(null);
    if (!goal) return setError("This goal is no longer available on this device.");
    const validation = validateGoalEdit({ title, description, motivation: why, targetDate: date, currentValue: current, targetValue: target });
    if (validation) return setError(validation);
    setSaving(true);
    try {
      await store.patch("goals", goal.id, {
        title: title.trim(), description: description.trim() || undefined,
        motivation: why.trim() || undefined, category, priority,
        targetDate: date || undefined,
        outcome: {
          ...goal.outcome,
          description: outcome.trim() || undefined,
          metric: metric.trim() || undefined,
          unit: unit.trim() || undefined,
          currentValue: current.trim() ? Number(current) : undefined,
          targetValue: target.trim() ? Number(target) : undefined,
        },
      });
      router.replace(`/goal/${goal.id}`);
    } catch (e) {
      setError(e instanceof Error ? e.message : "The goal could not be saved. Your previous values have been kept.");
    } finally { setSaving(false); }
  }

  if (!goal) return <Screen><Stack.Screen options={{ title: "Edit goal" }} /><Title>Edit goal</Title><Body>This goal could not be found in the local LIFEOS store.</Body><Btn label="Back to goals" onPress={() => router.replace("/(tabs)/goals")} /></Screen>;

  return <Screen>
    <Stack.Screen options={{ title: "Edit goal" }} />
    <Title sub="Update the goal details without changing its lifecycle status.">Edit goal</Title>
    <Field label="Goal title" value={title} onChangeText={setTitle} maxLength={200} placeholder="What do you want to achieve?" />
    <Field label="Description" value={description} onChangeText={setDescription} multiline maxLength={5000} placeholder="Add useful context and boundaries." />
    <Field label="Why it matters" value={why} onChangeText={setWhy} multiline maxLength={2000} placeholder="Why is this important now?" />
    <Field label="Observable outcome" value={outcome} onChangeText={setOutcome} multiline placeholder="What will be true when this is complete?" />
    <DateField label="Target date" value={date} onChange={setDate} placeholder="Choose target date" />
    <Body style={{ fontWeight: "700", marginBottom: 6 }}>Category</Body>
    <Row wrap style={{ marginBottom: 14 }}>{CATEGORIES.map((value) => <Chip key={value} label={value} on={category === value} onPress={() => setCategory(value)} />)}</Row>
    <Body style={{ fontWeight: "700", marginBottom: 6 }}>Priority</Body>
    <Row wrap style={{ marginBottom: 14 }}>{PRIORITIES.map((value) => <Chip key={value} label={value} on={priority === value} onPress={() => setPriority(value)} />)}</Row>
    <Body style={{ fontWeight: "700", marginBottom: 6 }}>Measurement</Body>
    <Field label="Metric" value={metric} onChangeText={setMetric} placeholder="e.g. Weekly distance" />
    <Row gap={8} style={{ alignItems: "flex-start" }}>
      <View style={{ flex: 1 }}><Field label="Unit" value={unit} onChangeText={setUnit} placeholder="km" /></View>
      <View style={{ flex: 1 }}><Field label="Current" value={current} onChangeText={setCurrent} keyboardType="decimal-pad" placeholder="0" /></View>
      <View style={{ flex: 1 }}><Field label="Target" value={target} onChangeText={setTarget} keyboardType="decimal-pad" placeholder="10" /></View>
    </Row>
    {error ? <Body style={{ color: c.bad, marginBottom: 10 }}>{error}</Body> : null}
    <Row>
      <View style={{ flex: 1 }}><Btn label="Save changes" onPress={() => void save()} busy={saving} /></View>
      <View style={{ flex: 1 }}><Btn label="Cancel" kind="quiet" onPress={() => router.back()} disabled={saving} /></View>
    </Row>
  </Screen>;
}
