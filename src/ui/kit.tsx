import { ReactNode, useState } from "react";
import { ActivityIndicator, Pressable, ScrollView, Share, StyleSheet, Text, TextInput, TextInputProps, View, ViewStyle } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { c, font, radius, themed } from "./theme";

export function Screen({ children, scroll = true, pad = true }: { children: ReactNode; scroll?: boolean; pad?: boolean }) {
  const inner = scroll
    ? <ScrollView contentContainerStyle={[{ paddingBottom: 40 }, pad && { padding: 16 }]} keyboardShouldPersistTaps="handled">{children}</ScrollView>
    : <View style={[{ flex: 1 }, pad && { padding: 16 }]}>{children}</View>;
  return <SafeAreaView style={{ flex: 1, backgroundColor: c.bg }} edges={["top", "left", "right"]}>{inner}</SafeAreaView>;
}
export const Title = ({ children, sub }: { children: ReactNode; sub?: string }) => <View style={{ marginBottom: 14 }}><Text accessibilityRole="header" style={s.title}>{children}</Text>{sub ? <Text style={s.sub}>{sub}</Text> : null}</View>;
export const Eyebrow = ({ children }: { children: ReactNode }) => <Text style={s.eyebrow}>{String(children).toUpperCase()}</Text>;
export const Body = ({ children, muted, style }: { children: ReactNode; muted?: boolean; style?: object }) => <Text selectable style={[s.body, muted && { color: c.muted }, style]}>{children}</Text>;
export function CopyableText({ text, style }: { text: string; style?: object }) {
  return <View style={{ gap: 8 }}>
    <Text selectable style={[s.body, { color: c.text }, style]}>{text}</Text>
    <Pressable accessibilityRole="button" accessibilityLabel="Copy or share text" onPress={async () => { await Share.share({ message: text }); }} style={{ alignSelf: "flex-start", borderWidth: 1, borderColor: c.line, borderRadius: radius.pill, paddingVertical: 6, paddingHorizontal: 12 }}>
      <Text style={{ color: c.accent, fontWeight: "700", fontSize: font.xs }}>Copy or share</Text>
    </Pressable>
  </View>;
}
export const Card = ({ children, style, tone }: { children: ReactNode; style?: ViewStyle; tone?: "accent" | "warn" }) => <View style={[s.card, tone === "accent" && { borderColor: c.accentDim, backgroundColor: c.accentSoft }, tone === "warn" && { borderColor: c.warnLine }, style]}>{children}</View>;

export function Btn({ label, onPress, kind = "primary", disabled, busy, small }: { label: string; onPress: () => void; kind?: "primary" | "secondary" | "quiet" | "danger"; disabled?: boolean; busy?: boolean; small?: boolean }) {
  const bg = kind === "primary" ? c.accent : kind === "danger" ? c.badBg : kind === "secondary" ? c.surface2 : "transparent";
  const fg = kind === "primary" ? c.onAccent : kind === "danger" ? c.bad : c.text;
  return <Pressable accessibilityRole="button" accessibilityLabel={label} accessibilityState={{ disabled: !!disabled || !!busy }} disabled={disabled || busy} onPress={onPress}
    style={({ pressed }) => [s.btn, small && { paddingVertical: 8, paddingHorizontal: 12 }, { backgroundColor: bg, borderColor: kind === "quiet" ? "transparent" : kind === "primary" ? c.accent : c.line, opacity: disabled || busy ? 0.42 : pressed ? 0.78 : 1, transform: [{ scale: pressed && !disabled && !busy ? 0.99 : 1 }] }]}>
    {busy ? <ActivityIndicator color={fg} /> : <Text style={{ color: fg, fontWeight: "700", fontSize: small ? font.sm : font.md }}>{label}</Text>}
  </Pressable>;
}
export const Chip = ({ label, on, onPress }: { label: string; on?: boolean; onPress?: () => void }) =>
  <Pressable accessibilityRole="button" accessibilityLabel={label} accessibilityState={{ selected: !!on, disabled: !onPress }} disabled={!onPress} onPress={onPress} style={({ pressed }) => [s.chip, on && { backgroundColor: c.accentSoft, borderColor: c.accent }, !onPress && { opacity: 0.65 }, pressed && { opacity: 0.78 }]}><Text style={{ color: on ? c.accent : c.sub, fontWeight: "600", fontSize: font.sm }}>{label}</Text></Pressable>;
