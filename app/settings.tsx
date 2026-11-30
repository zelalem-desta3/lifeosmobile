import { useEffect, useState } from "react";
import { Alert } from "react-native";
import { Stack } from "expo-router";
import * as FileSystem from "expo-file-system";
import * as Sharing from "expo-sharing";
import * as DocumentPicker from "expo-document-picker";
import { Body, Btn, Card, Chip, Eyebrow, Field, Pill, Row, Screen, Title } from "../src/ui/kit";
import { keyStore, useApp, useTheme } from "../src/state/AppProvider";
import { cleanKey, isPlausibleKey, maskKey } from "../src/lib/api-key";
import { askGemini, DEFAULT_MODEL, GEMINI_MODELS, isGeminiModel } from "../src/ai/gemini";
import { configureApiBaseUrl, getApiBaseUrl } from "../src/api/client";

type Row2 = { collection: string; id: string; createdAt: number; updatedAt: number; data: unknown };

import { testServerConnection } from "../src/api/client";
import { isLockEnabled, setLockEnabled } from "../src/lib/app-lock";

export default function Settings() {
  const { store } = useApp();
  const [key, setKey] = useState(""); const [saved, setSaved] = useState(false); const [stored, setStored] = useState<string | null>(null); const [changing, setChanging] = useState(false);
  const { mode, setMode } = useTheme(); const [model, setModel] = useState(DEFAULT_MODEL);
  const [msg, setMsg] = useState<string | null>(null); const [apiUrl, setApiUrl] = useState(""); const [pending, setPending] = useState(0); const [busy, setBusy] = useState(false);
  const [lock, setLock] = useState(false);
  async function toggleLock() { const r = await setLockEnabled(!lock); if (r.ok) setLock(!lock); else setMsg(r.reason ?? "Could not change app lock."); }
  useEffect(() => { void isLockEnabled().then(setLock); void keyStore.get().then((k) => { setSaved(!!k); setStored(k); }); void store.getMeta("gemini.model").then((m) => m && setModel(isGeminiModel(m) ? m : DEFAULT_MODEL)); void store.pendingCount().then(setPending); void getApiBaseUrl().then(setApiUrl); }, [store]);

  async function saveKey() {
    const k = cleanKey(key);
    if (!isPlausibleKey(k)) { setMsg("That does not look like a Gemini API key. Copy it again from aistudio.google.com."); return; }
    try { await keyStore.set(k); setStored(k); setKey(""); setSaved(true); setChanging(false); setMsg("Key saved. You will not be asked for it again."); }
    catch (e) { setMsg(e instanceof Error ? e.message : "Could not save the key."); }
  }
  function removeKey() {
    Alert.alert("Remove the saved key?", "The AI coach and advisors stop working until you add a key again.", [{ text: "Cancel", style: "cancel" }, { text: "Remove", style: "destructive", onPress: async () => { await keyStore.clear(); setSaved(false); setStored(null); setChanging(false); setMsg("Key removed."); } }]);
  }
  async function test() {
    setBusy(true); const k = await keyStore.get();
    const r = await askGemini({ apiKey: k ?? undefined, model, system: "Reply with the single word: ok", prompt: "ping", timeoutMs: 15000 });
    setBusy(false); setMsg(r.ok ? "Gemini answered. The key works." : r.message);
  }
  async function backup() {
    try {
      const rows = await store.exportAll();
      const file = `${FileSystem.cacheDirectory}lifeos-backup-${new Date().toISOString().slice(0, 10)}.json`;
      await FileSystem.writeAsStringAsync(file, JSON.stringify({ app: "lifeos", version: 1, exportedAt: new Date().toISOString(), rows }));
      if (await Sharing.isAvailableAsync()) await Sharing.shareAsync(file, { mimeType: "application/json", dialogTitle: "Save LIFEOS backup" }); else setMsg(`Backup written to ${file}`);
    } catch { setMsg("Backup failed. Check free storage and try again."); }
  }
  async function restore() {
    try {
      const pick = await DocumentPicker.getDocumentAsync({ type: "application/json", copyToCacheDirectory: true });
      if (pick.canceled || !pick.assets[0]) return;
      const parsed = JSON.parse(await FileSystem.readAsStringAsync(pick.assets[0].uri)) as { app?: string; rows?: Row2[] };
      if (parsed.app !== "lifeos" || !Array.isArray(parsed.rows)) return setMsg("That file is not a LIFEOS backup.");
      const rows = parsed.rows;
      Alert.alert("Restore backup?", `${rows.length} records will be merged into this phone. Newer records on the phone are kept.`, [{ text: "Cancel", style: "cancel" }, { text: "Restore", onPress: async () => { const n = await store.importAll(rows); setMsg(`Restored ${n} records.`); setPending(await store.pendingCount()); } }]);
    } catch { setMsg("Could not read that file."); }
  }
  return (
    <Screen>
      <Stack.Screen options={{ title: "Settings" }} />
      <Title sub="Manage your AI model, local data and backup.">Settings & backup</Title>
      <Card>
        <Eyebrow>App lock</Eyebrow>
        <Body muted>Ask for your fingerprint, face or screen lock when LIFEOS opens or returns after 30 seconds away.</Body>
        <Btn label={lock ? "Turn app lock off" : "Turn app lock on"} kind="secondary" onPress={() => void toggleLock()} />
      </Card>
      <Card>
        <Eyebrow>Appearance</Eyebrow>
        <Body muted style={{ marginBottom: 10 }}>Choose White, Dark, Classic green, or follow your phone. The choice is saved on this device.</Body>
        <Row wrap>{(["system", "light", "dark", "classic"] as const).map((m) => <Chip key={m} label={m === "system" ? "Follow phone" : m === "light" ? "White" : m === "dark" ? "Dark" : "Classic green"} on={mode === m} onPress={() => setMode(m)} />)}</Row>
      </Card>
      <Card>
        <Eyebrow>Gemini</Eyebrow>
        <Row style={{ marginBottom: 8 }}><Pill label={saved ? "key saved" : "no key"} tone={saved ? "ok" : "warn"} /></Row>
        {saved && !changing ? <>
          <Field label="API key" value={stored ? maskKey(stored) : ""} editable={false} hint="Saved in your phone’s protected credential storage until you change or remove it." />
          <Row wrap style={{ marginBottom: 10 }}><Btn small kind="secondary" label="Change key" onPress={() => { setChanging(true); setKey(""); setMsg(null); }} /><Btn small kind="danger" label="Remove" onPress={removeKey} /></Row>
        </> : <>
          <Field label={saved ? "New API key" : "API key"} value={key} onChangeText={setKey} secureTextEntry autoCapitalize="none" autoCorrect={false} placeholder="Paste your Gemini API key" hint="Get a key at aistudio.google.com. It is saved in the phone’s protected credential storage and sent directly to Google when you use Gemini." />
          <Row wrap style={{ marginBottom: 10 }}><Btn small label="Save key" onPress={() => void saveKey()} disabled={!key.trim()} />{saved ? <Btn small kind="quiet" label="Cancel" onPress={() => { setChanging(false); setKey(""); }} /> : null}</Row>
        </>}
        <Body muted style={{ marginBottom: 6 }}>Model</Body>
        <Row wrap style={{ marginBottom: 10 }}>{GEMINI_MODELS.map((m) => <Chip key={m} label={m.replace("gemini-", "")} on={model === m} onPress={() => { setModel(m); void store.setMeta("gemini.model", m); }} />)}</Row>
        <Btn small kind="secondary" label="Test saved key" busy={busy} disabled={!saved} onPress={() => void test()} />
      </Card>
      <Card>
        <Eyebrow>Server connection</Eyebrow>
        <Body muted>App build: LIFEOS Mobile RC10 (Personal Operating System workspaces; Secure Vault; protected API keys)</Body>
        <Field label="LIFEOS API base URL" value={apiUrl} onChangeText={setApiUrl} autoCapitalize="none" autoCorrect={false} keyboardType="url" placeholder="http://192.168.1.20:4100/api/v1" hint="This is the LIFEOS application server address, not the MongoDB connection string." />
        <Btn small label="Save server address" onPress={async () => { try { await configureApiBaseUrl(apiUrl); setMsg("Server address saved. Sign in again if you changed environments."); } catch (e) { setMsg(e instanceof Error ? e.message : "Could not save the server address."); } }} disabled={!apiUrl.trim()} />
        <Btn small kind="secondary" label="Test connection" busy={busy} onPress={async () => { setBusy(true); setMsg("Testing..."); const r = await testServerConnection(apiUrl.trim() || undefined); setMsg(r.message); setBusy(false); }} />
        <Body muted style={{ marginTop: 8 }}>MongoDB credentials must remain on the server. Putting a MongoDB URI in the mobile app would expose database access to anyone who extracts the app. Configure MONGODB_URI in the server's protected deployment settings instead.</Body>
      </Card>
      <Card>
        <Eyebrow>Backup</Eyebrow>
        <Body muted style={{ marginBottom: 10 }}>Export everything to a JSON file you can keep in Drive or send to yourself. Restore merges it back.</Body>
        <Row wrap><Btn small label="Export backup" onPress={() => void backup()} /><Btn small kind="secondary" label="Restore from file" onPress={() => void restore()} /></Row>
      </Card>
      <Card>
        <Eyebrow>Account sync</Eyebrow>
        <Row style={{ marginBottom: 8 }}><Pill label={`${pending} changes waiting`} /></Row>
        <Body muted>Cloud features use the same LIFEOS account as the web app. Offline changes are queued only for supported operations. Local-only records are not yet automatically mirrored to the server. Use Backup to protect the complete on-device database.</Body>
      </Card>
      {msg ? <Body style={{ marginTop: 4 }}>{msg}</Body> : null}
    </Screen>
  );
}
