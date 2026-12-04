# LIFEOS Web & Companion Backend Integration Plan

**Android Repository:** `zelalem-desta3/lifeosmobile`  
**Honest Scope Boundary:** The Next.js web application and Node.js / Express / MongoDB / Redis / BullMQ backend source code are **not** stored inside this Android repository. This specification defines the verified Android client contracts implemented in `LifeosApiClient.kt`, `SyncWorker.kt` (`SyncEngine`), `SecureStorage.kt`, and `LifeosStore.kt`, and documents the exact HTTP, auth, schema, and worker integration contract required from the companion server and web application.

---

## 1. Android-Side Contract Summary (Verified in Source)

| Layer | Android Implementation | Contract Behavior |
|---|---|---|
| Base URL & TLS Guard | `LifeosApiClient.configureBaseUrl` | Enforces `https://` for remote hosts; allows `http://` strictly for `localhost`, `10.0.2.2`, `127.0.0.1`, and RFC-1918 LAN (`10.*`, `192.168.*`, `172.16–31.*`). Rejects embedded credentials/queries/fragments. |
| Health Probe | `LifeosApiClient.testConnection` | Probes `/health`, `${base}/health`, and `${base}/auth/oauth/providers` (expecting `{ ok: true }` / `{ status: "ok" | "healthy" | "up" | "running" }` or provider list). |
| Auth & MFA | `/auth/login`, `/auth/register`, `/auth/login/mfa`, `/auth/oauth/*`, `/auth/refresh`, `/auth/logout` | Sends `x-client-type: mobile`, stores JWT `accessToken` + rotating `refreshToken` in hardware-backed `EncryptedSharedPreferences`, and transparently retries HTTP `401` once after rotating tokens via `POST /auth/refresh`. |
| Session & Account Control | `GET /auth/sessions`, `DELETE /auth/sessions/:id`, `DELETE /account` (fallback `/auth/account`) | Enumerates active sessions, revokes individual devices, and deletes cloud account while preserving local Room SQLite data on device. |
| Offline Operation Queue | `LifeosApiClient.enqueueOfflineOperation` / `flushOfflineQueue` | Persists failed/offline mutations in `lifeos-offline-queue.json` and flushes them FIFO before each `SyncEngine.runSyncCycle`. |
| Two-Way Sync Engine | `SyncEngine.runSyncCycle` (`SyncWorker.kt`) | Cascade: (1) `GET /sync/pull?since=<epochMs>` + `POST /sync/push` (single or batch `{ records: [...] }`); (2) fallback `POST /sync` unified envelope; (3) fallback REST resource merge (`/goals`, `/planner/tasks`, `/habits`, `/decisions`, `/questionnaires/submissions`, `/coach/history`). |
| Device-Local Vault Isolation | `SyncEngine` & `LifeosStore.exportAllJson` | `collection == "vault"` and `SecureStorage` keys/OAuth tokens are **never** serialized into `/sync/*`, REST sync, or cloud backup payloads. |

---

## 2. Canonical Server API & MongoDB Schema Contract

### 2.1 Sync Envelope (`/sync/pull` & `/sync/push`)
Every synced record across Android, Web (Next.js), and MongoDB shares this canonical envelope:

```json
{
  "id": "uuid-or-stable-client-id",
  "collection": "goals | milestones | tasks | habits | habit_logs | checkins | evidence | decisions | fear_worksheets | focus_sessions | finance_entries | finance_budgets | finance_savings | finance_debts | finance_recurring | wellbeing_checkins | knowledge_notes | knowledge_edges | questionnaires | custom_books | book_progress | sm2_flashcards | meetings | opportunities | life_experiments | devops_*",
  "createdAt": 1764860000000,
  "updatedAt": 1764864000000,
  "deletedAt": null,
  "rev": "srv-rev-42",
  "data": { "...": "collection payload json" }
}
```

### 2.2 MongoDB Indexing & Retention Rules
- **Unique Compound Index:** `{ userId: 1, collection: 1, clientRecordId: 1 }` (prevents multi-device race duplicates on retries).
- **Incremental Pull Index:** `{ userId: 1, updatedAt: 1 }` so `GET /sync/pull?since=<ms>` streams only deltas in O(delta) time.
- **Tombstone Retention:** Soft-deleted documents retain `deletedAt` and `updatedAt` for at least **90 days** before TTL compaction so offline Android/Web devices cleanly observe deletions without resurrecting rows.

---

## 3. Express + Redis + BullMQ Backend Architecture

1. **API Gateway (Express / TypeScript):**
   - Validates Zod schemas for all auth, sync, and REST endpoints; maps domain errors consistently to `{ error: { code, message } }`.
   - Enforces per-user rate limiting via **Redis** sliding-window counters (stricter limits on `/auth/*`, `/auth/refresh`, and `/sync/push`).
   - Supports idempotent `Idempotency-Key` / `clientId` upserts so retried mobile uploads never produce duplicates.
2. **Async Background Jobs (BullMQ on Redis):**
   - `opportunity-digest-queue`: Periodic matching against live opportunity feeds (RemoteOK, Arbeitnow, OpenAlex) and push/email alerts.
   - `notification-dispatch-queue`: Scheduled digest delivery and WebSocket / SSE sync-invalidation notifications for open Next.js tabs.
   - `export-and-cleanup-queue`: Account GDPR export bundle assembly and 90-day tombstone pruning.
3. **Sync Conflict Policy:**
   - Server stores monotonic `rev` and millisecond `updatedAt`.
   - Android (`SyncEngine`) defaults to `NEWEST_WINS` with **non-destructive field-level merge** (`mergeJsonNonDestructively`), preserving any non-empty fields on the older side when a field is absent/blank on the newer revision.

---

## 4. Next.js Web Application Parity & Convergence

| Workspace / Module | Next.js Route | Shared Data & Convergence Rule |
|---|---|---|
| Command Center & Today | `/dashboard`, `/today` | Reads the same `goals`, `tasks`, `habits`, `time_blocks`, `meetings` sync collections via authenticated `GET /sync/pull` + optimistic client mutations via `POST /sync/push`. |
| Dev & IT Ops Center | `/devops` | Syncs `devops_github_repos`, `devops_api_requests`, `devops_vlan_plans`, `devops_network_assets`, `devops_network_changes`, `devops_server_hosts`, `devops_secops_items`, `devops_deployments`. **Secrets (`devops_api_envs` secret values, GitHub PATs) stay client-encrypted or KMS-encrypted on server opt-in.** |
| Document Studio & Library | `/documents`, `/library` | Shares `documents` metadata/revisions, `book_progress`, and `sm2_flashcards` so SM-2 intervals reviewed on Android immediately reflect on Web. |
| Opportunity & Experiments | `/opportunities`, `/experiments` | Syncs `opportunities`, `life_experiments`, and `meetings` seamlessly across phone and desktop. |
| Security & Zero-Knowledge Vault | `/settings/security` | **Local Vault secrets remain device-local on Android (`EncryptedSharedPreferences`)**; web client never pulls Android `vault` rows. |
