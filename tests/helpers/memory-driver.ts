import { createRequire } from "node:module";
import type { SqlDriver } from "../../src/db/driver";

// node:sqlite (Node 22+) is loaded via require because Vite does not recognise it as a builtin.
const require = createRequire(import.meta.url);
type Params = Array<string | number | null>;

export function memoryDriver(): SqlDriver {
  const { DatabaseSync } = require("node:sqlite") as { DatabaseSync: new (p: string) => { exec(s: string): void; prepare(s: string): { run(...a: Params): unknown; all(...a: Params): unknown[] } } };
  const db = new DatabaseSync(":memory:");
  return {
    exec: async (sql) => { db.exec(sql); },
    run: async (sql, params = []) => { db.prepare(sql).run(...params); },
    all: async <T,>(sql: string, params: Params = []) => db.prepare(sql).all(...params) as T[],
  };
}
