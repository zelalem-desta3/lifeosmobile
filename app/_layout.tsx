import { Stack } from "expo-router";
import { GestureHandlerRootView } from "react-native-gesture-handler";
import { Fragment } from "react";
import { StatusBar } from "expo-status-bar";
import { AppProvider, useTheme } from "../src/state/AppProvider";
import { c } from "../src/ui/theme";
import { AppLockGate } from "../src/ui/AppLockGate";

export const unstable_settings = { initialRouteName: "(tabs)" };

function Shell() {
  const { resolved } = useTheme();
  return (
    <GestureHandlerRootView style={{ flex: 1, backgroundColor: c.bg }}>
      <AppLockGate>
        {/* key={resolved} re-mounts only the screens (not the app lock) so every screen re-reads the new palette. */}
        <Fragment key={resolved}>
        <StatusBar style={resolved === "light" ? "dark" : "light"} />
        <Stack screenOptions={{ headerStyle: { backgroundColor: c.surface }, headerTintColor: c.text, contentStyle: { backgroundColor: c.bg } }}>
          <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
          <Stack.Screen name="decisions" options={{ title: "Decision Lab" }} />
          <Stack.Screen name="command-center" options={{ title: "Command Center" }} />
          <Stack.Screen name="ai-strategist" options={{ title: "AI Strategy Studio" }} />
          <Stack.Screen name="finance" options={{ title: "Finance Intelligence" }} />
          <Stack.Screen name="second-brain" options={{ title: "Second Brain" }} />
          <Stack.Screen name="skills" options={{ title: "Skill Development" }} />
          <Stack.Screen name="projects" options={{ title: "Project Execution" }} />
          <Stack.Screen name="focus" options={{ title: "Time & Focus" }} />
          <Stack.Screen name="wellbeing" options={{ title: "Life Balance" }} />
          <Stack.Screen name="future-simulator" options={{ title: "Future Simulator" }} />
          <Stack.Screen name="vault" options={{ title: "Secure Vault" }} />
          <Stack.Screen name="analytics" options={{ title: "Outcome analytics" }} />
          <Stack.Screen name="insights" options={{ title: "Insights" }} />
          <Stack.Screen name="calendar" options={{ title: "Calendar" }} />
          <Stack.Screen name="account" options={{ title: "Cloud account" }} />
          <Stack.Screen name="server-planner" options={{ title: "Cloud planner" }} />
          <Stack.Screen name="cloud-coach" options={{ title: "Cloud AI coach" }} />
          <Stack.Screen name="server-questionnaire" options={{ title: "Server questionnaires" }} />
          <Stack.Screen name="library/index" options={{ title: "Book library" }} />
          <Stack.Screen name="library/[id]" options={{ title: "Book" }} />
        </Stack>
        </Fragment>
      </AppLockGate>
    </GestureHandlerRootView>
  );
}

export default function Root() {
  return <AppProvider><Shell /></AppProvider>;
}
