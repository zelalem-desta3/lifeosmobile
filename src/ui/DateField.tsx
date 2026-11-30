import { useMemo, useState } from "react";
import { Modal, Pressable, Text, View } from "react-native";
import { c, radius } from "./theme";

const pad = (n: number) => String(n).padStart(2, "0");
const keyOf = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
export function DateField({ label, value, onChange, placeholder = "Choose a date" }: { label: string; value: string; onChange: (value: string) => void; placeholder?: string }) {
  const [open, setOpen] = useState(false);
  const [month, setMonth] = useState(() => { const d = value && /^\d{4}-\d{2}-\d{2}$/.test(value) ? new Date(`${value}T12:00:00`) : new Date(); return new Date(d.getFullYear(), d.getMonth(), 1); });
  const days = useMemo(() => { const start = new Date(month.getFullYear(), month.getMonth(), 1).getDay(); const count = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate(); return [...Array(start).fill(0), ...Array.from({ length: count }, (_, i) => i + 1)]; }, [month]);
  const changeMonth = (step: number) => setMonth((d) => new Date(d.getFullYear(), d.getMonth() + step, 1));
  return <View style={{ marginBottom: 14, gap: 6 }}>
    <Text style={{ color: c.sub, fontSize: 13, fontWeight: "700" }}>{label}</Text>
    <Pressable accessibilityRole="button" accessibilityLabel={`${label}: ${value || placeholder}`} onPress={() => setOpen(true)} style={{ backgroundColor: c.surface2, borderWidth: 1, borderColor: c.line, borderRadius: radius.md, padding: 13, minHeight: 46, justifyContent: "center" }}><Text style={{ color: value ? c.text : c.muted }}>{value || placeholder}</Text></Pressable>
    <Modal visible={open} transparent animationType="fade" onRequestClose={() => setOpen(false)}>
      <View style={{ flex: 1, backgroundColor: "#0009", justifyContent: "center", padding: 20 }}>
        <View style={{ backgroundColor: c.surface, borderColor: c.line, borderWidth: 1, borderRadius: 20, padding: 16, gap: 14 }}>
          <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between" }}>
            <Pressable onPress={() => changeMonth(-1)} accessibilityLabel="Previous month"><Text style={{ color: c.accent, fontSize: 24, padding: 8 }}>‹</Text></Pressable>
            <Text style={{ color: c.text, fontSize: 17, fontWeight: "800" }}>{month.toLocaleDateString(undefined, { month: "long", year: "numeric" })}</Text>
            <Pressable onPress={() => changeMonth(1)} accessibilityLabel="Next month"><Text style={{ color: c.accent, fontSize: 24, padding: 8 }}>›</Text></Pressable>
          </View>
          <View style={{ flexDirection: "row", justifyContent: "space-around" }}>{["S", "M", "T", "W", "T", "F", "S"].map((d, i) => <Text key={`${d}${i}`} style={{ width: "13%", textAlign: "center", color: c.muted, fontWeight: "700" }}>{d}</Text>)}</View>
          <View style={{ flexDirection: "row", flexWrap: "wrap" }}>{days.map((day, i) => { const date = day ? keyOf(new Date(month.getFullYear(), month.getMonth(), day)) : ""; const selected = date === value; return <Pressable key={`${month.toISOString()}-${i}`} disabled={!day} onPress={() => { onChange(date); setOpen(false); }} style={{ width: "14.28%", height: 42, alignItems: "center", justifyContent: "center", borderRadius: 21, backgroundColor: selected ? c.accent : "transparent" }}><Text style={{ color: selected ? c.onAccent : day ? c.text : "transparent", fontWeight: selected ? "900" : "500" }}>{day || " "}</Text></Pressable>; })}</View>
          <View style={{ flexDirection: "row", justifyContent: "space-between" }}><Pressable onPress={() => { onChange(""); setOpen(false); }}><Text style={{ color: c.muted, padding: 8 }}>Clear date</Text></Pressable><Pressable onPress={() => { onChange(keyOf(new Date())); setOpen(false); }}><Text style={{ color: c.accent, fontWeight: "700", padding: 8 }}>Today</Text></Pressable><Pressable onPress={() => setOpen(false)}><Text style={{ color: c.text, padding: 8 }}>Cancel</Text></Pressable></View>
        </View>
      </View>
    </Modal>
  </View>;
}
