import { useCallback, useEffect, useState } from "react";
import { Alert, Modal, ScrollView, View } from "react-native";
import { Stack } from "expo-router";
import { Body, Btn, Card, Chip, Empty, Field, Pill, Row, Screen, Title } from "../src/ui/kit";
import { DateField } from "../src/ui/DateField";
import { mobileApi } from "../src/api/client";
import { describeCloudGoalError, emptyCloudGoalForm, toCloudGoalPayload, validateCloudGoalForm, type CloudGoalForm } from "../src/domain/cloud-goal-form";
import { c } from "../src/ui/theme";

type CloudGoal = {
  _id: string; title: string; description: string; categoryId: string; motivation?: string;
  outcome: { description: string; metric?: string; unit?: string; currentValue?: number; targetValue?: number };
  priority: "low" | "medium" | "high" | "critical"; status: string; version: number;
  startDate: string; targetDate?: string; updatedAt?: string;
};
type Page = { items: CloudGoal[]; total: number; page: number; limit: number };
const priorities: CloudGoalForm["priority"][] = ["low", "medium", "high", "critical"];
const dateOnly = (value?: string) => value ? value.slice(0, 10) : "";

export default function CloudGoals() {
  const [items, setItems] = useState<CloudGoal[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<CloudGoal | null>(null);
  const [form, setForm] = useState<CloudGoalForm>(emptyCloudGoalForm());
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [deleting, setDeleting] = useState<string | null>(null);

  const load = useCallback(async (refresh = false) => {
    if (refresh) setRefreshing(true); else setLoading(true);
    setError(null);
    try {
      const page = await mobileApi.get<Page>("/goals?page=1&limit=100");
      setItems(Array.isArray(page?.items) ? page.items : []);
    } catch (e) {
      setError(describeCloudGoalError(e, "Could not load cloud goals."));
    } finally { setLoading(false); setRefreshing(false); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  function openCreate() { setEditing(null); setForm(emptyCloudGoalForm()); setFormError(null); setFormOpen(true); }
  function openEdit(goal: CloudGoal) {
    setEditing(goal);
    setForm({
      title: goal.title ?? "", description: goal.description ?? "", categoryId: goal.categoryId ?? "personal",
      motivation: goal.motivation ?? "", outcome: goal.outcome?.description ?? "", metric: goal.outcome?.metric ?? "",
      unit: goal.outcome?.unit ?? "", currentValue: goal.outcome?.currentValue === undefined ? "" : String(goal.outcome.currentValue),
      targetValue: goal.outcome?.targetValue === undefined ? "" : String(goal.outcome.targetValue),
      startDate: dateOnly(goal.startDate), targetDate: dateOnly(goal.targetDate), priority: goal.priority ?? "medium",
    });
    setFormError(null); setFormOpen(true);
  }
  async function save() {
    const validation = validateCloudGoalForm(form, { originalTargetDate: editing ? dateOnly(editing.targetDate) : undefined });
    if (validation) { setFormError(validation); return; }
    setSaving(true); setFormError(null);
    try {
      const payload = toCloudGoalPayload(form, { editing: !!editing });
      if (editing) {
        await mobileApi.patch<CloudGoal>(`/goals/${encodeURIComponent(editing._id)}`, { ...payload, expectedVersion: editing.version ?? 1 });
      } else {
        await mobileApi.post<CloudGoal>("/goals", payload);
      }
      setFormOpen(false); setEditing(null); await load(true);
    } catch (e) {
      setFormError(describeCloudGoalError(e, "Could not save this goal."));
    } finally { setSaving(false); }
  }
  function confirmDelete(goal: CloudGoal) {
    Alert.alert("Delete cloud goal?", `“${goal.title}” will be deleted from your LIFEOS account. This cannot be undone.`, [
      { text: "Cancel", style: "cancel" },
      { text: "Delete", style: "destructive", onPress: () => { void (async () => {
        setDeleting(goal._id);
        try { await mobileApi.del(`/goals/${encodeURIComponent(goal._id)}`); await load(true); }
        catch (e) { setError(describeCloudGoalError(e, "Could not delete this goal.")); }
        finally { setDeleting(null); }
      })(); } },
    ]);
  }
  const update = <K extends keyof CloudGoalForm>(key: K, value: CloudGoalForm[K]) => setForm((current) => ({ ...current, [key]: value }));

  return <Screen>
    <Stack.Screen options={{ title: "Cloud goals" }} />
    <Title sub="Goals stored in your authenticated LIFEOS account and available to the web app.">Cloud goals</Title>
    <Card tone="accent">
      <Body style={{ color: c.text, fontWeight: "700" }}>Account-backed records</Body>
      <Body muted>These records use the server API, account ownership checks and version-aware updates. They are separate from local-only goals until a safe two-way sync and ID mapping are implemented.</Body>
    </Card>
    <Row gap={8} style={{ marginBottom: 10 }}>
      <View style={{ flex: 1 }}><Btn label="Create cloud goal" onPress={openCreate} /></View>
      <View style={{ flex: 1 }}><Btn label="Refresh" kind="secondary" busy={refreshing} onPress={() => void load(true)} /></View>
    </Row>
    {loading ? <Card><Body muted>Loading your cloud goals…</Body></Card> : null}
    {error ? <Card tone="warn"><Body style={{ color: c.bad }}>{error}</Body><Btn small kind="secondary" label="Retry" onPress={() => void load(true)} /></Card> : null}
    {!loading && !error && items.length === 0 ? <Empty title="No cloud goals yet" hint="Create a cloud goal to make it available through your LIFEOS account." /> : null}
    {items.map((goal) => <Card key={goal._id}>
      <Body style={{ color: c.text, fontWeight: "800", fontSize: 17 }}>{goal.title}</Body>
      <Body muted style={{ marginTop: 4 }}>{goal.description}</Body>
      <Row wrap style={{ marginTop: 10 }}>
        <Pill label={goal.status} /><Pill label={goal.priority} tone={goal.priority === "critical" || goal.priority === "high" ? "warn" : undefined} />
        <Pill label={String(goal.categoryId ?? "")} />
        {goal.targetDate ? <Pill label={`target ${dateOnly(goal.targetDate)}`} /> : null}
      </Row>
      <Row style={{ marginTop: 12 }}>
        <View style={{ flex: 1 }}><Btn small label="Edit" kind="secondary" onPress={() => openEdit(goal)} /></View>
        <View style={{ flex: 1 }}><Btn small label="Delete" kind="danger" busy={deleting === goal._id} onPress={() => confirmDelete(goal)} /></View>
      </Row>
    </Card>)}
    <Modal visible={formOpen} animationType="slide" onRequestClose={() => !saving && setFormOpen(false)}>
      <View style={{ flex: 1, backgroundColor: c.bg }}>
        <ScrollView contentContainerStyle={{ padding: 18, paddingBottom: 40 }} keyboardShouldPersistTaps="handled">
          <Title sub="Saved directly to your LIFEOS account. Changes are checked against the server record version.">{editing ? "Edit cloud goal" : "New cloud goal"}</Title>
          <Field label="Goal title" value={form.title} onChangeText={(v) => update("title", v)} maxLength={200} placeholder="What do you want to achieve?" />
          <Field label="Description" value={form.description} onChangeText={(v) => update("description", v)} multiline maxLength={5000} placeholder="Describe the goal and its boundaries." />
          <Field label="Category ID" value={form.categoryId} onChangeText={(v) => update("categoryId", v)} maxLength={100} placeholder="personal, career, health..." />
          <Field label="Why it matters" value={form.motivation} onChangeText={(v) => update("motivation", v)} multiline maxLength={2000} placeholder="What makes this important?" />
          <Field label="Observable outcome" value={form.outcome} onChangeText={(v) => update("outcome", v)} multiline placeholder="What will be true when this is achieved?" />
          <Field label="Metric (optional)" value={form.metric} onChangeText={(v) => update("metric", v)} placeholder="e.g. weekly distance" />
          <Row gap={8} style={{ alignItems: "flex-start" }}>
            <View style={{ flex: 1 }}><Field label="Unit" value={form.unit} onChangeText={(v) => update("unit", v)} placeholder="km" /></View>
            <View style={{ flex: 1 }}><Field label="Current" value={form.currentValue} onChangeText={(v) => update("currentValue", v)} keyboardType="decimal-pad" placeholder="0" /></View>
            <View style={{ flex: 1 }}><Field label="Target" value={form.targetValue} onChangeText={(v) => update("targetValue", v)} keyboardType="decimal-pad" placeholder="10" /></View>
          </Row>
          <DateField label="Start date" value={form.startDate} onChange={(v) => update("startDate", v)} />
          <DateField label="Target date (optional)" value={form.targetDate} onChange={(v) => update("targetDate", v)} />
          <Body style={{ fontWeight: "700", marginBottom: 6 }}>Priority</Body>
          <Row wrap style={{ marginBottom: 14 }}>{priorities.map((p) => <Chip key={p} label={p} on={form.priority === p} onPress={() => update("priority", p)} />)}</Row>
          {formError ? <Body style={{ color: c.bad, marginBottom: 12 }}>{formError}</Body> : null}
          <Row>
            <View style={{ flex: 1 }}><Btn label={editing ? "Save changes" : "Create goal"} onPress={() => void save()} busy={saving} /></View>
            <View style={{ flex: 1 }}><Btn label="Cancel" kind="quiet" onPress={() => setFormOpen(false)} disabled={saving} /></View>
          </Row>
        </ScrollView>
      </View>
    </Modal>
  </Screen>;
}
