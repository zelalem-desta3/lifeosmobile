import { useState } from "react";
import { Alert, Switch, View } from "react-native";
import { Stack, useLocalSearchParams } from "expo-router";
import { Body, Btn, Card, Chip, Empty, Field, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useApp, useCollection } from "../../src/state/AppProvider";
import type { Doc } from "../../src/db/store";
import { WORKSPACES, type WsField } from "./index";

export default function WorkspaceScreen() {
  const { slug } = useLocalSearchParams<{ slug: string }>();
  const w = WORKSPACES.find((x) => x.slug === slug);
  const { store } = useApp();
  const col = `ws_${slug}`;
  const { items } = useCollection<Doc>(col);
  const [form, setForm] = useState<Record<string, unknown> | null>(null); const [editId, setEditId] = useState<string | undefined>(); const [err, setErr] = useState<string | null>(null);
  if (!w) return <Screen><Empty title="Workspace not found" /></Screen>;

  function validate(f: WsField, v: unknown): string | null {
    const blank = v === undefined || v === "" || v === null;
    if (blank) return f.required ? `${f.label} is required.` : null;
    if (f.type === "number" && !Number.isFinite(Number(v))) return `${f.label} must be a number.`;
    if (f.type === "date" && !/^\d{4}-\d{2}-\d{2}$/.test(String(v))) return `${f.label} must look like 2026-12-31.`;
    return null;
  }
  async function save() {
    for (const f of w!.fields) { const e = validate(f, form?.[f.key]); if (e) return setErr(e); }
    const data: Record<string, unknown> = {};
    for (const f of w!.fields) { const v = form?.[f.key]; if (v !== undefined && v !== "") data[f.key] = f.type === "number" ? Number(v) : v; }
    await store.put(col, { ...data, ...(editId ? { id: editId } : {}) }); setForm(null); setEditId(undefined); setErr(null);
  }
  const title = (d: Doc) => String(d[w.fields[0]?.key ?? ""] ?? "Untitled");
  const set = (k: string, v: unknown) => setForm((p) => ({ ...(p ?? {}), [k]: v }));

  return (
    <Screen>
      <Stack.Screen options={{ title: w.title }} />
      <Title sub={w.description}>{w.title}</Title>
      {form ? <Card>
        {w.fields.map((f) => f.type === "select" ? <View key={f.key} style={{ marginBottom: 12 }}><Body style={{ color: c.sub, fontWeight: "700", marginBottom: 6 }}>{f.label}</Body><Row wrap>{(f.options ?? []).map((o) => <Chip key={o} label={o} on={form[f.key] === o} onPress={() => set(f.key, form[f.key] === o ? undefined : o)} />)}</Row></View>
          : f.type === "checkbox" ? <Row key={f.key} style={{ marginBottom: 12 }}><Body style={{ flex: 1, color: c.text }}>{f.label}</Body><Switch value={form[f.key] === true} onValueChange={(v) => set(f.key, v)} /></Row>
          : <Field key={f.key} label={f.label + (f.required ? " *" : "")} value={form[f.key] === undefined ? "" : String(form[f.key])} onChangeText={(t) => set(f.key, t)} multiline={f.type === "textarea"} keyboardType={f.type === "number" ? "decimal-pad" : f.type === "date" ? "numbers-and-punctuation" : "default"} placeholder={f.type === "date" ? "YYYY-MM-DD" : undefined} />)}
        {err ? <Body style={{ color: c.bad, marginBottom: 8 }}>{err}</Body> : null}
        <Row><Btn label="Save" onPress={() => void save()} /><Btn kind="quiet" label="Cancel" onPress={() => { setForm(null); setEditId(undefined); setErr(null); }} /></Row>
      </Card> : <Btn label="Add entry" onPress={() => { setForm({}); setEditId(undefined); }} />}
      <View style={{ height: 12 }} />
      {items.length === 0 ? <Empty title="No entries yet" /> : items.sort((a, b) => b.updatedAt - a.updatedAt).map((d) => <Card key={d.id}>
        <Body style={{ color: c.text, fontWeight: "700" }}>{title(d)}</Body>
        <Row wrap style={{ marginVertical: 6 }}>{w.fields.slice(1, 5).filter((f) => d[f.key] !== undefined && f.type !== "textarea").map((f) => <Pill key={f.key} label={`${f.label}: ${String(d[f.key]).slice(0, 24)}`} />)}</Row>
        <Row><Btn small kind="secondary" label="Edit" onPress={() => { setForm({ ...d }); setEditId(d.id); }} /><Btn small kind="danger" label="Delete" onPress={() => Alert.alert("Delete entry?", title(d), [{ text: "Cancel", style: "cancel" }, { text: "Delete", style: "destructive", onPress: () => void store.remove(col, d.id) }])} /></Row>
      </Card>)}
    </Screen>
  );
}
