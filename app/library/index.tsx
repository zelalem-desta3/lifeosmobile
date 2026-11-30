import { useMemo, useState } from "react";
import { Pressable, View } from "react-native";
import { router, Stack } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { Bar, Body, Card, Empty, Eyebrow, Field, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useCollection } from "../../src/state/AppProvider";
import { BOOKS, condensedPercent, readMinutes } from "../../src/data/books";
import { percentDone, type Progress } from "../../src/lib/book-progress";
import type { Doc } from "../../src/db/store";

export default function Library() {
  const { items } = useCollection<Doc & Progress>("book-progress");
  const [query, setQuery] = useState("");
  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return q ? BOOKS.filter((b) => `${b.title} ${b.author} ${b.tagline}`.toLowerCase().includes(q)) : BOOKS;
  }, [query]);
  const totalDone = items.reduce((n, p) => n + (p.done?.length ?? 0), 0);
  return (
    <Screen>
      <Stack.Screen options={{ title: "Book library" }} />
      <Eyebrow>Independent learning library</Eyebrow>
      <Title sub="Read original study editions, capture your own thinking and turn ideas into practice.">Your library</Title>
      <Card tone="accent">
        <Row style={{ justifyContent: "space-between", alignItems: "center" }}>
          <View style={{ flex: 1 }}>
            <Eyebrow>Reading collection</Eyebrow>
            <Body style={{ color: c.text, fontWeight: "800", fontSize: 22 }}>{BOOKS.length} books</Body>
            <Body muted style={{ fontSize: 12 }}>Your progress is saved on this device</Body>
          </View>
          <View style={{ alignItems: "flex-end" }}>
            <Body style={{ color: c.accent, fontWeight: "800", fontSize: 24 }}>{totalDone}</Body>
            <Body muted style={{ fontSize: 11 }}>sections completed</Body>
          </View>
        </Row>
      </Card>
      <Field label="Search your library" value={query} onChangeText={setQuery} placeholder="Search title, author or topic" autoCapitalize="none" />
      {filtered.map((b) => {
        const p = items.find((i) => i.id === b.id);
        const pct = percentDone(p, b.chapters.map((ch) => ch.id));
        const cp = condensedPercent(b);
        return (
          <Pressable key={b.id} accessibilityRole="button" accessibilityLabel={`${b.title} by ${b.author}, ${pct} percent read`} onPress={() => router.push({ pathname: "/library/[id]", params: { id: b.id } })} style={({ pressed }) => ({ opacity: pressed ? 0.82 : 1 })}>
            <Card tone={b.kind === "condensed" ? "accent" : undefined}>
              <Row style={{ alignItems: "flex-start", gap: 12 }}>
                <View style={{ width: 48, height: 62, borderRadius: 10, backgroundColor: c.surface2, borderWidth: 1, borderColor: c.line, alignItems: "center", justifyContent: "center" }}>
                  <Ionicons name={b.icon as keyof typeof Ionicons.glyphMap} size={25} color={c.accent} />
                </View>
                <View style={{ flex: 1, gap: 3 }}>
                  {b.kind === "condensed" ? <Eyebrow>Written by you · Author edition</Eyebrow> : <Eyebrow>Curated study guide</Eyebrow>}
                  <Body style={{ color: c.text, fontWeight: "800", fontSize: 17 }}>{b.title}</Body>
                  <Body muted style={{ fontSize: 12 }}>{b.author}</Body>
                  <Body style={{ fontSize: 13, marginTop: 4 }}>{b.tagline}</Body>
                </View>
              </Row>
              <Row wrap style={{ marginTop: 12, marginBottom: 9 }}>
                <Pill label={`${b.chapters.length} chapters`} />
                <Pill label={`${readMinutes(b.chapters)} min`} />
                {cp !== null ? <Pill label={`≈${Math.round(cp)}% of original`} tone="ok" /> : <Pill label="Original study notes" tone="info" />}
              </Row>
              <Bar value={pct} />
              <Row style={{ justifyContent: "space-between", marginTop: 7 }}>
                <Body muted style={{ fontSize: 12 }}>{pct === 0 ? "Not started" : pct === 100 ? "Completed" : `${pct}% completed`}</Body>
                <Body style={{ color: c.accent, fontSize: 12, fontWeight: "800" }}>Open book  ›</Body>
              </Row>
            </Card>
          </Pressable>
        );
      })}
      {filtered.length === 0 ? <Empty title="No matching books" hint="Try a different title, author or topic." /> : null}
      <Body muted style={{ fontSize: 11, lineHeight: 17 }}>The Inner Edge is your own condensed edition, built from your manuscript. The other titles contain original study notes and practical analysis, not copied book chapters or a replacement for the published books.</Body>
    </Screen>
  );
}
