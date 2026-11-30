import type { SqlDriver } from "./driver";

/**
 * Local-first document store. Every record carries the metadata a later Atlas sync needs:
 *  - rev: bumped on every local change
 *  - dirty: 1 until a sync marks it as uploaded
 *  - deleted_at: tombstone (rows are never physically deleted until synced)
 */
export type Doc = { id: string; createdAt: number; updatedAt: number; [key: string]: unknown };
export type NewDoc = { id?: string; [key: string]: unknown };
type Row = { id: string; collection: string; data: string; created_at: number; updated_at: number; deleted_at: number | null; dirty: number; rev: number };

export type Store = Awaited<ReturnType<typeof createStore>>;

export function newId(now = Date.now()): string {
  const rand = Array.from({ length: 12 }, () => Math.floor(Math.random() * 36).toString(36)).join("");
  return `${now.toString(36)}${rand}`;
}

export async function createStore(driver: SqlDriver, clock: () => number = Date.now) {
  await driver.exec(`
    CREATE TABLE IF NOT EXISTS records (
      id TEXT PRIMARY KEY NOT NULL, collection TEXT NOT NULL, data TEXT NOT NULL,
      created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, deleted_at INTEGER,
      dirty INTEGER NOT NULL DEFAULT 1, synced_at INTEGER, rev INTEGER NOT NULL DEFAULT 1
    );
    CREATE INDEX IF NOT EXISTS idx_records_collection ON records (collection, deleted_at, updated_at);
    CREATE INDEX IF NOT EXISTS idx_records_dirty ON records (dirty);
    CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL);
  `);
  const listeners = new Set<(collection: string) => void>();
  const emit = (c: string) => listeners.forEach((fn) => fn(c));
  const toDoc = (r: Row): Doc => ({ ...(JSON.parse(r.data) as object), id: r.id, createdAt: r.created_at, updatedAt: r.updated_at });

  return {
    subscribe(fn: (collection: string) => void) { listeners.add(fn); return () => { listeners.delete(fn); }; },

    /** Insert or fully replace a document. Returns the stored document. */
    async put<T extends NewDoc>(collection: string, doc: T): Promise<Doc & T> {
      const now = clock();
      const id = doc.id ?? newId(now);
      const existing = await driver.all<Row>("SELECT * FROM records WHERE collection = ? AND id = ?", [collection, id]);
      const { id: _drop, createdAt: _c, updatedAt: _u, ...data } = doc as Record<string, unknown>;
      void _drop; void _c; void _u;
      const json = JSON.stringify(data);
      const prev = existing[0];
      if (prev) {
        await driver.run("UPDATE records SET data = ?, updated_at = ?, deleted_at = NULL, dirty = 1, rev = rev + 1 WHERE collection = ? AND id = ?", [json, now, collection, id]);
      } else {
        await driver.run("INSERT INTO records (id, collection, data, created_at, updated_at, dirty, rev) VALUES (?, ?, ?, ?, ?, 1, 1)", [id, collection, json, now, now]);
      }
      emit(collection);
      return { ...(data as object), id, createdAt: prev?.created_at ?? now, updatedAt: now } as Doc & T;
    },

    /** Shallow-merge changes into an existing document. */
    async patch(collection: string, id: string, changes: Record<string, unknown>): Promise<Doc | undefined> {
      const rows = await driver.all<Row>("SELECT * FROM records WHERE collection = ? AND id = ? AND deleted_at IS NULL", [collection, id]);
      const row = rows[0];
      if (!row) return undefined;
      const { id: _i, createdAt: _c, updatedAt: _u, ...current } = toDoc(row);
      void _i; void _c; void _u;
      return this.put(collection, { ...current, ...changes, id });
    },

    async get(collection: string, id: string): Promise<Doc | undefined> {
      const rows = await driver.all<Row>("SELECT * FROM records WHERE collection = ? AND id = ? AND deleted_at IS NULL", [collection, id]);
      return rows[0] ? toDoc(rows[0]) : undefined;
    },

    async list(collection: string): Promise<Doc[]> {
      const rows = await driver.all<Row>("SELECT * FROM records WHERE collection = ? AND deleted_at IS NULL ORDER BY updated_at DESC", [collection]);
      return rows.map(toDoc);
    },

    async remove(collection: string, id: string): Promise<void> {
      await driver.run("UPDATE records SET deleted_at = ?, updated_at = ?, dirty = 1, rev = rev + 1 WHERE collection = ? AND id = ? AND deleted_at IS NULL", [clock(), clock(), collection, id]);
      emit(collection);
    },

    async count(collection: string): Promise<number> {
      const rows = await driver.all<{ n: number }>("SELECT COUNT(*) AS n FROM records WHERE collection = ? AND deleted_at IS NULL", [collection]);
      return rows[0]?.n ?? 0;
    },

    /** Everything that still has to be uploaded (including tombstones)  -  the future sync outbox. */
    async dirty(limit = 200): Promise<Array<{ collection: string; id: string; rev: number; deleted: boolean; data: unknown; updatedAt: number }>> {
      const rows = await driver.all<Row>("SELECT * FROM records WHERE dirty = 1 ORDER BY updated_at ASC LIMIT ?", [limit]);
      return rows.map((r) => ({ collection: r.collection, id: r.id, rev: r.rev, deleted: r.deleted_at !== null, data: JSON.parse(r.data), updatedAt: r.updated_at }));
    },
    async pendingCount(): Promise<number> {
      const rows = await driver.all<{ n: number }>("SELECT COUNT(*) AS n FROM records WHERE dirty = 1");
      return rows[0]?.n ?? 0;
    },
    /** Marks rows uploaded only if they were not edited again since (rev match). */
    async markSynced(items: Array<{ collection: string; id: string; rev: number }>, at = clock()): Promise<void> {
      for (const i of items) await driver.run("UPDATE records SET dirty = 0, synced_at = ? WHERE collection = ? AND id = ? AND rev = ?", [at, i.collection, i.id, i.rev]);
    },

    async getMeta(key: string): Promise<string | undefined> {
      const rows = await driver.all<{ value: string }>("SELECT value FROM meta WHERE key = ?", [key]);
      return rows[0]?.value;
    },
    async setMeta(key: string, value: string): Promise<void> {
      await driver.run("INSERT INTO meta (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value", [key, value]);
    },

    /** Full backup (live records only) as JSON-able rows. */
    async exportAll(): Promise<Array<{ collection: string; id: string; createdAt: number; updatedAt: number; data: unknown }>> {
      const rows = await driver.all<Row>("SELECT * FROM records WHERE deleted_at IS NULL ORDER BY collection, created_at");
      return rows.map((r) => ({ collection: r.collection, id: r.id, createdAt: r.created_at, updatedAt: r.updated_at, data: JSON.parse(r.data) }));
    },
    /** Restores a backup. Existing ids are overwritten only if the backup copy is newer. */
    async importAll(rows: Array<{ collection: string; id: string; createdAt: number; updatedAt: number; data: unknown }>): Promise<number> {
      let n = 0;
      for (const r of rows) {
        if (!r || typeof r.collection !== "string" || typeof r.id !== "string" || typeof r.data !== "object" || r.data === null) continue;
        const cur = await driver.all<Row>("SELECT updated_at FROM records WHERE collection = ? AND id = ?", [r.collection, r.id]);
        if (cur[0] && cur[0].updated_at >= r.updatedAt) continue;
        const json = JSON.stringify(r.data);
        if (cur[0]) await driver.run("UPDATE records SET data = ?, updated_at = ?, deleted_at = NULL, dirty = 1, rev = rev + 1 WHERE collection = ? AND id = ?", [json, r.updatedAt, r.collection, r.id]);
        else await driver.run("INSERT INTO records (id, collection, data, created_at, updated_at, dirty, rev) VALUES (?, ?, ?, ?, ?, 1, 1)", [r.id, r.collection, json, r.createdAt, r.updatedAt]);
        emit(r.collection); n += 1;
      }
      return n;
    },
  };
}
