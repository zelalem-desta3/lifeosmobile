import { useState } from "react";
import { Alert, Text, View } from "react-native";
import { Stack } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { useApp, useCollection } from "../src/state/AppProvider";
import { Body, Btn, Card, Chip, Empty, Eyebrow, Field, Pill, Row, Screen, Title } from "../src/ui/kit";
import { c } from "../src/ui/theme";
import { newId, type Doc } from "../src/db/store";
import { authenticateVault, deleteVaultSecret, readVaultSecret, vaultDeviceReady, writeVaultSecret } from "../src/features/vault";
import { validateVaultSecret, type VaultSecret } from "../src/features/vault-rules";

const TYPES = ["Password", "API key", "SSH key", "Recovery code", "Wi-Fi", "Other"] as const;
type SecretView = VaultSecret & { id: string };

export default function Vault() {
  const { store } = useApp();
  const { items, loading } = useCollection<Doc>("vault_entries");
  const [title, setTitle] = useState(""); const [type, setType] = useState<string>(TYPES[0]);
  const [account, setAccount] = useState(""); const [username, setUsername] = useState(""); const [secret, setSecret] = useState(""); const [note, setNote] = useState("");
  const [formOpen, setFormOpen] = useState(false); const [saving, setSaving] = useState(false); const [error, setError] = useState("");
  const [revealed, setRevealed] = useState<Record<string, SecretView | null>>({}); const [busyId, setBusyId] = useState("");
  function reset() { setTitle(""); setType(TYPES[0]); setAccount(""); setUsername(""); setSecret(""); setNote(""); setError(""); setFormOpen(false); }
  async function save() {
    if (title.trim().length < 2) { setError("Give this entry a recognizable title."); return; }
    const value: VaultSecret = { account: account.trim(), username: username.trim(), secret, note: note.trim() };
    const issue = validateVaultSecret(value); if (issue) { setError(issue); return; }
    setSaving(true); setError("");
    try {
      if (!(await vaultDeviceReady())) throw new Error("Set up a fingerprint, face unlock or device authentication in your phone settings before using Secure Vault.");
      if (!(await authenticateVault())) throw new Error("Authentication was cancelled. Nothing was saved.");
      const id = newId();
      await writeVaultSecret(id, value);
      try { await store.put("vault_entries", { id, title: title.trim(), type, version: 1 }); }
      catch (e) { await deleteVaultSecret(id).catch(() => undefined); throw e; }
      reset();
    } catch (e) { setError(e instanceof Error ? e.message : "The secure entry could not be saved."); }
    finally { setSaving(false); }
  }
  async function reveal(item: Doc) {
    setBusyId(item.id);
    try {
      const value = await readVaultSecret(item.id);
      if (!value) throw new Error("Secret not found. This entry may have been removed from secure storage.");
      setRevealed((old) => ({ ...old, [item.id]: { ...value, id: item.id } }));
    } catch (e) { Alert.alert("Vault locked", e instanceof Error ? e.message : "Could not reveal this entry."); }
    finally { setBusyId(""); }
  }
  async function remove(item: Doc) {
    Alert.alert("Delete secure entry?", "The protected secret and its local index will be deleted from this device.", [
      { text: "Cancel", style: "cancel" },
      { text: "Delete", style: "destructive", onPress: async () => {
        setBusyId(item.id);
        try { if (!(await authenticateVault())) throw new Error("Authentication was cancelled. Entry was not deleted."); await deleteVaultSecret(item.id); await store.remove("vault_entries", item.id); setRevealed((old) => ({ ...old, [item.id]: null })); }
        catch (e) { Alert.alert("Delete failed", e instanceof Error ? e.message : "Could not delete this entry."); }
        finally { setBusyId(""); }
      } },
    ]);
  }
  return <Screen>
    <Stack.Screen options={{ title: "Secure Vault" }}/>
    <Eyebrow>DEVICE-PROTECTED CREDENTIALS</Eyebrow>
    <Row style={{ alignItems: "flex-start", gap: 12 }}><View style={{ flex: 1 }}><Title sub="Keep passwords, API keys, SSH credentials and recovery codes away from ordinary notes and exports.">Secure Vault</Title></View><View style={{ width: 48, height: 48, borderRadius: 16, backgroundColor: c.accentSoft, alignItems: "center", justifyContent: "center" }}><Ionicons name="shield-checkmark" size={26} color={c.accent}/></View></Row>
    <Card tone="accent"><Row style={{ gap: 8, alignItems: "center" }}><Ionicons name="lock-closed" size={18} color={c.accent}/><Body style={{ color: c.text, fontWeight: "800", flex: 1 }}>Protected by your device</Body><Pill label="Local only" tone="ok"/></Row><Body muted style={{ fontSize: 12, marginTop: 7 }}>Secret values are stored in iOS Keychain / Android Keystore-backed SecureStore with authentication required. SQLite stores only the entry title and category. Secrets are not sent to LIFEOS servers or included in ordinary SQLite exports.</Body></Card>
    <Row style={{ justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}><View><Eyebrow>YOUR CREDENTIALS</Eyebrow><Body muted style={{ fontSize: 12 }}>{items.length} protected entries</Body></View><Btn small label={formOpen ? "Close" : "＋ Add entry"} onPress={() => { setFormOpen(!formOpen); setError(""); }}/></Row>
    {formOpen ? <Card>
      <Field label="Entry title" value={title} onChangeText={setTitle} placeholder="e.g. Work VPN account" maxLength={100}/>
      <Body muted style={{ fontSize: 12 }}>Credential type</Body><Row wrap style={{ gap: 7, marginVertical: 9 }}>{TYPES.map((x) => <Chip key={x} label={x} on={type === x} onPress={() => setType(x)}/>)}</Row>
      <Field label="Service / host / account" value={account} onChangeText={setAccount} placeholder="e.g. GitHub, 10.0.0.1, AWS" maxLength={180}/>
      <Field label="Username / key ID (optional)" value={username} onChangeText={setUsername} placeholder="Username or public identifier" maxLength={300}/>
      <Field label="Secret value" value={secret} onChangeText={setSecret} placeholder="Password, token, private key or recovery code" secureTextEntry maxLength={1600}/>
      <Field label="Private note (optional)" value={note} onChangeText={setNote} placeholder="Non-sensitive hint or rotation reminder" multiline maxLength={400}/>
      {error ? <Body style={{ color: c.bad, marginBottom: 10 }}>{error}</Body> : null}
      <Btn label="Save securely" busy={saving} onPress={() => void save()}/>
      <Body muted style={{ fontSize: 11, marginTop: 9 }}>Keep each entry small (about 1.8 KB maximum). Store long private keys in a dedicated encrypted key manager rather than splitting them into notes.</Body>
    </Card> : null}
    {loading ? <Card><Body muted>Loading vault index…</Body></Card> : items.length === 0 ? <Empty title="Your vault is empty" hint="Add your first credential. Your secrets remain in protected device storage."/> : items.map((item) => {
      const opened = revealed[item.id];
      return <Card key={item.id}>
        <Row style={{ alignItems: "flex-start" }}><View style={{ flex: 1, gap: 3 }}><Body style={{ color: c.text, fontWeight: "800", fontSize: 16 }}>{String(item.title)}</Body><Body muted style={{ fontSize: 12 }}>{String(item.type ?? "Credential")}</Body></View><Pill label="Protected" tone="ok"/></Row>
        {opened ? <View style={{ marginTop: 12, gap: 7 }}>
          {opened.account ? <View><Body muted style={{ fontSize: 11 }}>ACCOUNT / HOST</Body><Text selectable style={{ color: c.text }}>{opened.account}</Text></View> : null}
          {opened.username ? <View><Body muted style={{ fontSize: 11 }}>USERNAME / KEY ID</Body><Text selectable style={{ color: c.text }}>{opened.username}</Text></View> : null}
          <View><Body muted style={{ fontSize: 11 }}>SECRET</Body><Text selectable style={{ color: c.text, fontFamily: "monospace" }}>{opened.secret}</Text></View>
          {opened.note ? <View><Body muted style={{ fontSize: 11 }}>PRIVATE NOTE</Body><Text selectable style={{ color: c.sub }}>{opened.note}</Text></View> : null}
          <Btn small kind="secondary" label="Hide secret" onPress={() => setRevealed((old) => ({ ...old, [item.id]: null }))}/>
        </View> : <Row style={{ marginTop: 12, gap: 8 }}><View style={{ flex: 1 }}><Btn small label="Unlock & reveal" busy={busyId === item.id} onPress={() => void reveal(item)}/></View><Btn small kind="danger" label="Delete" disabled={busyId === item.id} onPress={() => void remove(item)}/></Row>}
      </Card>;
    })}
    <Card tone="warn"><Body style={{ color: c.text, fontWeight: "800" }}>Important security limits</Body><Body muted style={{ fontSize: 12, marginTop: 5 }}>Do not store your only copy of a critical recovery key here. Secure Vault entries are device-bound and currently do not sync or appear in normal backups. If you uninstall the app, reset the device or lose access to its secure hardware, entries may be unrecoverable. Use a trusted password manager and keep a separate recovery plan.</Body></Card>
  </Screen>;
}
