import { c, themed } from "../src/ui/theme";
import { useEffect, useState } from "react";
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";
import { useLocalSearchParams, useRouter } from "expo-router";
import { mobileApi } from "../src/api/client";
import { QuestionnaireScreen } from "../src/screens/QuestionnaireScreen";

type Template = { _id: string; name: string; version: number; goalCategory: string; description?: string };
export default function QuestionnaireRoute() {
  const { goalId } = useLocalSearchParams<{ goalId?: string }>();
  const router = useRouter();
  const [templates, setTemplates] = useState<Template[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { mobileApi.get<Template[]>("/questionnaires/templates").then(setTemplates).catch((e: any) => setError(e.message)).finally(() => setLoading(false)); }, []);
  if (selected) return <ScrollView style={styles.page}><QuestionnaireScreen templateId={selected} goalId={goalId} onComplete={() => router.back()} /></ScrollView>;
  return <ScrollView contentContainerStyle={styles.page}>
    <Pressable onPress={() => router.back()}><Text style={styles.link}>‹ Back to command center</Text></Pressable>
    <Text style={styles.title}>Goal discovery</Text><Text style={styles.subtitle}>Choose a published questionnaire. Your session saves against its exact version.</Text>
    {loading && <ActivityIndicator color={c.accent} />}
    {error && <Text style={styles.error}>{error}</Text>}
    {!loading && !error && templates.length === 0 && <Text style={styles.subtitle}>No published questionnaires on the server yet. On the PC run the server seed (pnpm --filter @lifeos/server seed) or publish one in the web Questionnaire Studio, then reopen this screen.</Text>}
    {templates.map(t => <Pressable key={t._id} style={styles.card} onPress={() => setSelected(t._id)}><Text style={styles.cardTitle}>{t.name}</Text><Text style={styles.subtitle}>v{t.version} · {t.goalCategory}</Text>{t.description ? <Text style={styles.subtitle}>{t.description}</Text> : null}<Text style={styles.link}>Start questionnaire →</Text></Pressable>)}
  </ScrollView>;
}
const styles = themed(() => StyleSheet.create({ page: { flexGrow: 1, backgroundColor: c.bg, padding: 22, paddingTop: 52 }, title: { color: c.text, fontSize: 28, fontWeight: "800", marginVertical: 18 }, subtitle: { color: c.sub, lineHeight: 20, marginBottom: 10 }, link: { color: c.accent, fontWeight: "700", marginVertical: 8 }, card: { backgroundColor: c.card, borderColor: c.cardLine, borderWidth: 1, borderRadius: 14, padding: 16, marginVertical: 7 }, cardTitle: { color: c.text, fontWeight: "800", fontSize: 16 }, error: { color: c.badText } }));
