import { useState } from "react";
import { Stack } from "expo-router";
import { Body, Btn, Card, Chip, Eyebrow, Field, Row, Screen, Title } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import { keyStore, useApp } from "../src/state/AppProvider";
import wisdom from "../src/data/wisdom.json";
import { askGemini, DEFAULT_MODEL } from "../src/ai/gemini";

type Persona = { id: string; name: string; voice: string; lens: string; opens: string };
type Model = { id: string; name: string; prompt: string };
type Bias = { id: string; name: string; description: string; check: string; defense: string };
const W = wisdom as unknown as { ADVISOR_PERSONAS: Persona[]; MENTAL_MODELS: Model[]; COGNITIVE_BIASES: Bias[] };
const TABS = ["advisors", "models", "biases"] as const;

export default function Wisdom() {
  const { store } = useApp();
  const [tab, setTab] = useState<(typeof TABS)[number]>("advisors");
  const [who, setWho] = useState<Persona | null>(null); const [q, setQ] = useState(""); const [ans, setAns] = useState<string | null>(null); const [busy, setBusy] = useState(false);
  async function ask() {
    if (!who || !q.trim()) return; setBusy(true); setAns(null);
    const system = `You answer as "${who.name}" (${who.voice}). Lens: ${who.lens} Style: ${who.opens} Be concise (under 180 words), concrete, and honest. You only advise; do not claim to have done anything. For medical, legal or financial decisions give general information and suggest a qualified professional.`;
    const r = await askGemini({ apiKey: (await keyStore.get()) ?? undefined, model: (await store.getMeta("gemini.model")) ?? DEFAULT_MODEL, system, prompt: q.trim() });
    setBusy(false); setAns(r.ok ? r.text : r.message);
  }
  return (
    <Screen>
      <Stack.Screen options={{ title: "Wisdom" }} />
      <Title sub="Reference works offline. Advisor answers need internet and your Gemini key.">Wisdom & advisors</Title>
      <Row wrap style={{ marginBottom: 12 }}>{TABS.map((t) => <Chip key={t} label={t} on={tab === t} onPress={() => setTab(t)} />)}</Row>
      {tab === "advisors" ? <>
        <Row wrap style={{ marginBottom: 12 }}>{W.ADVISOR_PERSONAS.map((p) => <Chip key={p.id} label={p.name} on={who?.id === p.id} onPress={() => { setWho(p); setAns(null); }} />)}</Row>
        {who ? <Card><Eyebrow>{who.voice}</Eyebrow><Body>{who.lens}</Body>
          <Field label="Your question" value={q} onChangeText={setQ} multiline placeholder="Describe the decision or problem" />
          <Btn label={`Ask ${who.name}`} busy={busy} disabled={!q.trim()} onPress={() => void ask()} />
          {ans ? <Body style={{ marginTop: 12, color: c.text }}>{ans}</Body> : null}</Card> : <Card><Body muted>Pick an advisor.</Body></Card>}
      </> : null}
      {tab === "models" ? W.MENTAL_MODELS.map((m) => <Card key={m.id}><Body style={{ color: c.text, fontWeight: "700" }}>{m.name}</Body><Body muted>{m.prompt}</Body></Card>) : null}
      {tab === "biases" ? W.COGNITIVE_BIASES.map((b) => <Card key={b.id}><Body style={{ color: c.text, fontWeight: "700" }}>{b.name}</Body><Body>{b.description}</Body><Body muted style={{ marginTop: 4 }}>Check: {b.check}</Body><Body muted>Defense: {b.defense}</Body></Card>) : null}
    </Screen>
  );
}
