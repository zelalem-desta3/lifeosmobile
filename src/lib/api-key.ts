import type { Store } from "../db/store";

/** The Gemini key is held by iOS Keychain / Android Keystore-backed SecureStore, never SQLite. */
export const KEY_META = "gemini.api_key";
const SECURE_KEY = "lifeos.gemini.key";
export type KeyStorageAdapter = {
  getItemAsync(key: string): Promise<string | null>;
  setItemAsync(key: string, value: string): Promise<void>;
  deleteItemAsync(key: string): Promise<void>;
};
let adapter: KeyStorageAdapter | null = null;
export function configureKeyStorage(next: KeyStorageAdapter): void { adapter = next; }

export const cleanKey = (raw: string): string => raw.trim().replace(/^['"]+|['"]+$/g, "").replace(/\s+/g, "");
export const isPlausibleKey = (k: string): boolean => /^[A-Za-z0-9_.~\-]{20,}$/.test(k);
export const maskKey = (k: string): string => (k.length <= 8 ? "••••••••" : `${k.slice(0, 4)}••••••••••••${k.slice(-4)}`);

export async function loadKey(_store: Store): Promise<string | null> {
  if (!adapter) return null;
  const value = await adapter.getItemAsync(SECURE_KEY);
  return value && value.length ? value : null;
}
export async function saveKey(_store: Store, raw: string): Promise<{ ok: true } | { ok: false; reason: string }> {
  const key = cleanKey(raw);
  if (!key) return { ok: false, reason: "Paste your Gemini API key first." };
  if (!isPlausibleKey(key)) return { ok: false, reason: "That does not look like a Gemini API key. Copy it again from aistudio.google.com." };
  if (!adapter) return { ok: false, reason: "Secure device storage is not ready. Restart LIFEOS and try again." };
  await adapter.setItemAsync(SECURE_KEY, key);
  return { ok: true };
}
export async function removeKey(store: Store): Promise<void> {
  await adapter?.deleteItemAsync(SECURE_KEY);
  // Remove any plaintext key left by a previous RC build.
  await store.setMeta(KEY_META, "");
}
/** One-time migration from the previous RC's plaintext SQLite meta value into OS-protected storage. */
export async function migrateLegacyApiKey(store: Store): Promise<void> {
  const legacy = await store.getMeta(KEY_META);
  if (!legacy) return;
  const result = await saveKey(store, legacy);
  if (!result.ok) throw new Error(result.reason);
  await store.setMeta(KEY_META, "");
}
