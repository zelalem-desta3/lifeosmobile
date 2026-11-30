import { Tabs } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { c } from "../../src/ui/theme";

const icon = (name: keyof typeof Ionicons.glyphMap) => ({ color, size }: { color: string; size: number }) => <Ionicons name={name} color={color} size={size} />;

export default function TabsLayout() {
  return (
    <Tabs screenOptions={{ headerShown: false, tabBarStyle: { backgroundColor: c.surface, borderTopColor: c.line }, tabBarActiveTintColor: c.accent, tabBarInactiveTintColor: c.muted }}>
      <Tabs.Screen name="index" options={{ title: "Today", tabBarIcon: icon("sunny-outline") }} />
      <Tabs.Screen name="goals" options={{ title: "Goals", tabBarIcon: icon("flag-outline") }} />
      <Tabs.Screen name="planner" options={{ title: "Planner", tabBarIcon: icon("checkbox-outline") }} />
      <Tabs.Screen name="coach" options={{ title: "Coach", tabBarIcon: icon("chatbubbles-outline") }} />
      <Tabs.Screen name="more" options={{ title: "More", tabBarIcon: icon("grid-outline") }} />
    </Tabs>
  );
}