export const Pill = ({ label, tone }: { label: string; tone?: "ok" | "warn" | "bad" | "info" }) => {
  const col = tone === "ok" ? c.accent : tone === "warn" ? c.warn : tone === "bad" ? c.bad : tone === "info" ? c.info : c.muted;
  return <View style={[s.pill, { borderColor: col }]}><Text style={{ color: col, fontSize: font.xs, fontWeight: "700" }}>{label}</Text></View>;
};
export const Row = ({ children, gap = 8, wrap, style }: { children: ReactNode; gap?: number; wrap?: boolean; style?: ViewStyle }) => <View style={[{ flexDirection: "row", alignItems: "center", gap, flexWrap: wrap ? "wrap" : "nowrap" }, style]}>{children}</View>;
export const Empty = ({ title, hint }: { title: string; hint?: string }) => <View style={{ padding: 24, alignItems: "center" }}><Text style={{ color: c.sub, fontWeight: "700", fontSize: font.md }}>{title}</Text>{hint ? <Text style={{ color: c.muted, textAlign: "center", marginTop: 4 }}>{hint}</Text> : null}</View>;
export function Bar({ value }: { value: number }) { return <View style={s.track} accessibilityRole="progressbar" accessibilityValue={{ min: 0, max: 100, now: Math.round(value) }}><View style={[s.fill, { width: `${Math.max(0, Math.min(100, value))}%` }]} /></View>; }

export function Field({ label, hint, error, editable = true, ...props }: TextInputProps & { label: string; hint?: string; error?: string | null }) {
  const [focused, setFocused] = useState(false);
  const hasError = Boolean(error);
  const { onFocus, onBlur, style, ...inputProps } = props;
  return <View style={{ marginBottom: 14 }}>
    <Text style={s.label}>{label}</Text>
    <TextInput
      placeholderTextColor={c.muted}
      accessibilityLabel={label}
      accessibilityHint={error || hint}
      accessibilityState={{ disabled: !editable }}
      editable={editable}
      {...inputProps}
      onFocus={(event) => { setFocused(true); onFocus?.(event); }}
      onBlur={(event) => { setFocused(false); onBlur?.(event); }}
      style={[
        s.input,
        props.multiline && { minHeight: 96, textAlignVertical: "top", paddingTop: 12 },
        focused && !hasError && { borderColor: c.accent, backgroundColor: c.focusBg },
        hasError && { borderColor: c.bad, backgroundColor: c.badBg },
        !editable && { opacity: 0.55 },
        style,
      ]}
    />
    {hasError ? <Text accessibilityRole="alert" style={[s.hint, { color: c.bad }]}>{error}</Text> : hint ? <Text style={s.hint}>{hint}</Text> : null}
  </View>;
}
const s = themed(() => StyleSheet.create({
  title: { color: c.text, fontSize: font.xxl, fontWeight: "800", letterSpacing: -0.4 }, sub: { color: c.muted, fontSize: font.md, marginTop: 4, lineHeight: 21 },
  eyebrow: { color: c.accent, fontSize: font.xs, fontWeight: "800", letterSpacing: 1.6, marginBottom: 4 }, body: { color: c.sub, fontSize: font.md, lineHeight: 22 },
  card: { backgroundColor: c.surface, borderRadius: radius.lg, borderWidth: 1, borderColor: c.line, padding: 14, marginBottom: 12 },
  btn: { borderRadius: radius.md, borderWidth: 1, paddingVertical: 12, paddingHorizontal: 16, alignItems: "center", justifyContent: "center", minHeight: 44 },
  chip: { borderRadius: radius.pill, borderWidth: 1, borderColor: c.line, paddingVertical: 8, paddingHorizontal: 13, backgroundColor: c.surface, minHeight: 38, justifyContent: "center" },
  pill: { borderWidth: 1, borderRadius: radius.pill, paddingVertical: 2, paddingHorizontal: 9 },
  track: { height: 8, borderRadius: 8, backgroundColor: c.surface2, overflow: "hidden" }, fill: { height: 8, borderRadius: 8, backgroundColor: c.accent },
  label: { color: c.sub, fontSize: font.sm, fontWeight: "700", marginBottom: 6 }, hint: { color: c.muted, fontSize: font.xs, marginTop: 4 },
  input: { backgroundColor: c.surface2, borderWidth: 1, borderColor: c.line, borderRadius: radius.md, color: c.text, paddingHorizontal: 12, paddingVertical: 11, fontSize: font.md },
}));
