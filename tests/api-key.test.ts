import { beforeEach, describe, expect, it } from "vitest";
import { createStore } from "../src/db/store";
import { cleanKey, configureKeyStorage, isPlausibleKey, loadKey, maskKey, migrateLegacyApiKey, removeKey, saveKey } from "../src/lib/api-key";
import { memoryDriver } from "./helpers/memory-driver";

const KEY = "AIzaSyDUMMYKEY_1234567890abcdefghijk";
const secure = new Map<string, string>();
const adapter = {
  getItemAsync: async (key: string) => secure.get(key) ?? null,
  setItemAsync: async (key: string, value: string) => { secure.set(key, value); },
  deleteItemAsync: async (key: string) => { secure.delete(key); },
};

beforeEach(() => { secure.clear(); configureKeyStorage(adapter); });

describe("Gemini key in OS-protected storage", () => {
  it("saves once and survives store recreation without putting the key in SQLite", async () => {
    const driver = memoryDriver(); const a = await createStore(driver);
    expect(await loadKey(a)).toBeNull();
    expect(await saveKey(a, KEY)).toEqual({ ok: true });
    const b = await createStore(driver);
    expect(await loadKey(b)).toBe(KEY);
    expect(JSON.stringify(await b.exportAll())).not.toContain(KEY);
  });
  it("cleans pasted whitespace and quotes", () => {
    expect(cleanKey(`  "${KEY}"\n`)).toBe(KEY);
    expect(cleanKey("AIza Sy 123")).toBe("AIzaSy123");
  });
  it("rejects empty or obviously wrong keys without overwriting the saved one", async () => {
    const s = await createStore(memoryDriver()); await saveKey(s, KEY);
    expect((await saveKey(s, "  ")).ok).toBe(false);
    expect((await saveKey(s, "short")).ok).toBe(false);
    expect((await saveKey(s, "has spaces!!and$ymbols-----------")).ok).toBe(false);
    expect(await loadKey(s)).toBe(KEY);
  });
  it("replaces the key only when a new valid one is saved", async () => {
    const s = await createStore(memoryDriver()); await saveKey(s, KEY);
    const next = "AIzaSyANOTHER_0987654321zyxwvutsrq"; await saveKey(s, next);
    expect(await loadKey(s)).toBe(next);
  });
  it("migrates a legacy plaintext SQLite key and clears its old location", async () => {
    const s = await createStore(memoryDriver()); await s.setMeta("gemini.api_key", KEY);
    await migrateLegacyApiKey(s);
    expect(await loadKey(s)).toBe(KEY);
    expect(await s.getMeta("gemini.api_key")).toBe("");
    expect(JSON.stringify(await s.exportAll())).not.toContain(KEY);
  });
  it("remove clears protected storage and the legacy meta key", async () => {
    const s = await createStore(memoryDriver()); await saveKey(s, KEY); await removeKey(s);
    expect(await loadKey(s)).toBeNull();
  });
  it("masks the key and accepts Gemini AQ. shaped keys", () => {
    expect(maskKey(KEY)).toMatch(/^AIza•+hijk$/);
    expect(maskKey(KEY)).not.toContain("SyDUMMY");
    expect(isPlausibleKey(KEY)).toBe(true);
    expect(isPlausibleKey("AQ.abcdefghijklmnopqrstuvwxyz_1234567890~xyz")).toBe(true);
    expect(isPlausibleKey("short")).toBe(false);
    expect(isPlausibleKey("this-is-not-a-valid-key-$$$$$$$$$$$$")).toBe(false);
  });
});
