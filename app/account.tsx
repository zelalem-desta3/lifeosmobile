import { useEffect, useState } from "react";
import { Alert, Linking } from "react-native";
import { Stack } from "expo-router";
import { AiConsentCard } from "../src/ui/AiConsentCard";
import { Body, Btn, Card, Eyebrow, Field, Pill, Row, Screen, Title } from "../src/ui/kit";
import { getApiBaseUrl, testServerConnection, mobileOauthProviders, mobileOauthStartUrl, mobileOauthExchange, parseOauthDeepLink, mobileLogin, mobileLogout, mobileRegister, mobileVerifyMfa } from "../src/api/client";
import { getAccessToken } from "../src/storage/secure";
import { registerForPush } from "../src/notifications/register";

export default function AccountScreen() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [mfaCode, setMfaCode] = useState("");
  const [connected, setConnected] = useState<boolean | null>(null);
  const [mfaRequired, setMfaRequired] = useState(false);
  const [registerMode, setRegisterMode] = useState(false);
  const [busy, setBusy] = useState(false);
  const [server, setServer] = useState("");
  useEffect(() => { void getApiBaseUrl().then(setServer); }, []);
  const [message, setMessage] = useState("");

  useEffect(() => { void getAccessToken().then((token) => setConnected(!!token)); }, []);

  const [providers, setProviders] = useState<{ id: string; label: string }[]>([]);
  useEffect(() => { void mobileOauthProviders().then(setProviders); }, [server]);

  async function finishOauth(url: string) {
    const link = parseOauthDeepLink(url);
    if (!link) return;
    if (link.error) { setMessage(link.error === "OAUTH_DENIED" ? "Sign-in was cancelled." : link.error === "EMAIL_NOT_VERIFIED" ? "Check your inbox for a verification link, then sign in." : `Social sign-in failed (${link.error}).`); return; }
    if (!link.code) return;
    setBusy(true); setMessage("");
    try {
      const result = await mobileOauthExchange(link.code);
      if (result.requiresMfa) { setMfaRequired(true); setMessage("Enter the authentication code from your authenticator."); return; }
      setConnected(true); setMfaRequired(false); setMessage("Signed in.");
    } catch (error) { setMessage(error instanceof Error ? error.message : "Social sign-in failed."); }
    finally { setBusy(false); }
  }
  useEffect(() => {
    const sub = Linking.addEventListener("url", ({ url }) => void finishOauth(url));
    void Linking.getInitialURL().then((url) => { if (url) void finishOauth(url); });
    return () => sub.remove();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function signIn() {
    setBusy(true); setMessage("");
    try {
      const result = await mobileLogin(email.trim(), password);
      if (result.requiresMfa) { setMfaRequired(true); setMessage("Enter the authentication code from your authenticator."); return; }
      setConnected(true); setMfaRequired(false);
      const push = await registerForPush().catch(() => ({ registered: false }));
      setMessage(push.registered ? "Signed in. Push notifications are registered." : "Signed in. Push notifications were not enabled.");
    } catch (error) { setMessage(error instanceof Error ? error.message : "Sign-in failed."); }
    finally { setBusy(false); }
  }

  async function verifyMfa() {
    setBusy(true); setMessage("");
    try {
      await mobileVerifyMfa(mfaCode.trim()); setConnected(true); setMfaRequired(false);
      const push = await registerForPush().catch(() => ({ registered: false }));
      setMessage(push.registered ? "Authentication verified. Push notifications are registered." : "Authentication verified.");
    } catch (error) { setMessage(error instanceof Error ? error.message : "MFA verification failed."); }
    finally { setBusy(false); }
  }

  async function signUp() {
    setBusy(true); setMessage("");
    try {
      const result = await mobileRegister({ email: email.trim(), password, displayName: displayName.trim() });
      setMessage(result.verificationRequired ? "Account created. Verify your email before signing in." : "Account created. You can now sign in.");
      setRegisterMode(false);
    } catch (error) { setMessage(error instanceof Error ? error.message : "Registration failed."); }
    finally { setBusy(false); }
  }

  async function signOut() {
    Alert.alert("Sign out?", "Your local-first records remain on this phone. Account-connected API features will require signing in again.", [
      { text: "Cancel", style: "cancel" },
      { text: "Sign out", style: "destructive", onPress: () => { void mobileLogout().then(() => { setConnected(false); setMfaRequired(false); setMessage("Signed out."); }).catch(() => setMessage("Sign-out could not be completed.")); } },
    ]);
  }

  return <Screen>
    <Stack.Screen options={{ title: "Cloud account" }} />
    <Title sub="Connect your LIFEOS account for server-backed features.">Cloud account</Title>
    {connected ? <Card>
      <Eyebrow>Account status</Eyebrow><Row><Pill label="signed in" tone="ok" /></Row>
      <Body muted>Your account session is stored in the phone's secure storage. Local-first goals and tasks remain in the on-device SQLite database.</Body>
      <Btn kind="secondary" label="Sign out" onPress={() => void signOut()} />
    </Card> : <Card>
      <Eyebrow>{registerMode ? "Create account" : mfaRequired ? "Two-factor verification" : "Sign in"}</Eyebrow>
      {registerMode ? <Field label="Display name" value={displayName} onChangeText={setDisplayName} autoCapitalize="words" /> : null}
      <Field label="Email" value={email} onChangeText={setEmail} autoCapitalize="none" keyboardType="email-address" autoCorrect={false} />
      {!mfaRequired ? <Field label="Password" value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none" /> : <Field label="Authentication code" value={mfaCode} onChangeText={setMfaCode} keyboardType="number-pad" />}
      {mfaRequired ? <Btn label="Verify code" busy={busy} onPress={() => void verifyMfa()} disabled={!mfaCode.trim()} /> : registerMode ? <Btn label="Create account" busy={busy} onPress={() => void signUp()} disabled={!email.trim() || password.length < 8 || !displayName.trim()} /> : <Btn label="Sign in" busy={busy} onPress={() => void signIn()} disabled={!email.trim() || !password} />}
      {!mfaRequired ? <Btn kind="secondary" label={registerMode ? "Already have an account? Sign in" : "Create a new account"} onPress={() => { setRegisterMode(!registerMode); setMessage(""); }} /> : <Btn kind="secondary" label="Back to sign in" onPress={() => { setMfaRequired(false); setMfaCode(""); }} />}
      {!registerMode && !mfaRequired ? providers.map((p) => <Btn key={p.id} kind="secondary" label={`Continue with ${p.label}`} onPress={() => { void mobileOauthStartUrl(p.id).then((u) => Linking.openURL(u)); }} />) : null}
      <Body muted>Server in use: {server}</Body>
      <Btn kind="secondary" small label="Test connection" onPress={async () => { setMessage("Testing..."); setMessage((await testServerConnection()).message); }} />
      <Body muted>Use the same LIFEOS server account as the web application. Your local SQLite records are not automatically uploaded or synchronized by this connection.</Body>
    </Card>}
    {connected ? <AiConsentCard /> : null}
    {message ? <Body>{message}</Body> : null}
  </Screen>;
}
