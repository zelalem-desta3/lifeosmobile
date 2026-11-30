import * as SecureStore from "expo-secure-store";
import * as FileSystem from "expo-file-system";
import { Platform } from "react-native";

const DEFAULT_BASE = process.env.EXPO_PUBLIC_API_URL ?? `${Platform.OS === "android" ? "http://10.0.2.2" : "http://localhost"}:4000/api/v1`;
let BASE = DEFAULT_BASE;
export const REQUEST_TIMEOUT_MS = 15_000;
/** fetch that gives up after 15 s, so an unreachable server shows an error instead of freezing the screen. */
async function timedFetch(url: string, init: RequestInit = {}): Promise<Response> {
  const ctl = new AbortController(); const timer = setTimeout(() => ctl.abort(), REQUEST_TIMEOUT_MS);
  try { return await globalThis.fetch(url, { ...init, signal: ctl.signal }); } finally { clearTimeout(timer); }
}
async function apiBase() {
  const configured = await SecureStore.getItemAsync("lifeos.api.base");
  BASE = (configured || DEFAULT_BASE).trim().replace(/\/+$/, "");
  return BASE;
}
/** Hosts where plain HTTP is acceptable: loopback, the Android emulator alias, and private LAN IPv4 ranges. */
export function isLocalDevelopmentHost(hostname: string): boolean {
  if (["localhost", "10.0.2.2", "127.0.0.1"].includes(hostname)) return true;
  const m = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(hostname);
  if (!m) return false;
  const [a, b, c, d] = m.slice(1).map(Number);
  if ([a, b, c, d].some((n) => n > 255)) return false;
  return a === 10 || (a === 192 && b === 168) || (a === 172 && b >= 16 && b <= 31);
}
export async function configureApiBaseUrl(value: string) {
  const normalized = value.trim().replace(/\/+$/, "").replace(/\/api\/v1$/i, "/api/v1").replace(/^(https?):\/\//i, (_m, p) => `${p.toLowerCase()}://`);
  let parsed: URL;
  try { parsed = new URL(normalized); } catch { throw new Error("Enter a valid server API URL, including https:// or http://."); }
  if (!['http:', 'https:'].includes(parsed.protocol) || parsed.username || parsed.password || parsed.search || parsed.hash) throw new Error("The API URL must be a plain HTTP(S) base URL without credentials, query, or fragment.");
  if (parsed.protocol !== "https:" && !isLocalDevelopmentHost(parsed.hostname)) throw new Error("Use HTTPS for a remote server. Plain HTTP is allowed only for localhost and private network addresses such as http://192.168.1.20:4000/api/v1.");
  await SecureStore.setItemAsync("lifeos.api.base", normalized);
  BASE = normalized;
}
export async function getApiBaseUrl() { return apiBase(); }

export type ConnectionResult = { ok: boolean; message: string };
/** Calls the server's /health endpoint (which sits beside /api/v1, not under it) and explains any failure in plain words. */
export async function testServerConnection(value?: string, timeoutMs = 7000): Promise<ConnectionResult> {
  const base = (value ?? (await apiBase())).trim().replace(/\/+$/, "");
  let url: URL;
  try { url = new URL(base); } catch { return { ok: false, message: "That is not a valid address. Example: http://192.168.1.20:4000/api/v1" }; }
  const health = `${url.origin}/health`;
  const ctl = new AbortController(); const timer = setTimeout(() => ctl.abort(), timeoutMs);
  try {
    const r = await fetch(health, { signal: ctl.signal });
    if (!r.ok) return { ok: false, message: `The server answered ${r.status}, but not as LIFEOS. Check the port in the address.` };
    const j = await r.json().catch(() => null) as { ok?: boolean } | null;
    return j?.ok ? { ok: true, message: `Connected to ${url.origin}. The server is running.` } : { ok: false, message: "Something answered, but it is not the LIFEOS server. Check the port." };
  } catch (e) {
    const timedOut = e instanceof Error && e.name === "AbortError";
    return { ok: false, message: (timedOut ? "No answer in 7 seconds. " : "Could not reach the server. ") + `Check that: the server is running on the PC; the phone is on the same Wi-Fi as the PC; the address uses http:// (not https://) for a local server; and Windows Firewall allows port ${url.port || "4000"}.` };
  } finally { clearTimeout(timer); }
}
const QUEUE_OWNER_KEY = "lifeos.offline.owner.v1";
const legacyQueueKey = (owner: string) => `lifeos.offline.task-ops.${owner}`;
const queueFile = (owner: string) => `${FileSystem.documentDirectory ?? ""}lifeos-queue/${owner}.json`;
const MAX_QUEUE_BYTES = 1_500_000;
const MAX_QUEUE_OPERATIONS = 500;
type QueuedOfflineOperation = { id: string; method: "POST" | "PATCH" | "DELETE"; path: string; body?: Record<string, unknown>; createdAt: string; status?: "queued" | "conflict"; errorCode?: string };
let refreshInFlight: Promise<boolean> | null = null;
let syncing = false;
let pendingMfaToken: string | null = null;

async function tokens() { return { access: await SecureStore.getItemAsync("at"), refresh: await SecureStore.getItemAsync("rt") }; }
async function persist(access: string, refresh?: string) {
  await SecureStore.setItemAsync("at", access);
  if (refresh) await SecureStore.setItemAsync("rt", refresh);
}
async function rotate(): Promise<boolean> {
  if (refreshInFlight) return refreshInFlight;
  refreshInFlight = (async () => {
    const { refresh } = await tokens();
    if (!refresh) return false;
    try {
      const res = await timedFetch(`${await apiBase()}/auth/refresh`, { method: "POST", headers: { "content-type": "application/json", "x-client-type": "mobile" }, body: JSON.stringify({ refreshToken: refresh }) });
      const json = await res.json().catch(() => ({}));
      if (!res.ok || !json?.data?.accessToken || !json?.data?.refreshToken) return false;
      await persist(json.data.accessToken, json.data.refreshToken);
      return true;
    } catch { return false; }
  })().finally(() => { refreshInFlight = null; });
  return refreshInFlight;
}
async function readQueue(): Promise<QueuedOfflineOperation[]> {
  try {
    const owner = await SecureStore.getItemAsync(QUEUE_OWNER_KEY);
    if (!owner || !/^[a-f0-9]{24}$/i.test(owner) || !FileSystem.documentDirectory) return [];
    const file = queueFile(owner);
    const info = await FileSystem.getInfoAsync(file);
    if (!info.exists) {
      // Migrate operations queued by RC1 while preserving the user's work.
      const legacy = await SecureStore.getItemAsync(legacyQueueKey(owner));
      if (!legacy) return [];
      const parsedLegacy = JSON.parse(legacy);
      const migrated = Array.isArray(parsedLegacy) ? parsedLegacy.filter((item) => item && typeof item.id === "string" && typeof item.path === "string" && ["POST", "PATCH", "DELETE"].includes(item.method)) : [];
      await writeQueue(migrated);
      await SecureStore.deleteItemAsync(legacyQueueKey(owner));
      return migrated;
    }
    if ((info.size ?? 0) > MAX_QUEUE_BYTES) return [];
    const parsed = JSON.parse(await FileSystem.readAsStringAsync(file));
    return Array.isArray(parsed) ? parsed.filter((item) => item && typeof item.id === "string" && typeof item.path === "string" && ["POST", "PATCH", "DELETE"].includes(item.method)) : [];
  } catch { return []; }
}
async function writeQueue(queue: QueuedOfflineOperation[]) {
  const owner = await SecureStore.getItemAsync(QUEUE_OWNER_KEY);
  if (!owner || !/^[a-f0-9]{24}$/i.test(owner) || !FileSystem.documentDirectory) return;
  const directory = `${FileSystem.documentDirectory}lifeos-queue/`;
  const finalPath = queueFile(owner);
  const tempPath = `${finalPath}.tmp`;
  await FileSystem.makeDirectoryAsync(directory, { intermediates: true });
  const serialized = JSON.stringify(queue.slice(-MAX_QUEUE_OPERATIONS));
  if (serialized.length > MAX_QUEUE_BYTES) throw new Error("OFFLINE_QUEUE_STORAGE_LIMIT");
  await FileSystem.writeAsStringAsync(tempPath, serialized);
  const existing = await FileSystem.getInfoAsync(finalPath);
  if (existing.exists) await FileSystem.deleteAsync(finalPath, { idempotent: true });
  await FileSystem.moveAsync({ from: tempPath, to: finalPath });
  await SecureStore.deleteItemAsync(legacyQueueKey(owner)).catch(() => undefined);
}

function cacheDirectory(owner: string) {
  return `${FileSystem.documentDirectory ?? ""}lifeos-cache/${owner}/`;
}
function cacheFileName(path: string) {
  let hash = 2166136261;
  for (let i = 0; i < path.length; i += 1) hash = Math.imul(hash ^ path.charCodeAt(i), 16777619);
  return `${(hash >>> 0).toString(16)}.json`;
}
async function writeCachedResponse(path: string, value: unknown) {
  const owner = await SecureStore.getItemAsync(QUEUE_OWNER_KEY);
  if (!owner || !/^[a-f0-9]{24}$/i.test(owner) || !FileSystem.documentDirectory) return;
  const directory = cacheDirectory(owner);
  try {
    await FileSystem.makeDirectoryAsync(directory, { intermediates: true });
    const serialized = JSON.stringify({ path, savedAt: new Date().toISOString(), value });
    if (serialized.length <= 1_500_000) await FileSystem.writeAsStringAsync(`${directory}${cacheFileName(path)}`, serialized);
  } catch { /* Cache failures never fail an otherwise successful API request. */ }
}
async function readCachedResponse<T>(path: string): Promise<T | null> {
  const owner = await SecureStore.getItemAsync(QUEUE_OWNER_KEY);
  if (!owner || !/^[a-f0-9]{24}$/i.test(owner) || !FileSystem.documentDirectory) return null;
  try {
    const file = `${cacheDirectory(owner)}${cacheFileName(path)}`;
    const info = await FileSystem.getInfoAsync(file);
    if (!info.exists || (info.size ?? 0) > 1_500_000) return null;
    const parsed = JSON.parse(await FileSystem.readAsStringAsync(file));
    const savedAt = new Date(parsed?.savedAt ?? 0).getTime();
    if (!Number.isFinite(savedAt) || Date.now() - savedAt > 7 * 24 * 60 * 60 * 1000) return null;
    return parsed?.path === path ? parsed.value as T : null;
  } catch { return null; }
}

async function invalidateCachedResponse(path: string) {
  const owner = await SecureStore.getItemAsync(QUEUE_OWNER_KEY);
  if (!owner || !/^[a-f0-9]{24}$/i.test(owner) || !FileSystem.documentDirectory) return;
  const file = `${cacheDirectory(owner)}${cacheFileName(path)}`;
  await FileSystem.deleteAsync(file, { idempotent: true }).catch(() => undefined);
}

function isCacheablePath(path: string): boolean {
  return /^\/(?:goals(?:\?|$|\/)|tasks(?:\?|$|\/)|calendar\/(?:events|agenda)(?:\?|$)|analytics\/overview(?:\?|$)|lifeos-workspaces(?:\?|$|\/))/.test(path);
}

function isQueueableOfflineMutation(method: string, path: string, body: unknown): body is Record<string, unknown> | undefined {
  if (method === "PATCH" && /^\/tasks\/[a-f\d]{24}$/i.test(path) && body && typeof body === "object" && !Array.isArray(body)) {
    const keys = Object.keys(body as Record<string, unknown>);
    return keys.length > 0 && keys.every((key) => ["status", "scheduledStart", "expectedVersion"].includes(key));
  }
  if (/^\/lifeos-workspaces\/[a-z0-9-]+$/i.test(path) && method === "POST" && body && typeof body === "object" && !Array.isArray(body)) return true;
  if (/^\/lifeos-workspaces\/[a-z0-9-]+\/[a-f\d]{24}$/i.test(path)) {
    if (method === "DELETE") return true;
    if (method === "PATCH" && body && typeof body === "object" && !Array.isArray(body)) {
      const value = body as Record<string, unknown>;
      return !!value.data && typeof value.data === "object" && typeof value.expectedVersion === "number";
    }
  }
  return false;
}

export async function syncOfflineQueue() {
  if (syncing) return { synced: 0, pending: (await readQueue()).length };
  syncing = true;
  let synced = 0;
  try {
    const queue = await readQueue();
    const remaining: QueuedOfflineOperation[] = [];
    for (const op of queue) {
      if (op.status === "conflict") { remaining.push(op); continue; }
      try {
        let { access } = await tokens();
        const send = async (token?: string) => timedFetch(`${await apiBase()}${op.path}`, {
          method: op.method,
          headers: { "content-type": "application/json", ...(token ? { authorization: `Bearer ${token}` } : {}), ...(op.method === "POST" ? { "x-client-mutation-id": op.id } : {}) },
          body: op.body === undefined ? undefined : JSON.stringify(op.body),
        });
        let response = await send(access ?? undefined);
        if (response.status === 401 && await rotate()) {
          access = (await tokens()).access;
          response = await send(access ?? undefined);
        }
        if (response.ok || (op.method === "DELETE" && response.status === 404)) { synced += 1; continue; }
        if ([400, 404, 409, 412].includes(response.status)) {
          const json = await response.json().catch(() => ({}));
          remaining.push({ ...op, status: "conflict", errorCode: json?.error?.code ?? "REMOTE_VALIDATION_OR_VERSION_CONFLICT" });
        } else {
          remaining.push(op);
        }
      } catch { remaining.push(op); }
    }
    await writeQueue(remaining);
    return { synced, pending: remaining.length };
  } finally { syncing = false; }
}

export async function pendingOfflineChanges() { return (await readQueue()).filter((op) => op.status !== "conflict").length; }
export async function pendingOfflineConflicts() { return (await readQueue()).filter((op) => op.status === "conflict"); }
export async function discardOfflineConflict(id: string) {
  const queue = await readQueue();
  await writeQueue(queue.filter((op) => op.id !== id));
}

export async function mobileFetch<T>(method: string, path: string, body?: unknown): Promise<T> {
  let { access, refresh } = await tokens();
  if (!access && refresh && !path.startsWith("/auth/")) {
    await rotate();
    ({ access, refresh } = await tokens());
  }
  if (!access && !path.startsWith("/auth/")) throw new Error("AUTH_REQUIRED: Sign in to your LIFEOS account to use this feature.");
  const mutationId = method === "POST" && /^\/lifeos-workspaces\/[a-z0-9-]+$/i.test(path) ? `${Date.now()}-${Math.random().toString(36).slice(2)}` : undefined;
  const send = async (token?: string) => timedFetch(`${await apiBase()}${path}`, {
    method,
    headers: { "content-type": "application/json", ...(token ? { authorization: `Bearer ${token}` } : {}), ...(mutationId ? { "x-client-mutation-id": mutationId } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  let res: Response;
  try { res = await send(access ?? undefined); }
  catch (error) {
    if (isQueueableOfflineMutation(method, path, body)) {
      const queue = await readQueue();
      queue.push({ id: mutationId ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`, method: method as "POST" | "PATCH" | "DELETE", path, ...(body && typeof body === "object" ? { body: body as Record<string, unknown> } : {}), createdAt: new Date().toISOString(), status: "queued" });
      await writeQueue(queue);
      return { queued: true, offline: true } as T;
    }
    if (method === "GET") {
      const cached = await readCachedResponse<T>(path);
      if (cached !== null) return cached;
    }
    throw error;
  }
  if (res.status === 401 && !path.startsWith("/auth/")) {
    if (await rotate()) { const fresh = await tokens(); res = await send(fresh.access ?? undefined); }
    else throw new Error("AUTH_SESSION_EXPIRED: Your LIFEOS session has expired. Sign in again.");
  }
  const json = await res.json().catch(() => ({}));
  if (!res.ok) {
    const code = json?.error?.code;
    if (code === "NO_TOKEN" || code === "TOKEN_REQUIRED") throw new Error("AUTH_REQUIRED: Sign in to your LIFEOS account to use this feature.");
    // `message` stays the bare code because callers compare against it; the server's
    // human-readable detail and HTTP status ride along for screens that want to show them.
    const failure = new Error(code ?? "REQUEST_FAILED") as Error & { status?: number; detail?: string };
    failure.status = res.status;
    if (typeof json?.error?.message === "string") failure.detail = json.error.message;
    throw failure;
  }
  if (method === "GET" && isCacheablePath(path)) void writeCachedResponse(path, json.data);
  if (["POST", "PATCH", "DELETE"].includes(method) && /^\/goals(?:\/[a-f\d]{24})?(?:\?.*)?$/i.test(path)) {
    // A successful cloud-goal mutation must not be followed by a stale cached list.
    await invalidateCachedResponse("/goals?page=1&limit=100");
  }
  if (!path.startsWith("/auth/")) void syncOfflineQueue();
  return json.data as T;
}

export const mobileApi = {
  get: <T>(p: string) => mobileFetch<T>("GET", p),
  post: <T>(p: string, b?: unknown) => mobileFetch<T>("POST", p, b),
  patch: <T>(p: string, b?: unknown) => mobileFetch<T>("PATCH", p, b),
  del: <T>(p: string) => mobileFetch<T>("DELETE", p),
};

/** POST to an auth endpoint. A network failure names the address that was tried, so a wrong server address is obvious. */
async function authPost(path: string, body: unknown, fallbackCode: string): Promise<{ data: any }> {
  const base = await apiBase();
  let res: Response;
  try { res = await timedFetch(`${base}${path}`, { method: "POST", headers: { "content-type": "application/json", "x-client-type": "mobile" }, body: JSON.stringify(body) }); }
  catch { throw new Error(`Cannot reach the server at ${base}. Open Settings > Server connection, save the laptop address as http://<laptop-ip>:4000/api/v1 and tap Test connection.`); }
  const json = await res.json().catch(() => ({}));
  if (!res.ok) {
    const code = json?.error?.code ?? fallbackCode;
    const detail = typeof json?.error?.message === "string" ? ` (${json.error.message})` : "";
    throw new Error(`${code}${detail}`);
  }
  return json;
}
export async function mobileLogin(email: string, password: string) {
  const json = await authPost("/auth/login", { email, password }, "LOGIN_FAILED");
  if (json.data?.requiresMfa) { pendingMfaToken = json.data.mfaToken; return { requiresMfa: true as const }; }
  await persist(json.data.accessToken, json.data.refreshToken);
  if (json.data.user?.id) await SecureStore.setItemAsync(QUEUE_OWNER_KEY, String(json.data.user.id));
  return { requiresMfa: false as const, user: json.data.user };
}
/** Social sign-in providers the server has enabled (empty when none, or the server is unreachable). */
export async function mobileOauthProviders(): Promise<{ id: string; label: string }[]> {
  try {
    const res = await timedFetch(`${await apiBase()}/auth/oauth/providers`, { headers: { "x-client-type": "mobile" } });
    const json = await res.json().catch(() => ({}));
    return res.ok && Array.isArray(json?.data?.providers) ? json.data.providers : [];
  } catch { return []; }
}
/** Page to open in the phone's browser; the server finishes by redirecting to lifeos://oauth?oauth_code=… */
export async function mobileOauthStartUrl(providerId: string) { return `${await apiBase()}/auth/oauth/${encodeURIComponent(providerId)}/start?client=mobile`; }
/** Trade the one-time code from the lifeos://oauth deep link for a session. */
export async function mobileOauthExchange(code: string) {
  const json = await authPost("/auth/oauth/exchange", { code }, "OAUTH_FAILED");
  if (json.data?.requiresMfa) { pendingMfaToken = json.data.mfaToken; return { requiresMfa: true as const }; }
  await persist(json.data.accessToken, json.data.refreshToken);
  if (json.data.user?.id) await SecureStore.setItemAsync(QUEUE_OWNER_KEY, String(json.data.user.id));
  return { requiresMfa: false as const, user: json.data.user };
}
/** Read the deep link the server redirects to after the provider screen. */
export function parseOauthDeepLink(url: string): { code?: string; error?: string } | null {
  if (!url.startsWith("lifeos://oauth")) return null;
  const query = url.split("?")[1] ?? "";
  const params = new URLSearchParams(query.split("#")[0]);
  return { code: params.get("oauth_code") ?? undefined, error: params.get("oauth_error") ?? undefined };
}
export async function mobileVerifyMfa(code: string) {
  if (!pendingMfaToken) throw new Error("MFA_CHALLENGE_MISSING");
  const json = await authPost("/auth/login/mfa", { mfaToken: pendingMfaToken, code }, "MFA_FAILED");
  pendingMfaToken = null;
  await persist(json.data.accessToken, json.data.refreshToken);
  if (json.data.user?.id) await SecureStore.setItemAsync(QUEUE_OWNER_KEY, String(json.data.user.id));
  return json.data.user;
}
export async function mobileRegister(input: { email: string; password: string; displayName: string }) {
  const json = await authPost("/auth/register", input, "REGISTER_FAILED");
  return json.data as { user: { id: string; email: string; displayName: string }; verificationRequired: boolean };
}
export async function mobileLogout() {
  const { refresh } = await tokens();
  try { await timedFetch(`${await apiBase()}/auth/logout`, { method: "POST", headers: { "content-type": "application/json", "x-client-type": "mobile" }, body: JSON.stringify({ refreshToken: refresh }) }); } finally {
    const owner = await SecureStore.getItemAsync(QUEUE_OWNER_KEY);
    if (owner && /^[a-f0-9]{24}$/i.test(owner)) {
      // Preserve queued mutations across sign-out. They remain scoped to this
      // account's owner-keyed file and resume only when that same account logs in.
      if (FileSystem.documentDirectory) await FileSystem.deleteAsync(cacheDirectory(owner), { idempotent: true }).catch(() => undefined);
    }
    await SecureStore.deleteItemAsync(QUEUE_OWNER_KEY);
    await SecureStore.deleteItemAsync("at"); await SecureStore.deleteItemAsync("rt");
  }
}
