import { useCallback, useEffect, useState } from "react";
import { Alert, View } from "react-native";
import { mobileApi } from "../src/api/client";
import { Body, Btn, Card, Empty, Field, Pill, Row, Screen, Title } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import { validateDecisionDraft } from "../src/domain/decision-form";

type Criterion = { id: string; name: string; weight: number; direction: "maximize" | "minimize" };
type Option = { id: string; name: string; description?: string; ratings: Record<string, number> };
type DecisionSummary = { _id: string; title: string; context: string; status: "open" | "decided" | "archived"; chosenOptionId?: string; version: number };
type Decision = DecisionSummary & { criteria: Criterion[]; options: Option[]; decisionRationale?: string };
type Evaluation = { evaluations: Array<{ optionId: string; score: number; rank: number }>; disclaimer: string };
const makeId = (prefix: string) => `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
const initialCriteria = (): Criterion[] => [
  { id: "impact", name: "Positive impact", weight: 5, direction: "maximize" },
  { id: "cost", name: "Cost efficiency", weight: 3, direction: "maximize" },
];
const initialOptions = (): Option[] => [
  { id: "option-a", name: "Option A", ratings: { impact: 7, cost: 7 } },
  { id: "option-b", name: "Option B", ratings: { impact: 8, cost: 5 } },
];

export default function Decisions() {
  const [items, setItems] = useState<DecisionSummary[]>([]);
  const [selected, setSelected] = useState<Decision | null>(null);
  const [evaluation, setEvaluation] = useState<Evaluation | null>(null);
  const [chosen, setChosen] = useState("");
  const [rationale, setRationale] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editVersion, setEditVersion] = useState<number | null>(null);
  const [title, setTitle] = useState("");
  const [context, setContext] = useState("");
  const [criteria, setCriteria] = useState<Criterion[]>(initialCriteria);
  const [options, setOptions] = useState<Option[]>(initialOptions);

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const data = await mobileApi.get<DecisionSummary[]>("/decisions");
      setItems(data);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load decisions");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void load(); }, [load]);

  async function openDecision(summary: DecisionSummary) {
    setError("");
    setEvaluation(null);
    setChosen("");
    setRationale("");
    setLoading(true);
    try {
      const full = await mobileApi.get<Decision>(`/decisions/${summary._id}`);
      setSelected(full);
      if (full.status === "open") {
        const result = await mobileApi.get<Evaluation>(`/decisions/${full._id}/evaluation`);
        setEvaluation(result);
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load decision details");
    } finally {
      setLoading(false);
    }
  }

  function resetForm() {
    setEditingId(null);
    setEditVersion(null);
    setTitle("");
    setContext("");
    setCriteria(initialCriteria());
    setOptions(initialOptions());
  }

  function beginCreate() {
    resetForm();
    setError("");
    setFormOpen(true);
  }

  function beginEdit() {
    if (!selected || selected.status !== "open") return;
    setEditingId(selected._id);
    setEditVersion(selected.version);
    setTitle(selected.title);
    setContext(selected.context);
    setCriteria(selected.criteria.map((item) => ({ ...item })));
    setOptions(selected.options.map((item) => ({ ...item, ratings: { ...item.ratings } })));
    setError("");
    setFormOpen(true);
  }

  function setRating(optionId: string, criterionId: string, value: number) {
    setOptions((old) => old.map((option) => option.id === optionId
      ? { ...option, ratings: { ...option.ratings, [criterionId]: value } }
      : option));
  }

  function addCriterion() {
    const id = makeId("criterion");
    setCriteria((old) => [...old, { id, name: `Criterion ${old.length + 1}`, weight: 1, direction: "maximize" }]);
    setOptions((old) => old.map((option) => ({ ...option, ratings: { ...option.ratings, [id]: 5 } })));
  }

  async function saveForm() {
    const validationError = validateDecisionDraft({ title, context, criteria, options });
    if (validationError) {
      setError(validationError);
      return;
    }
    setLoading(true);
    setError("");
    try {
      const payload = { title: title.trim(), context: context.trim(), criteria, options };
      if (editingId && editVersion !== null) {
        await mobileApi.patch<Decision>(`/decisions/${editingId}`, { ...payload, expectedVersion: editVersion });
        setFormOpen(false);
        resetForm();
        await load();
        const updated = await mobileApi.get<Decision>(`/decisions/${editingId}`);
        setSelected(updated);
        setEvaluation(updated.status === "open" ? await mobileApi.get<Evaluation>(`/decisions/${editingId}/evaluation`) : null);
      } else {
        const created = await mobileApi.post<Decision>("/decisions", payload);
        setFormOpen(false);
        resetForm();
        await load();
        setSelected(created);
        setEvaluation(await mobileApi.get<Evaluation>(`/decisions/${created._id}/evaluation`));
      }
    } catch (e) {
      const message = e instanceof Error ? e.message : "Unable to save decision";
      if (message.includes("STALE_DECISION_VERSION") || message.includes("DECISION_CHANGED_OR_CLOSED")) {
        setFormOpen(false);
        resetForm();
        setError("This decision changed elsewhere or is no longer open. The latest version has been refreshed; review it before editing again.");
        if (editingId) await openDecision({ _id: editingId } as DecisionSummary);
        await load();
      } else {
        setError(message);
      }
    } finally {
      setLoading(false);
    }
  }

  async function record() {
    if (!selected || !chosen || rationale.trim().length < 10) return;
    setLoading(true);
    try {
      await mobileApi.post(`/decisions/${selected._id}/record`, { chosenOptionId: chosen, rationale: rationale.trim() });
      setSelected(null);
      await load();
    } catch (e) {
      Alert.alert("Decision not saved", e instanceof Error ? e.message : "Please retry.");
    } finally {
      setLoading(false);
    }
  }

  async function archive() {
    if (!selected) return;
    Alert.alert("Archive decision?", "This removes it from your active decision workflow.", [
      { text: "Cancel", style: "cancel" },
      { text: "Archive", style: "destructive", onPress: async () => {
        setLoading(true);
        try { await mobileApi.post(`/decisions/${selected._id}/archive`, {}); setSelected(null); await load(); }
        catch (e) { Alert.alert("Could not archive", e instanceof Error ? e.message : "Please retry."); }
        finally { setLoading(false); }
      } },
    ]);
  }

  return <Screen>
    <Title sub="Compare meaningful options using criteria you control. Scores support your judgment; they never make the choice for you.">Decision Lab</Title>
    <Row>
      <View style={{ flex: 1 }}><Btn label="＋ Create decision" onPress={beginCreate} disabled={loading} /></View>
      <View style={{ flex: 1 }}><Btn label="Refresh" kind="secondary" onPress={() => void load()} busy={loading} /></View>
    </Row>
    {error ? <Body style={{ color: c.bad, marginVertical: 8 }}>{error}</Body> : null}

    {formOpen ? <Card>
      <Title sub={editingId ? "Changes are saved against the version you opened." : "Define the choice, criteria, and options you want to compare."}>{editingId ? "Edit decision" : "New decision"}</Title>
      <Field label="Decision title" value={title} onChangeText={setTitle} maxLength={160} placeholder="e.g. Choose a master's programme" />
      <Field label="Context (at least 10 characters)" value={context} onChangeText={setContext} multiline maxLength={5000} placeholder="What are you deciding, and what constraints matter?" />
      <Body style={{ fontWeight: "800", marginBottom: 8 }}>Evaluation criteria</Body>
      {criteria.map((criterion, index) => <View key={criterion.id} style={{ borderTopWidth: 1, borderColor: c.line, paddingTop: 10, marginTop: 4 }}>
        <Field label={`Criterion ${index + 1}`} value={criterion.name} onChangeText={(value) => setCriteria((old) => old.map((item) => item.id === criterion.id ? { ...item, name: value } : item))} maxLength={120} />
        <Field label="Weight (0.1–100)" value={String(criterion.weight)} onChangeText={(value) => setCriteria((old) => old.map((item) => item.id === criterion.id ? { ...item, weight: Number(value) } : item))} keyboardType="decimal-pad" />
        <Row wrap>
          <Btn label={criterion.direction === "maximize" ? "Higher is better ✓" : "Higher is better"} small kind={criterion.direction === "maximize" ? "primary" : "secondary"} onPress={() => setCriteria((old) => old.map((item) => item.id === criterion.id ? { ...item, direction: "maximize" } : item))} />
          <Btn label={criterion.direction === "minimize" ? "Lower is better ✓" : "Lower is better"} small kind={criterion.direction === "minimize" ? "primary" : "secondary"} onPress={() => setCriteria((old) => old.map((item) => item.id === criterion.id ? { ...item, direction: "minimize" } : item))} />
        </Row>
      </View>)}
      <Btn label="＋ Add criterion" kind="secondary" small disabled={criteria.length >= 20} onPress={addCriterion} />
      <Body style={{ fontWeight: "800", marginTop: 16, marginBottom: 8 }}>Options and ratings (0–10)</Body>
      {options.map((option, index) => <View key={option.id} style={{ borderTopWidth: 1, borderColor: c.line, paddingTop: 10, marginTop: 4 }}>
        <Field label={`Option ${index + 1}`} value={option.name} onChangeText={(value) => setOptions((old) => old.map((item) => item.id === option.id ? { ...item, name: value } : item))} maxLength={120} />
        {criteria.map((criterion) => <Field key={criterion.id} label={`${criterion.name} rating (0–10)`} value={String(option.ratings[criterion.id] ?? 0)} onChangeText={(value) => setRating(option.id, criterion.id, Number(value))} keyboardType="number-pad" />)}
      </View>)}
      <Row>
        <View style={{ flex: 1 }}><Btn label="＋ Add option" kind="secondary" small disabled={options.length >= 12} onPress={() => setOptions((old) => [...old, { id: makeId("option"), name: `Option ${old.length + 1}`, ratings: Object.fromEntries(criteria.map((item) => [item.id, 5])) }])} /></View>
        <View style={{ flex: 1 }}><Btn label={editingId ? "Save changes" : "Create decision"} onPress={() => void saveForm()} busy={loading} /></View>
      </Row>
      <Btn label="Cancel" kind="quiet" onPress={() => { setFormOpen(false); resetForm(); setError(""); }} disabled={loading} />
    </Card> : null}

    {items.length === 0 && !loading ? <Empty title="No decisions yet" hint="Create your first decision here. You can compare and record it on mobile or web." /> : items.map((decision) => <Card key={decision._id}>
      <Row style={{ justifyContent: "space-between" }}><Body style={{ fontWeight: "700", flex: 1 }}>{decision.title}</Body><Pill label={decision.status} /></Row>
      <Body muted>{decision.context}</Body>
      <Btn label="Review decision" kind="secondary" small onPress={() => void openDecision(decision)} />
    </Card>)}

    {selected ? <Card>
      <Title sub={selected.context}>{selected.title}</Title>
      {selected.status === "open" ? <>
        <Row>
          <View style={{ flex: 1 }}><Btn label="Edit" kind="secondary" small onPress={beginEdit} disabled={loading || formOpen} /></View>
          <View style={{ flex: 1 }}><Btn label="Archive" kind="danger" small onPress={() => void archive()} disabled={loading} /></View>
        </Row>
        <Body style={{ fontWeight: "700", marginTop: 12 }}>Weighted comparison</Body>
        {evaluation?.evaluations.map((row) => <Row key={row.optionId} style={{ justifyContent: "space-between", marginVertical: 5 }}>
          <Body>{selected.options.find((option) => option.id === row.optionId)?.name ?? row.optionId} · #{row.rank}</Body>
          <Body style={{ color: c.accent, fontWeight: "700" }}>{row.score.toFixed(1)}/100</Body>
        </Row>)}
        <Body muted>{evaluation?.disclaimer ?? "Loading evaluation…"}</Body>
        <Body style={{ fontWeight: "700", marginTop: 10 }}>Choose an option</Body>
        {selected.options.map((option) => <Btn key={option.id} label={`${chosen === option.id ? "✓ " : ""}${option.name}`} kind={chosen === option.id ? "primary" : "secondary"} small onPress={() => setChosen(option.id)} />)}
        <Field label="Decision rationale (minimum 10 characters)" value={rationale} onChangeText={setRationale} multiline maxLength={5000} />
        <Btn label="Record my decision" onPress={() => void record()} disabled={!chosen || rationale.trim().length < 10 || loading} busy={loading} />
      </> : <>
        <Body>Chosen: {selected.options.find((option) => option.id === selected.chosenOptionId)?.name ?? " - "}</Body>
        <Body>{selected.decisionRationale}</Body>
        {selected.status === "decided" ? <Btn label="Archive" kind="danger" small onPress={() => void archive()} disabled={loading} /> : null}
      </>}
      <Btn label="Close" kind="quiet" onPress={() => setSelected(null)} />
    </Card> : null}
  </Screen>;
}
