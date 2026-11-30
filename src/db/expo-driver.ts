import * as SQLite from "expo-sqlite";
import type { SqlDriver } from "./driver";

export async function openExpoDriver(name = "lifeos.db"): Promise<SqlDriver> {
  const db = await SQLite.openDatabaseAsync(name);
  await db.execAsync("PRAGMA journal_mode = WAL;");
  return {
    exec: (sql) => db.execAsync(sql),
    run: async (sql, params = []) => { await db.runAsync(sql, params); },
    all: <T,>(sql: string, params: Array<string | number | null> = []) => db.getAllAsync<T>(sql, params),
  };
}
