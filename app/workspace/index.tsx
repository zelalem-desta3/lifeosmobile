import { useState } from "react";
import { Pressable } from "react-native";
import { router, Stack } from "expo-router";
import { Body, Card, Empty, Field, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import ws from "../../src/data/workspaces.json";

export type WsField = { key: string; label: string; required?: boolean; type?: string; options?: string[] };
export type Workspace = { slug: string; title: string; description: string; fields: WsField[] };
export const WORKSPACES = ws as unknown as Workspace[];

export default function Workspaces() {
  const [q, setQ] = useState("");
  const list = WORKSPACES.filter((w) => `${w.title} ${w.description}`.toLowerCase().includes(q.toLowerCase()));
  return (
    <Screen>
      <Stack.Screen options={{ title: "Workspaces" }} />
      <Title sub={`${WORKSPACES.length} trackers, stored on this phone.`}>Workspaces</Title>
      <Field label="Search" value={q} onChangeText={setQ} />
      {list.length === 0 ? <Empty title="No matches" /> : list.map((w) => <Pressable key={w.slug} accessibilityRole="button" onPress={() => router.push(`/workspace/${w.slug}`)}><Card><Body style={{ color: c.text, fontWeight: "700", fontSize: 16 }}>{w.title}</Body><Body muted style={{ fontSize: 13 }}>{w.description}</Body></Card></Pressable>)}
    </Screen>
  );
}
