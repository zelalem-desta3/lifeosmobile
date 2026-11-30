import * as SecureStore from "expo-secure-store";
import * as LocalAuthentication from "expo-local-authentication";

const KEY = "lifeos.applock";
export const GRACE_MS = 30_000; // returning within this time does not ask again

export async function isLockEnabled(): Promise<boolean> {
  try { return (await SecureStore.getItemAsync(KEY)) === "1"; } catch { return false; }
}
export async function canUseLock(): Promise<boolean> {
  try { return (await LocalAuthentication.hasHardwareAsync()) && (await LocalAuthentication.isEnrolledAsync()); } catch { return false; }
}
/** Turning the lock on requires proving it works first, so nobody locks themselves out. */
export async function setLockEnabled(on: boolean): Promise<{ ok: boolean; reason?: string }> {
  if (on) {
    if (!(await canUseLock())) return { ok: false, reason: "Set up a fingerprint, face or screen lock in your phone settings first." };
    if (!(await authenticate("Confirm to turn on app lock"))) return { ok: false, reason: "Not confirmed. App lock stays off." };
  }
  await SecureStore.setItemAsync(KEY, on ? "1" : "0");
  return { ok: true };
}
export async function authenticate(prompt = "Unlock LIFEOS"): Promise<boolean> {
  try { return (await LocalAuthentication.authenticateAsync({ promptMessage: prompt, disableDeviceFallback: false })).success; } catch { return false; }
}
/** Pure rule, unit-tested: lock again only after the app was in the background longer than the grace period. */
export function shouldRelock(backgroundedAt: number | null, now: number, grace = GRACE_MS): boolean {
  return backgroundedAt !== null && now - backgroundedAt > grace;
}
