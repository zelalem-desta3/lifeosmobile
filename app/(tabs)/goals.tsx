import { c } from "../../src/ui/theme";
import { useState } from "react";
import { Pressable, View } from "react-native";
import { router } from "expo-router";
import { Body, Btn, Card, Chip, Empty, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { useCollection } from "../../src/state/AppProvider";
import type { Goal } from "../../src/domain/types";

const FILTERS = ["active", "completed", "archived"] as const;
export default function Goals() {
  const { items } = useCollection<Goal>("goals");
  const [f, setF] = useState<(typeof FILTERS)[number]>("active");
  const list = items.filter((g) => g.status === f).sort((a, b) => b.updatedAt - a.updatedAt);
  return (
    <Screen>
      <Title sub="Each goal has its own lifecycle: milestones, tasks, evidence, review and recovery.">Goals</Title>
      <Row wrap><View style={{ flex: 1 }}><Btn label="New local goal" onPress={() => router.push("/goal/new")} /></View><View style={{ flex: 1 }}><Btn label="Cloud goals" kind="secondary" onPress={() => router.push("/cloud-goals")} /></View></Row>
      <Row wrap style={{ marginVertical: 12 }}>{FILTERS.map((x) => <Chip key={x} label={x} on={f === x} onPress={() => setF(x)} />)}</Row>
      {list.length === 0 ? <Empty title={`No ${f} goals`} hint={f === "active" ? "Create one to get started." : undefined} /> : list.map((g) =>
        <Pressable key={g.id} accessibilityRole="button" onPress={() => router.push(`/goal/${g.id}`)}>
          <Card><Body style={{ color: c.text, fontWeight: "700", fontSize: 17 }}>{g.title}</Body>
            <Row wrap style={{ marginTop: 6 }}><Pill label={g.category} /><Pill label={g.priority} tone={g.priority === "critical" || g.priority === "high" ? "warn" : undefined} />{g.targetDate ? <Pill label={`target ${g.targetDate.slice(0, 10)}`} /> : null}</Row></Card>
        </Pressable>)}
    </Screen>
  );
}
