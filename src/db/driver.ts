/** Minimal async SQL surface so the store is testable on Node and runs on expo-sqlite in the app. */
export interface SqlDriver {
  exec(sql: string): Promise<void>;
  run(sql: string, params?: Array<string | number | null>): Promise<void>;
  all<T = Record<string, unknown>>(sql: string, params?: Array<string | number | null>): Promise<T[]>;
}
