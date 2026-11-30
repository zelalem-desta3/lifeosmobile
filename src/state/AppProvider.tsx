import { createContext, ReactNode, useCallback, useContext, useEffect, useRef, useState } from "react";
import { ActivityIndicator, Text, useColorScheme, View } from "react-native";
import * as SecureStore from "expo-secure-store";
import { createStore, type Doc, type Store } from "../db/store";
import { openExpoDriver } from "../db/expo-driver";
import { actions } from "../domain/actions";
import { applyTheme, c, isThemeMode, resolveMode, type Resolved, type ThemeMode } from "../ui/theme";
import { configureKeyStorage, loadKey, migrateLegacyApiKey, removeKey, saveKey } from "../lib/api-key";

type Ctx = { store: Store; act: ReturnType<typeof actions> };
const AppCtx = createContext<Ctx | null>(null);
type ThemeCtx = { mode: ThemeMode; resolved: Resolved; setMode: (m: ThemeMode) => void };
const ThemeContext = createContext<ThemeCtx>({ mode: "system", resolved: "dark", setMode: () => undefined });
export const useTheme = () => useContext(ThemeContext);

let boundStore: Store | null = null;

export function AppProvider({ children }: { children: ReactNode }) {
  const [ctx, setCtx] = useState<Ctx | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [mode, setModeState] = useState<ThemeMode>("system");
  const system = useColorScheme();
  const resolved = resolveMode(mode, system);
  applyTheme(resolved);
  useEffect(() => {
    let alive = true;
    (async () => {
      try {
        const store = await createStore(await openExpoDriver());
        boundStore = store;
        configureKeyStorage({
          getItemAsync: (key) => SecureStore.getItemAsync(key),
          setItemAsync: (key, value) => SecureStore.setItemAsync(key, value),
          deleteItemAsync: (key) => SecureStore.deleteItemAsync(key),
        });
        // Move the previous RC's plaintext SQLite key into OS-protected storage before exposing the app.
        await migrateLegacyApiKey(store);
        const saved = await store.getMeta("theme.mode");
        if (alive) { if (isThemeMode(saved)) setModeState(saved); setCtx({ store, act: actions(store) }); }
      } catch (e) { if (alive) setError(e instanceof Error ? e.message : "The local database could not be opened."); }
    })();
    return () => { alive = false; };
  }, []);
  const setMode = useCallback((m: ThemeMode) => { setModeState(m); void boundStore?.setMeta("theme.mode", m); }, []);
  if (error) return <View style={{ flex: 1, backgroundColor: c.bg, padding: 24, justifyContent: "center" }}><Text style={{ color: c.bad, fontSize: 16 }}>LIFEOS could not open its local database: {error}</Text></View>;
  if (!ctx) return <View style={{ flex: 1, backgroundColor: c.bg, alignItems: "center", justifyContent: "center" }}><ActivityIndicator color={c.accent} /></View>;
  return <ThemeContext.Provider value={{ mode, resolved, setMode }}><AppCtx.Provider value={ctx}>{children}</AppCtx.Provider></ThemeContext.Provider>;
}

export function useApp(): Ctx { const v = useContext(AppCtx); if (!v) throw new Error("AppProvider missing"); return v; }

/** Live list of a collection; re-reads whenever anything in it changes. */
export function useCollection<T extends Doc = Doc>(collection: string): { items: T[]; loading: boolean } {
  const { store } = useApp();
  const [items, setItems] = useState<T[]>([]);
  const [loading, setLoading] = useState(true);
  const seq = useRef(0);
  const load = useCallback(async () => { const n = ++seq.current; const rows = (await store.list(collection)) as T[]; if (n === seq.current) { setItems(rows); setLoading(false); } }, [store, collection]);
  useEffect(() => { void load(); return store.subscribe((col) => { if (col === collection) void load(); }); }, [store, collection, load]);
  return { items, loading };
}

/** The Gemini key lives in OS-protected SecureStore so it is saved once without entering SQLite backups. */
export const keyStore = {
  get: async (): Promise<string | null> => (boundStore ? loadKey(boundStore) : null),
  set: async (v: string) => { if (!boundStore) throw new Error("Database not ready"); const r = await saveKey(boundStore, v); if (!r.ok) throw new Error(r.reason); },
  clear: async () => { if (boundStore) await removeKey(boundStore); },
};
