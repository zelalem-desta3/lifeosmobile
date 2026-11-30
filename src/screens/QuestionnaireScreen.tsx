import { c, themed } from "../ui/theme";

import { useEffect, useState } from "react";
import { View, Text, TextInput, Button, StyleSheet, ScrollView, Alert } from "react-native";
import * as DocumentPicker from "expo-document-picker";
import { mobileApi } from "../api/client";
import { friendlyAiError } from "../lib/ai-consent";
import { uploadFileMobile } from "../api/upload";

interface QState {
  session: { id: string };
  visibleQuestions: Array<{ id: string; type: string; label: string; required: boolean;
    options?: Array<{ value: string; label: string }>;
    children?: Array<{ id: string; type: string; label: string; required: boolean; options?: Array<{ value: string; label: string }> }>;
    validation?: { allowedMimeTypes?: string[]; maxFileSizeBytes?: number; minItems?: number; maxItems?: number } }>;
  nextQuestionId?: string;
  isComplete: boolean;
}

export function QuestionnaireScreen({ templateId, goalId, onComplete }: {
  templateId: string;
  goalId?: string;
  onComplete?: (sessionId: string) => void;
}) {
  const [sessionId, setSessionId] = useState<string | null>(null);
  const [state, setState] = useState<QState | null>(null);
  const [value, setValue] = useState<any>("");
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    (async () => {
      const s = await mobileApi.post<{ id: string }>("/questionnaires/sessions", { templateId, goalId });
      setSessionId(s.id);
    })().catch((e) => setError(e.message));
  }, [templateId, goalId]);

  useEffect(() => { if (sessionId) refresh(); }, [sessionId]);

  async function refresh() {
    const s = await mobileApi.get<QState>(`/questionnaires/sessions/${sessionId}`);
    setState(s);
    setValue("");
  }

  async function submit(v: any) {
    if (!sessionId) return;
    try {
      await mobileApi.post(`/questionnaires/sessions/${sessionId}/answers`, { questionId: current!.id, value: v });
      await refresh();
    } catch (e: any) { setError(e.message); }
  }

  async function pickFile(q: NonNullable<QState["visibleQuestions"][number]>) {
    const res = await DocumentPicker.getDocumentAsync({ type: q.validation?.allowedMimeTypes ?? "*/*" });
    if (res.canceled || !res.assets[0]) return;
    const file = res.assets[0];
    try {
      const att = await uploadFileMobile(
        file.uri, file.name, file.mimeType ?? "application/octet-stream", "questionnaire-response",
      );
      setValue({ key: att.key, filename: att.filename, contentType: att.contentType, sizeBytes: att.sizeBytes });
    } catch (e: any) { Alert.alert("Upload failed", e.message); }
  }

  if (error) return <View style={s.container}><Text style={[s.t, { color: c.bad }]}>{error}</Text></View>;
  if (!state) return <View style={s.container}><Text style={s.t}>Loading…</Text></View>;

  if (state.isComplete) {
    return (
      <View style={s.container}>
        <Text style={s.h1}>All questions answered</Text>
        <Button title="Finalize" onPress={async () => {
          await mobileApi.post(`/questionnaires/sessions/${sessionId}/complete`);
          onComplete?.(sessionId!);
        }} />
      </View>
    );
  }

  const current = state.visibleQuestions.find((q) => q.id === state.nextQuestionId);
  if (!current) return <View style={s.container}><Text style={s.t}>No more questions.</Text></View>;

  return (
    <ScrollView contentContainerStyle={s.container}>
      <Text style={s.progress}>
        Question {state.visibleQuestions.indexOf(current) + 1} / {state.visibleQuestions.length}
      </Text>
      <Text style={s.h1}>{current.label}</Text>

      {(current.type === "text" || current.type === "textarea" || current.type === "email" || current.type === "url" || current.type === "currency" || current.type === "rating" || current.type === "slider") && (
        <TextInput placeholderTextColor={c.muted}
          style={[s.input, current.type === "textarea" && { height: 100 }]}
          multiline={current.type === "textarea"}
          keyboardType={current.type === "currency" || current.type === "rating" || current.type === "slider" ? "numeric" : "default"}
          value={String(value ?? "")}
          onChangeText={(v) => setValue(["currency", "rating", "slider"].includes(current.type) && v !== "" ? Number(v) : v)}
        />
      )}

      {current.type === "repeatable_group" && (
        <View style={{ gap: 10 }}>
          {(Array.isArray(value) ? value : []).map((row: Record<string, unknown>, rowIndex: number) => (
            <View key={rowIndex} style={{ borderWidth: 1, borderColor: c.line, borderRadius: 8, padding: 10, gap: 8 }}>
              <Text style={[s.t, { fontWeight: "600" }]}>Entry {rowIndex + 1}</Text>
              {current.children?.map(child => <View key={child.id}>
                <Text style={s.t}>{child.label}{child.required ? " *" : ""}</Text>
                <TextInput placeholderTextColor={c.muted} style={s.input} value={String(row[child.id] ?? "")} onChangeText={v => setValue((prev: any[]) => { const rows = [...(Array.isArray(prev) ? prev : [])]; rows[rowIndex] = { ...(rows[rowIndex] ?? {}), [child.id]: child.type === "number" && v !== "" ? Number(v) : v }; return rows; })} />
              </View>)}
              <Button title="Remove entry" color={c.bad} onPress={() => setValue((prev: any[]) => (Array.isArray(prev) ? prev : []).filter((_, i) => i !== rowIndex))} />
            </View>
          ))}
          <Button title="Add entry" disabled={(Array.isArray(value) ? value.length : 0) >= (current.validation?.maxItems ?? 20)} onPress={() => setValue((prev: any[]) => [...(Array.isArray(prev) ? prev : []), {}])} />
        </View>
      )}

      {current.type === "number" && (
        <TextInput placeholderTextColor={c.muted} style={s.input} keyboardType="numeric"
                   value={String(value)} onChangeText={(t) => setValue(t === "" ? "" : Number(t))} />
      )}

      {(current.type === "date" || current.type === "time" || current.type === "datetime") && (
        <TextInput placeholderTextColor={c.muted} style={s.input} placeholder={current.type === "date" ? "YYYY-MM-DD" : current.type === "time" ? "HH:mm" : "YYYY-MM-DDTHH:mm"} value={String(value ?? "")} onChangeText={setValue} />
      )}

      {(current.type === "radio" || current.type === "single_select" || current.type === "dropdown" || current.type === "searchable_dropdown") && (
        <View>
          {current.options?.map((o) => (
            <Button key={o.value} title={`${value === o.value ? "◉" : "○"} ${o.label}`} onPress={() => setValue(o.value)} />
          ))}
        </View>
      )}

      {(current.type === "checkbox" || current.type === "multi_select") && (
        <View>
          {current.options?.map((o) => {
            const arr: string[] = Array.isArray(value) ? value : [];
            const on = arr.includes(o.value);
            return <Button key={o.value} title={`${on ? "☑" : "☐"} ${o.label}`}
                           onPress={() => setValue(on ? arr.filter((x) => x !== o.value) : [...arr, o.value])} />;
          })}
        </View>
      )}

      {(current.type === "file" || current.type === "file_reference") && (
        <View>
          <Button title={value?.filename ? `Selected: ${value.filename}` : "Choose file"} onPress={() => pickFile(current)} />
        </View>
      )}

      <Button title="Continue" onPress={() => submit(value)} />
      <Button title="Suggest follow-up questions (save as draft)" onPress={async () => {
        try {
          const draft = await mobileApi.post<{ version: number; questionCount: number }>(`/questionnaires/sessions/${sessionId}/ai-followups`);
          Alert.alert("Draft created", `${draft.questionCount} questions saved in draft version ${draft.version}. Review and publish them in Questionnaire Studio before use.`);
        } catch (e: any) { Alert.alert("Could not generate follow-ups", friendlyAiError(e)); }
      }} />
    </ScrollView>
  );
}

const s = themed(() => StyleSheet.create({
  container: { padding: 24, gap: 12, backgroundColor: c.bg },
  t: { color: c.text },
  h1: { fontSize: 20, fontWeight: "600", color: c.text },
  progress: { fontSize: 12, color: c.muted },
  input: { borderWidth: 1, borderColor: c.line, borderRadius: 8, padding: 10, color: c.text, backgroundColor: c.surface },
}));
