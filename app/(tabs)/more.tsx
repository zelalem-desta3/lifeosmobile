import { Pressable, View } from "react-native";
import { router, type Href } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { Body, Card, Eyebrow, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";

type Item = { href: Href; title: string; detail: string; icon: keyof typeof Ionicons.glyphMap };
const GROUPS: Array<{ title: string; items: Item[] }> = [
  { title: "LIFEOS Intelligence", items: [
    { href: "/command-center", title: "Command Center", detail: "Your whole-life overview and priorities", icon: "grid-outline" },
    { href: "/ai-strategist", title: "AI Strategy Studio", detail: "Turn ambitions into executable plans", icon: "sparkles-outline" },
    { href: "/projects", title: "Project Execution", detail: "Milestones, blockers and delivery", icon: "layers-outline" },
    { href: "/finance", title: "Finance Intelligence", detail: "Income, expenses and cash flow", icon: "wallet-outline" },
    { href: "/second-brain", title: "Second Brain", detail: "Capture and apply useful knowledge", icon: "library-outline" },
    { href: "/skills", title: "Skill Development", detail: "Practice, evidence and proficiency", icon: "school-outline" },
    { href: "/focus", title: "Time and Focus", detail: "Timed focus sessions and history", icon: "timer-outline" },
    { href: "/wellbeing", title: "Life Balance", detail: "Energy, stress and recovery check-ins", icon: "leaf-outline" },
    { href: "/future-simulator", title: "Future Simulator", detail: "Explore long-term scenarios", icon: "telescope-outline" },
    { href: "/vault", title: "Secure Vault", detail: "Device-protected passwords and keys", icon: "shield-checkmark-outline" },
  ] },
  { title: "Plan and organise", items: [
    { href: "/calendar", title: "Calendar", detail: "Your upcoming commitments", icon: "calendar-outline" },
    { href: "/server-planner", title: "Task planner", detail: "Create and update server tasks", icon: "checkbox-outline" },
    { href: "/habits", title: "Habits", detail: "Build routines and track consistency", icon: "repeat-outline" },
    { href: "/decisions", title: "Decision Lab", detail: "Compare options and record choices", icon: "git-compare-outline" },
  ] },
  { title: "Learn and improve", items: [
    { href: "/insights", title: "Insights", detail: "Charts, forecasts and weekly review", icon: "trending-up-outline" },
    { href: "/analytics", title: "Outcome analytics", detail: "Review measured progress", icon: "stats-chart-outline" },
    { href: "/questionnaires", title: "Guided questionnaires", detail: "Work through structured templates", icon: "list-outline" },
    { href: "/server-questionnaire", title: "Published questionnaires", detail: "Use server-published forms", icon: "document-text-outline" },
    { href: "/library", title: "Book library", detail: "The Inner Edge, 48 Laws, Atomic Habits, Rich Dad and more", icon: "library-outline" },
    { href: "/wisdom", title: "Wisdom library", detail: "Mental models and decision tools", icon: "book-outline" },
  ] },
  { title: "Your LIFEOS spaces", items: [
    { href: "/workspace", title: "Workspaces", detail: "Explore your life-area trackers", icon: "apps-outline" },
    { href: "/cloud-coach", title: "Cloud AI Coach", detail: "Saved conversations across devices", icon: "chatbubbles-outline" },
    { href: "/account", title: "Account and sync", detail: "Sign in to your LIFEOS account", icon: "cloud-outline" },
  ] },
  { title: "App preferences", items: [
    { href: "/settings", title: "Settings and backup", detail: "AI, server address, and data export", icon: "options-outline" },
  ] },
];
function Tile({ item }: { item: Item }) {
  return <Pressable accessibilityRole="button" accessibilityLabel={`${item.title}. ${item.detail}`} onPress={() => router.push(item.href)} style={({ pressed }) => ({ width: "48.5%", minHeight: 116, backgroundColor: c.surface, borderColor: c.line, borderWidth: 1, borderRadius: 17, padding: 13, gap: 9, opacity: pressed ? 0.78 : 1, transform: [{ scale: pressed ? 0.985 : 1 }] })}>
    <View style={{ width: 34, height: 34, borderRadius: 11, backgroundColor: c.surface2, alignItems: "center", justifyContent: "center" }}><Ionicons name={item.icon} size={19} color={c.accent} /></View>
    <View style={{ gap: 3 }}><Body style={{ color: c.text, fontWeight: "800", fontSize: 14 }}>{item.title}</Body><Body muted style={{ fontSize: 11, lineHeight: 15 }}>{item.detail}</Body></View>
  </Pressable>;
}
export default function More() {
  return <Screen>
    <Eyebrow>YOUR LIFEOS</Eyebrow>
    <Title sub="Everything you need, grouped by what you are here to do.">More</Title>
    <Card tone="accent" style={{ padding: 16 }}><Row style={{ alignItems: "center" }}><View style={{ flex: 1, gap: 4 }}><Body style={{ color: c.text, fontWeight: "800", fontSize: 16 }}>Make room for what matters.</Body><Body style={{ color: c.sub, fontSize: 12 }}>Your tools, plans and account settings in one place.</Body></View><Ionicons name="compass-outline" size={30} color={c.accent} /></Row></Card>
    {GROUPS.map((group) => <View key={group.title} style={{ marginBottom: 14 }}><Eyebrow>{group.title}</Eyebrow><View style={{ flexDirection: "row", flexWrap: "wrap", justifyContent: "space-between", gap: 9, marginTop: 7 }}>{group.items.map((item) => <Tile key={item.title} item={item} />)}</View></View>)}
    <Card tone="accent"><Body style={{ color: c.text, fontWeight: "800" }}>Your personal operating system</Body><Body muted style={{ fontSize: 12, marginTop: 5 }}>New mobile workspaces save locally and are designed to work independently. Secure Vault uses device-protected storage; its credentials are intentionally excluded from ordinary app data exports.</Body></Card>
  </Screen>;
}
