import { useMemo, useState } from "react";
import { Alert, Text, View } from "react-native";
import { router } from "expo-router";
import { Stack } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { useApp, useCollection } from "../state/AppProvider";
import { Body, Bar, Btn, Card, Chip, Empty, Eyebrow, Field, Pill, Row, Screen, Title } from "./kit";
import { c } from "./theme";
import { FEATURE_CONFIGS, type FeatureConfig, type FeatureField, type FeatureId } from "../features/catalog";
import type { Doc } from "../db/store";
import { dateKey } from "../domain/logic";

function numeric(value: unknown): number { const n = Number(value); return Number.isFinite(n) ? n : 0; }
function money(value: number, currency: string): string { return `${currency || "—"} ${value.toLocaleString(undefined, { maximumFractionDigits: 2 })}`; }

export function FeatureModule({ id }: { id: FeatureId }) {
  const config = FEATURE_CONFIGS[id];
  const { store } = useApp();
  const { items, loading } = useCollection<Doc>(config.collection);
  const { items: budgets } = useCollection<Doc>("finance_budgets");
  const { items: executionTasks } = useCollection<Doc>("execution_tasks");
  const [values, setValues] = useState<Record<string, string>>({});
  const [status, setStatus] = useState(config.statusLabels[0]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [query, setQuery] = useState("");
  const [showForm, setShowForm] = useState(false);
  const [budgetLimit, setBudgetLimit] = useState(""); const [budgetCurrency, setBudgetCurrency] = useState("ETB"); const [budgetBusy, setBudgetBusy] = useState(false);
  const [taskProject, setTaskProject] = useState(""); const [taskTitle, setTaskTitle] = useState(""); const [taskDue, setTaskDue] = useState(""); const [taskBusy, setTaskBusy] = useState(false);

  const filtered = useMemo(() => items.filter((item) => `${item.title ?? ""} ${item.note ?? ""} ${item.category ?? ""} ${item.body ?? ""}`.toLowerCase().includes(query.toLowerCase())), [items, query]);
  const totals = useMemo(() => {
    if (id !== "finance") return null;
    const grouped = new Map<string, { income: number; expense: number }>();
    for (const item of items) {
      const currency = String(item.currency ?? "ETB");
      const row = grouped.get(currency) ?? { income: 0, expense: 0 };
      if (item.status === "Income") row.income += numeric(item.amount);
      else if (item.status !== "Transfer") row.expense += numeric(item.amount);
      grouped.set(currency, row);
    }
    return Array.from(grouped.entries()).map(([currency, row]) => ({ currency, ...row, net: row.income - row.expense }));
  }, [id, items]);
  const currentMonth = dateKey().slice(0, 7);
  const monthExpenseByCurrency = useMemo(() => {
    const grouped = new Map<string, number>();
    for (const item of items) {
      if (String(item.date ?? "").slice(0, 7) !== currentMonth || item.status === "Income" || item.status === "Transfer") continue;
      const currency = String(item.currency ?? "ETB");
      grouped.set(currency, (grouped.get(currency) ?? 0) + numeric(item.amount));
    }
    return grouped;
  }, [items, currentMonth]);

  function reset() { setValues({}); setStatus(config.statusLabels[0]); setError(""); setShowForm(false); }
  function validate(): string | null {
    for (const field of config.fields) if (field.required && !(values[field.key] ?? "").trim()) return `${field.label} is required.`;
    if (id === "finance" && (!(numeric(values.amount) > 0) || !Number.isFinite(Number(values.amount)))) return "Enter an amount greater than zero.";
    if (id === "skills" && (numeric(values.level) < 0 || numeric(values.level) > 5 || numeric(values.targetLevel) > 5)) return "Skill levels must be between 0 and 5.";
    if (id === "focus" && (numeric(values.minutes) <= 0 || numeric(values.minutes) > 1440)) return "Focus minutes must be between 1 and 1,440.";
    if (id === "wellbeing" && ["energy", "stress"].some((k) => values[k] && (numeric(values[k]) < 1 || numeric(values[k]) > 5))) return "Energy and stress scores must be between 1 and 5.";
    return null;
  }
  async function save() {
    const issue = validate(); if (issue) { setError(issue); return; }
    setSaving(true); setError("");
    try {
      const title = values.title.trim();
      const payload: Record<string, unknown> = { ...values, title, status, date: values.date || dateKey() };
      if (id === "finance") payload.currency = (values.currency || "ETB").toUpperCase();
      if (id === "skills") { payload.level = numeric(values.level); payload.targetLevel = numeric(values.targetLevel); payload.practice = numeric(values.practice); }
      if (id === "focus") { payload.minutes = numeric(values.minutes); payload.quality = values.quality ? numeric(values.quality) : null; }
      if (id === "wellbeing") { payload.energy = numeric(values.energy); payload.stress = numeric(values.stress); payload.sleep = numeric(values.sleep); }
      await store.put(config.collection, payload);
      reset();
    } catch (e) { setError(e instanceof Error ? e.message : "Could not save this record."); }
    finally { setSaving(false); }
  }
  async function saveBudget() {
    const amount = Number(budgetLimit);
    if (!Number.isFinite(amount) || amount <= 0) { setError("Monthly budget must be greater than zero."); return; }
    setBudgetBusy(true); setError("");
    try {
      const currency = budgetCurrency.trim().toUpperCase() || "ETB";
      const existing = budgets.find((x) => x.month === currentMonth && x.currency === currency);
      await store.put("finance_budgets", { ...(existing ? { id: existing.id } : {}), month: currentMonth, currency, limit: amount });
      setBudgetLimit("");
    } catch (e) { setError(e instanceof Error ? e.message : "Could not save the budget."); }
    finally { setBudgetBusy(false); }
  }
  async function addProjectTask() {
    if (!taskProject || taskTitle.trim().length < 2) { setError("Choose a project and enter a task title."); return; }
    setTaskBusy(true); setError("");
    try {
      const project = items.find((x) => x.id === taskProject);
      await store.put("execution_tasks", { projectId: taskProject, projectTitle: String(project?.title ?? "Project"), title: taskTitle.trim(), dueDate: taskDue.trim(), status: "Not started", priority: "medium" });
      setTaskTitle(""); setTaskDue(""); setTaskProject("");
    } catch (e) { setError(e instanceof Error ? e.message : "Could not add this project task."); }
    finally { setTaskBusy(false); }
  }
  async function cycle(item: Doc) {
    const current = String(item.status ?? config.statusLabels[0]);
    const next = config.statusLabels[(config.statusLabels.indexOf(current) + 1) % config.statusLabels.length];
    try { await store.patch(config.collection, item.id, { status: next }); }
    catch (e) { Alert.alert("Update failed", e instanceof Error ? e.message : "Please retry."); }
  }
  function remove(item: Doc) {
    Alert.alert("Delete this record?", "This record will be removed from the active list. It cannot be restored from this screen.", [
      { text: "Cancel", style: "cancel" },
      { text: "Delete", style: "destructive", onPress: () => { void store.remove(config.collection, item.id).catch((e) => Alert.alert("Delete failed", e instanceof Error ? e.message : "Please retry.")); } },
    ]);
  }
  const statusColor = (value: string) => value === "Completed" || value === "Applied" || value === "Demonstrated" || value === "Income" || value === "Logged" ? "ok" as const : value === "Blocked" || value === "Needs attention" || value === "Interrupted" || value === "On hold" ? "warn" as const : "info" as const;

  return <Screen>
    <Stack.Screen options={{ title: config.title }} />
    <Eyebrow>{config.eyebrow}</Eyebrow>
    <Row style={{ alignItems: "flex-start", gap: 12, marginBottom: 8 }}>
      <View style={{ flex: 1 }}><Title sub={config.description}>{config.title}</Title></View>
      <View style={{ width: 46, height: 46, borderRadius: 15, backgroundColor: c.accentSoft, alignItems: "center", justifyContent: "center" }}><Ionicons name={config.icon} size={24} color={c.accent} /></View>
    </Row>
    {totals ? <Card>
      <Eyebrow>RECORDED CASH FLOW</Eyebrow>
      {totals.length === 0 ? <Body muted>No transactions recorded yet.</Body> : totals.map((row) => <View key={row.currency} style={{ marginTop: 9 }}>
        <Body style={{ color: c.text, fontWeight: "800" }}>{row.currency}</Body>
        <Row style={{ gap: 8, marginTop: 5 }}>
          <View style={{ flex: 1 }}><Body muted style={{ fontSize: 12 }}>Income</Body><Text style={{ color: c.accent, fontSize: 16, fontWeight: "800" }}>{money(row.income, row.currency)}</Text></View>
          <View style={{ flex: 1 }}><Body muted style={{ fontSize: 12 }}>Expenses</Body><Text style={{ color: c.bad, fontSize: 16, fontWeight: "800" }}>{money(row.expense, row.currency)}</Text></View>
        </Row>
        <Row style={{ justifyContent: "space-between", marginTop: 4 }}><Body muted style={{ fontSize: 12 }}>Net recorded</Body><Text style={{ color: row.net >= 0 ? c.accent : c.bad, fontWeight: "900" }}>{money(row.net, row.currency)}</Text></Row>
      </View>)}
      <Body muted style={{ fontSize: 11, marginTop: 8 }}>Only recorded entries are included. Currencies are not converted; reconcile against your statements.</Body>
    </Card> : null}
    {id === "finance" ? <Card>
      <Eyebrow>MONTHLY BUDGETS · {currentMonth}</Eyebrow>
      <Body muted style={{ fontSize: 12, marginBottom: 10 }}>Set a spending ceiling per currency. Recorded expenses are compared with the matching month's budget.</Body>
      <Row style={{ gap: 8 }}><View style={{ flex: 1 }}><Field label="Monthly limit" value={budgetLimit} onChangeText={setBudgetLimit} keyboardType="decimal-pad" placeholder="e.g. 12000"/></View><View style={{ width: 76 }}><Field label="Currency" value={budgetCurrency} onChangeText={setBudgetCurrency} maxLength={3}/></View></Row>
      <Btn small label="Save monthly budget" busy={budgetBusy} onPress={() => void saveBudget()}/>
      {budgets.filter((x) => x.month === currentMonth).map((budget) => { const spent = monthExpenseByCurrency.get(String(budget.currency)) ?? 0; const limit = numeric(budget.limit); const percent = limit > 0 ? spent / limit * 100 : 0; return <View key={budget.id} style={{ marginTop: 13 }}><Row style={{ justifyContent: "space-between" }}><Body style={{ color: c.text, fontWeight: "800" }}>{String(budget.currency)} budget</Body><Body style={{ color: percent > 100 ? c.bad : c.text, fontWeight: "800" }}>{money(spent, String(budget.currency))} / {money(limit, String(budget.currency))}</Body></Row><View style={{ marginTop: 7 }}><Bar value={percent}/></View><Body muted style={{ fontSize: 11, marginTop: 4 }}>{percent > 100 ? `${(spent - limit).toLocaleString()} over budget` : `${Math.max(0, limit - spent).toLocaleString()} remaining`}</Body></View>; })}
    </Card> : null}
    {id === "skills" ? <Card><Row style={{ justifyContent: "space-between" }}><Body style={{ color: c.text, fontWeight: "800" }}>Skill evidence principle</Body><Pill label="0–5 scale" tone="info" /></Row><Body muted style={{ marginTop: 5, fontSize: 12 }}>Level 1–2: learning basics. Level 3: can perform with guidance. Level 4: independent. Level 5: can teach and handle complex cases. Record evidence, not optimism.</Body></Card> : null}
    {id === "projects" ? <Card>
      <Eyebrow>PROJECT TASKS</Eyebrow>
      <Body muted style={{ fontSize: 12, marginBottom: 9 }}>Create actionable work items under a saved project. Tasks remain separate from your global LIFEOS task list.</Body>
      {items.length === 0 ? <Body muted style={{ fontSize: 12 }}>Save a project first, then add tasks to it.</Body> : <>
        <Body muted style={{ fontSize: 12 }}>Choose project</Body><Row wrap style={{ gap: 7, marginTop: 7, marginBottom: 10 }}>{items.map((project) => <Chip key={project.id} label={String(project.title)} on={taskProject === project.id} onPress={() => setTaskProject(project.id)}/>)}</Row>
        <Field label="Task title" value={taskTitle} onChangeText={setTaskTitle} placeholder="A deliverable you can verify" maxLength={160}/>
        <Field label="Due date (YYYY-MM-DD)" value={taskDue} onChangeText={setTaskDue} placeholder="Optional" maxLength={10}/>
        <Btn small label="Add project task" busy={taskBusy} disabled={!taskProject || taskTitle.trim().length < 2} onPress={() => void addProjectTask()}/>
      </>}
    </Card> : null}
    {id === "strategist" ? <Card><Body style={{ color: c.text, fontWeight: "800" }}>Challenge your strategy</Body><Body muted style={{ fontSize: 12, marginTop: 4 }}>Use the existing LIFEOS AI Coach to test assumptions, identify blind spots and turn the next action into a practical plan. Review AI suggestions before acting.</Body><Btn small label="Open AI Coach" onPress={() => router.push("/(tabs)/coach")}/></Card> : null}
    {error ? <Body style={{ color: c.bad, marginBottom: 10 }}>{error}</Body> : null}
    <Row style={{ justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}><View><Eyebrow>YOUR RECORDS</Eyebrow><Body muted style={{ fontSize: 12 }}>{items.length} saved · stored on this device</Body></View><Btn small label={showForm ? "Close form" : "＋ Add new"} onPress={() => { setShowForm(!showForm); setError(""); }} /></Row>
    {showForm ? <Card>
      {config.fields.map((field: FeatureField) => <Field key={field.key} label={field.label} value={values[field.key] ?? ""} onChangeText={(value) => setValues((old) => ({ ...old, [field.key]: value }))} placeholder={field.placeholder} multiline={field.multiline} keyboardType={field.keyboard === "numeric" || field.keyboard === "decimal-pad" ? field.keyboard : "default"} maxLength={field.maxLength} />)}
      <Body muted style={{ fontSize: 12 }}>Status</Body>
      <Row wrap style={{ gap: 7, marginTop: 8, marginBottom: 14 }}>{config.statusLabels.map((x) => <Chip key={x} label={x} on={status === x} onPress={() => setStatus(x)} />)}</Row>
      <Row><View style={{ flex: 1 }}><Btn label="Save record" busy={saving} onPress={() => void save()} /></View><Btn label="Cancel" kind="secondary" onPress={reset} /></Row>
    </Card> : null}
    {items.length > 3 ? <Field label="Search records" value={query} onChangeText={setQuery} placeholder="Search title, note or category" /> : null}
    {loading ? <Card><Body muted>Loading your records…</Body></Card> : filtered.length === 0 ? <Empty title={query ? "No matching records" : config.emptyTitle} hint={query ? "Try a different search." : config.emptyHint} /> : filtered.map((item) => {
      const title = String(item.title ?? "Untitled"); const state = String(item.status ?? config.statusLabels[0]);
      const secondary = id === "finance" ? `${String(item.currency ?? "ETB")} ${numeric(item.amount).toLocaleString()} · ${String(item.category ?? state)}`
        : id === "focus" ? `${numeric(item.minutes)} min · ${String(item.category ?? "Focus")}`
        : id === "skills" ? `Level ${numeric(item.level)}/5 · target ${numeric(item.targetLevel)}/5`
        : id === "wellbeing" ? `Energy ${numeric(item.energy)}/5 · stress ${numeric(item.stress)}/5`
        : String(item.nextAction ?? item.category ?? item.source ?? item.objective ?? item.why ?? "");
      const progress = id === "skills" ? Math.max(0, Math.min(100, numeric(item.level) / Math.max(1, numeric(item.targetLevel)) * 100)) : null;
      return <Card key={item.id}>
        <Row style={{ alignItems: "flex-start" }}><View style={{ flex: 1, gap: 4 }}><Body style={{ color: c.text, fontWeight: "800", fontSize: 16 }}>{title}</Body>{secondary ? <Body muted style={{ fontSize: 12 }}>{secondary}</Body> : null}</View><Pill label={state} tone={statusColor(state)} /></Row>
        {typeof item.body === "string" ? <Body style={{ marginTop: 8 }}>{item.body}</Body> : null}
        {typeof item.note === "string" ? <Body muted style={{ marginTop: 8 }}>{item.note}</Body> : null}
        {progress !== null ? <View style={{ marginTop: 10 }}><Bar value={progress} /><Body muted style={{ fontSize: 11, marginTop: 4 }}>{Math.round(progress)}% of target proficiency</Body></View> : null}
        {id === "projects" ? executionTasks.filter((task) => task.projectId === item.id).map((task) => <Row key={task.id} style={{ justifyContent: "space-between", marginTop: 8, gap: 8 }}><View style={{ flex: 1 }}><Body style={{ color: c.text, fontSize: 13 }}>{String(task.title)}</Body><Body muted style={{ fontSize: 10 }}>{String(task.dueDate || "No due date")} · {String(task.status)}</Body></View><Btn small kind="secondary" label={task.status === "Completed" ? "Reopen" : "Done"} onPress={() => void store.patch("execution_tasks", task.id, { status: task.status === "Completed" ? "In progress" : "Completed" })}/></Row>) : null}
        {id === "finance" ? <Text style={{ color: state === "Income" ? c.accent : c.text, fontWeight: "900", fontSize: 19, marginTop: 8 }}>{money(numeric(item.amount), String(item.currency ?? "ETB"))}</Text> : null}
        <Row wrap style={{ marginTop: 10 }}><Btn small kind="secondary" label={`Status: ${state} · Change`} onPress={() => void cycle(item)} /><Btn small kind="quiet" label="Delete" onPress={() => remove(item)} /></Row>
      </Card>;
    })}
    <Card tone="warn"><Body style={{ color: c.text, fontWeight: "800" }}>Data and backup</Body><Body muted style={{ fontSize: 12, marginTop: 5 }}>Records are saved locally in LIFEOS SQLite. Include local records in your encrypted device backup where supported. Do not enter passwords, API keys or recovery secrets here—use Secure Vault.</Body></Card>
  </Screen>;
}
