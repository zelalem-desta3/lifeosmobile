import { c, themed } from "../src/ui/theme";
import { useCallback, useEffect, useState } from "react";
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";
import { mobileApi } from "../src/api/client";
type Event = { _id: string; title: string; kind: string; startAt: string; endAt: string; timezone?: string; allDay?: boolean };
export default function CalendarScreen() {
  const [events, setEvents] = useState<Event[]>([]); const [busy, setBusy] = useState(false); const [error, setError] = useState("");
  const load = useCallback(async () => {
    setBusy(true); setError("");
    try { const from = new Date(); const to = new Date(Date.now() + 30 * 86400000); const data = await mobileApi.get<Event[]>(`/calendar?from=${encodeURIComponent(from.toISOString())}&to=${encodeURIComponent(to.toISOString())}`); setEvents(data ?? []); }
    catch (e) { setError(e instanceof Error ? e.message : "Could not load calendar."); }
    finally { setBusy(false); }
  }, []);
  useEffect(() => { void load(); }, [load]);
  return <ScrollView contentContainerStyle={s.container}><Text style={s.brand}>LIFEOS · CALENDAR</Text><Text style={s.title}>Protect time for what matters.</Text><View style={s.head}><Text style={s.heading}>Next 30 days</Text><Pressable onPress={load}><Text style={s.link}>Refresh</Text></Pressable></View>{error ? <Text style={s.error}>{error}</Text> : null}{busy && <ActivityIndicator color={c.accent} />}{events.map((event) => <View style={s.card} key={event._id}><Text style={s.cardTitle}>{event.title}</Text><Text style={s.meta}>{event.kind.replaceAll("_", " ")}</Text><Text style={s.meta}>{new Date(event.startAt).toLocaleString()} – {new Date(event.endAt).toLocaleTimeString()}</Text>{event.timezone ? <Text style={s.meta}>{event.timezone}</Text> : null}</View>)}{!busy && events.length === 0 && <Text style={s.empty}>No calendar events in the next 30 days. Your schedule remains yours to shape.</Text>}<Text style={s.note}>This mobile view displays calendar commitments. Full calendar editing and advanced schedule proposal review remain available in the web workspace.</Text></ScrollView>;
}
const s = themed(() => StyleSheet.create({ container: { flexGrow: 1, padding: 22, paddingTop: 58, gap: 14, backgroundColor: c.bg }, brand: { color: c.accent, fontWeight: "900", letterSpacing: 2 }, title: { color: c.text, fontSize: 30, fontWeight: "800", marginBottom: 12 }, heading: { color: c.text, fontSize: 17, fontWeight: "800" }, head: { flexDirection: "row", alignItems: "center", justifyContent: "space-between" }, link: { color: c.accent, fontWeight: "700" }, card: { backgroundColor: c.card, borderColor: c.cardLine, borderWidth: 1, borderRadius: 14, padding: 15, gap: 6 }, cardTitle: { color: c.text, fontSize: 15, fontWeight: "800" }, meta: { color: c.sub, fontSize: 11 }, empty: { color: c.sub, padding: 14, backgroundColor: c.card, borderRadius: 12 }, note: { color: c.muted, fontSize: 11, lineHeight: 17, marginTop: 12 }, error: { color: c.badText, backgroundColor: c.badBg, padding: 12, borderRadius: 8 } }));
