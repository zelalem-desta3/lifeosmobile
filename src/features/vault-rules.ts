export type VaultSecret = { account: string; username: string; secret: string; note: string };
/** SecureStore values must stay below the platform's small per-item limit (roughly 2 KB). */
export function validateVaultSecret(value: VaultSecret): string | null {
  if (!value.secret.trim()) return "Secret value is required.";
  const bytes = unescape(encodeURIComponent(JSON.stringify(value))).length;
  if (bytes > 1800) return "This entry is too large for secure device storage. Split it into smaller entries (maximum approximately 1.8 KB).";
  return null;
}
