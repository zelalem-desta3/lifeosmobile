import * as SecureStore from "expo-secure-store";
import * as LocalAuthentication from "expo-local-authentication";

import { validateVaultSecret, type VaultSecret } from "./vault-rules";
export type { VaultSecret } from "./vault-rules";
const PREFIX = "lifeos.vault.v1.";
const OPTIONS: SecureStore.SecureStoreOptions = {
  requireAuthentication: true,
  authenticationPrompt: "Authenticate to access your LIFEOS Secure Vault",
};

export function vaultStorageKey(id: string): string { return `${PREFIX}${id}`; }
export async function vaultDeviceReady(): Promise<boolean> {
  try { return await LocalAuthentication.hasHardwareAsync() && await LocalAuthentication.isEnrolledAsync(); }
  catch { return false; }
}
export async function authenticateVault(): Promise<boolean> {
  try { return (await LocalAuthentication.authenticateAsync({ promptMessage: "Unlock LIFEOS Secure Vault", disableDeviceFallback: false })).success; }
  catch { return false; }
}
export async function writeVaultSecret(id: string, value: VaultSecret): Promise<void> {
  const issue = validateVaultSecret(value); if (issue) throw new Error(issue);
  await SecureStore.setItemAsync(vaultStorageKey(id), JSON.stringify(value), OPTIONS);
}
export async function readVaultSecret(id: string): Promise<VaultSecret | null> {
  const raw = await SecureStore.getItemAsync(vaultStorageKey(id), OPTIONS);
  if (!raw) return null;
  const value = JSON.parse(raw) as VaultSecret;
  if (!value || typeof value.secret !== "string") throw new Error("This vault entry is invalid or could not be decrypted.");
  return value;
}
export async function deleteVaultSecret(id: string): Promise<void> {
  await SecureStore.deleteItemAsync(vaultStorageKey(id));
}
