import { useMemo, useState } from "react";
import { Pressable } from "react-native";
import { router, Stack } from "expo-router";
import { Body, Card, Chip, Empty, Field, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useCollection } from "../../src/state/AppProvider";
import type { QuestionnaireRun } from "../../src/domain/types";
import templatesJson from "../../src/data/templates.json";
import type { AnswerMap } from "../../src/lib/conditions";
import { progress, type Template } from "../../src/lib/questionnaire";

const TEMPLATES = templatesJson as unknown as Template[];
export default function Questionnaires() {
  const { items: runs } = useCollection<QuestionnaireRun>("questionnaire_runs");
  const [q, setQ] = useState(""); const [cat, setCat] = useState("all");
  const cats = useMemo(() => ["all", ...Array.from(new Set(TEMPLATES.map((t) => t.category))).sort()], []);
  const list = TEMPLATES.filter((t) => (cat === "all" || t.category === cat) && (`${t.name} ${t.description}`.toLowerCase().includes(q.toLowerCase())));
  return (
    <Screen>
      <Stack.Screen options={{ title: "Questionnaires" }} />
      <Title sub={`${TEMPLATES.length} templates. Your answers save automatically.`}>Questionnaires</Title>
      <Field label="Search" value={q} onChangeText={setQ} placeholder="e.g. focus, finance, confidence" />
      <Row wrap style={{ marginBottom: 12 }}>{cats.map((x) => <Chip key={x} label={x} on={cat === x} onPress={() => setCat(x)} />)}</Row>
      {list.length === 0 ? <Empty title="No matches" /> : list.map((t) => {
        const run = runs.find((r) => r.familyId === t.familyId);
        const p = run ? progress(t, run.answers as AnswerMap) : null;
        return <Pressable key={t.familyId} accessibilityRole="button" onPress={() => router.push(`/questionnaires/${t.familyId}`)}>
          <Card><Body style={{ color: c.text, fontWeight: "700", fontSize: 16 }}>{t.name}</Body><Body muted style={{ fontSize: 13 }}>{t.description}</Body>
            <Row wrap style={{ marginTop: 6 }}><Pill label={t.category} />{run ? <Pill label={run.status === "completed" ? "completed" : `${p?.percent ?? 0}% answered`} tone={run.status === "completed" ? "ok" : "info"} /> : null}</Row></Card>
        </Pressable>;
      })}
    </Screen>
  );
}
