import { useCallback, useEffect, useState } from "react";
import { View } from "react-native";
import { Body, Btn, Pill, Row } from "./kit";
import { c } from "./theme";
import { useApp } from "../state/AppProvider";
import { pendingOfflineChanges, pendingOfflineConflicts, syncOfflineQueue } from "../api/client";

/**
 * Shows what is safe where. Cloud edits (queued while offline) are uploaded by "Sync now".
 * Local-only records (habits, evidence, check-ins...) live on this phone; there is no server
 * endpoint for them yet, so they are reported as "on this phone", never as "synced".
 */
export function SyncBadge() {
  const { store } = useApp();
  const [queued, setQueued] = useState(0);
  const [conflicts, setConflicts] = useState(0);
  const [local, setLocal] = useState(0);
  const [msg, setMsg] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const refresh = useCallback(async () => {
    try { setQueued(await pendingOfflineChanges()); setConflicts((await pendingOfflineConflicts()).length); setLocal(await store.pendingCount()); } catch { /* keep last values */ }
  }, [store]);
  useEffect(() => { void refresh(); return store.subscribe(() => { void refresh(); }); }, [store, refresh]);

  async function syncNow() {
    setBusy(true); setMsg(null);
    try { const r = await syncOfflineQueue(); setMsg(r.pending === 0 ? `Uploaded ${r.synced} change${r.synced === 1 ? "" : "s"}.` : `${r.synced} uploaded, ${r.pending} still waiting (offline, signed out, or needs review).`); }
    catch (e) { setMsg(e instanceof Error ? e.message : "Could not sync."); }
    finally { setBusy(false); await refresh(); }
  }

  const tone = conflicts ? "bad" : queued ? "warn" : "ok";
  const label = conflicts ? `${conflicts} change${conflicts === 1 ? "" : "s"} need review` : queued ? `${queued} cloud change${queued === 1 ? "" : "s"} waiting to upload` : "Cloud changes up to date";
  return <View style={{ marginBottom: 12, gap: 6 }}>
    <Row wrap>
      <Pill label={label} tone={tone} />
      <Pill label={`${local} record${local === 1 ? "" : "s"} stored on this phone only`} tone="info" />
    </Row>
    {queued > 0 ? <Btn label="Sync now" kind="secondary" small busy={busy} onPress={() => void syncNow()} /> : null}
    {msg ? <Body style={{ color: c.sub, fontSize: 12 }}>{msg}</Body> : null}
  </View>;
}
