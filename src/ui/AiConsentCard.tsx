import { useEffect, useState } from "react";
import { Body, Btn, Card, Eyebrow, Pill, Row } from "./kit";
import { getAiConsent, setAiConsent } from "../lib/ai-consent";

/** Explicit opt-in the server requires before it sends goal data to a hosted AI provider. */
export function AiConsentCard() {
  const [on, setOn] = useState<boolean | null>(null);
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState("");
  useEffect(() => { void getAiConsent().then(setOn).catch(() => setMsg("Could not read this setting from the server.")); }, []);
  async function toggle() {
    setBusy(true); setMsg("");
    try { setOn(await setAiConsent(!on)); } catch (e) { setMsg(e instanceof Error ? e.message : "Could not save."); } finally { setBusy(false); }
  }
  return <Card>
    <Eyebrow>AI data sharing</Eyebrow>
    <Row><Pill label={on === null ? "checking" : on ? "allowed" : "off"} tone={on ? "ok" : "warn"} /></Row>
    <Body muted>Needed for AI follow-up questions, the cloud coach and the cloud planner when the server uses a hosted AI provider. When on, your goal text and answers are sent to that provider. This is the same setting as on the web.</Body>
    <Btn kind={on ? "secondary" : "primary"} label={on ? "Turn AI data sharing off" : "Allow AI to read my goal data"} busy={busy} disabled={on === null} onPress={() => void toggle()} />
    {msg ? <Body style={{ fontSize: 12.5 }}>{msg}</Body> : null}
  </Card>;
}
