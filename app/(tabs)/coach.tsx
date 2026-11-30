import { useEffect, useRef, useState } from "react";
import { KeyboardAvoidingView, Platform, ScrollView, View } from "react-native";
import { router } from "expo-router";
import { SafeAreaView } from "react-native-safe-area-context";
import { Body, Btn, Card, CopyableText, Eyebrow, Field, Pill, Row, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { keyStore, useApp, useCollection } from "../../src/state/AppProvider";
import type { CoachMessage, Goal, Task } from "../../src/domain/types";
import { askGemini, buildCoachSystem, DEFAULT_MODEL } from "../../src/ai/gemini";
import { parseCoachReply } from "../../src/lib/coach-format";

const LABEL: Record<string, string> = { next: "Next action", data: "Your data", assumption: "Assumption", alternative: "Alternative", question: "Question", effort: "Effort" };

function Reply({ text }: { text: string }) {
  const p = parseCoachReply(text);
  return <View>{p.intro ? <Body style={{ color: c.text }}>{p.intro}</Body> : null}
    {p.sections.map((s, i) => <View key={i} style={{ marginTop: 8 }}><Eyebrow>{LABEL[s.kind] ?? s.kind}</Eyebrow><Body style={{ color: c.text }}>{s.body}</Body></View>)}
    {p.effort ? <Body muted style={{ marginTop: 6 }}>{p.effort}</Body> : null}<View style={{ marginTop: 10 }}><CopyableText text={text} /></View></View>;
}

export default function Coach() {
  const { store } = useApp();
  const { items: msgs } = useCollection<CoachMessage>("coach_messages");
  const { items: goals } = useCollection<Goal>("goals");
  const { items: tasks } = useCollection<Task>("tasks");
  const [text, setText] = useState(""); const [busy, setBusy] = useState(false); const [hasKey, setHasKey] = useState(true);
  const scroller = useRef<ScrollView>(null);
  const chat = msgs.filter((m) => !m.goalId).sort((a, b) => a.createdAt - b.createdAt);
  useEffect(() => { void keyStore.get().then((k) => setHasKey(!!k)); }, [msgs.length]);
  useEffect(() => { scroller.current?.scrollToEnd({ animated: true }); }, [chat.length]);

  async function send(prompt: string, existingId?: string) {
    setBusy(true);
    const userMsg = existingId ? ((await store.get("coach_messages", existingId)) as CoachMessage) : ((await store.put("coach_messages", { role: "user", content: prompt, status: "pending" })) as CoachMessage);
    const key = await keyStore.get(); const model = (await store.getMeta("gemini.model")) ?? DEFAULT_MODEL;
    const history = chat.filter((m) => m.status === "sent" && m.id !== userMsg.id);
    const res = await askGemini({ apiKey: key ?? undefined, model, system: buildCoachSystem({ goals, tasks }), history, prompt });
    if (res.ok) { await store.patch("coach_messages", userMsg.id, { status: "sent" }); await store.put("coach_messages", { role: "assistant", content: res.text, status: "sent" }); }
    else await store.patch("coach_messages", userMsg.id, { status: res.reason === "offline" || res.reason === "no_key" ? "pending" : "failed", error: res.message });
    setBusy(false);
  }
  const pending = chat.filter((m) => m.role === "user" && m.status !== "sent");

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: c.bg }} edges={["top"]}>
      <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === "ios" ? "padding" : undefined}>
        <ScrollView ref={scroller} contentContainerStyle={{ padding: 16, paddingBottom: 12 }} keyboardShouldPersistTaps="handled">
          <Title sub="Advice only. It reads your goals and tasks from this phone and asks Gemini directly.">Coach</Title>
          {!hasKey ? <Card tone="warn"><Body>Add your Gemini API key to use the coach.</Body><Btn small label="Open settings" onPress={() => router.push("/settings")} /></Card> : null}
          {chat.length === 0 ? <Card><Body muted>Try: "What should I do in the next 30 minutes?"</Body></Card> : null}
          {chat.map((m) => <Card key={m.id} style={m.role === "user" ? { backgroundColor: c.surface2, marginLeft: 32 } : { marginRight: 16 }}>
            {m.role === "assistant" ? <Reply text={m.content} /> : <Body style={{ color: c.text }}>{m.content}</Body>}
            {m.role === "user" && m.status !== "sent" ? <Row style={{ marginTop: 8 }}><Pill label={m.status === "pending" ? "waiting to send" : "failed"} tone={m.status === "pending" ? "warn" : "bad"} /><Btn small kind="secondary" label="Retry" disabled={busy} onPress={() => void send(m.content, m.id)} /></Row> : null}
          </Card>)}
          {pending.length > 1 ? <Body muted>{pending.length} questions are waiting to be sent.</Body> : null}
        </ScrollView>
        <View style={{ padding: 12, borderTopWidth: 1, borderTopColor: c.line, backgroundColor: c.surface }}>
          <Field label="Ask the coach" value={text} onChangeText={setText} placeholder="Ask about your goals or tasks" multiline />
          <Btn label="Send" busy={busy} disabled={!text.trim()} onPress={() => { const t = text.trim(); setText(""); void send(t); }} />
        </View>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}
