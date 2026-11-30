import { afterEach, describe, expect, it, vi } from "vitest";
const store = new Map<string, string>();
vi.mock("expo-secure-store", () => ({ getItemAsync: async (k: string) => store.get(k) ?? null, setItemAsync: async (k: string, v: string) => { store.set(k, v); }, deleteItemAsync: async (k: string) => { store.delete(k); } }));
vi.mock("expo-file-system", () => ({ documentDirectory: null }));
vi.mock("react-native", () => ({ Platform: { OS: "android" } }));

describe("server address validation", () => {
  it("allows plain HTTP for localhost, the emulator alias and private LAN addresses", async () => {
    const { configureApiBaseUrl, getApiBaseUrl } = await import("../src/api/client");
    for (const url of ["http://localhost:4000/api/v1", "http://10.0.2.2:4000/api/v1", "http://192.168.43.234:4000/api/v1", "http://10.1.2.3:4000/api/v1", "http://172.20.0.5:4000/api/v1"]) {
      await expect(configureApiBaseUrl(url)).resolves.toBeUndefined();
    }
    await configureApiBaseUrl("http://192.168.43.234:4000/api/v1/");
    expect(await getApiBaseUrl()).toBe("http://192.168.43.234:4000/api/v1");
  });
  it("still requires HTTPS for public hosts and rejects credentials", async () => {
    const { configureApiBaseUrl } = await import("../src/api/client");
    for (const url of ["http://example.com/api/v1", "http://8.8.8.8:4000/api/v1", "http://172.32.0.1:4000/api/v1", "http://192.169.1.1/api/v1"]) {
      await expect(configureApiBaseUrl(url)).rejects.toThrow(/HTTPS/);
    }
    await expect(configureApiBaseUrl("http://300.1.1.1/api/v1")).rejects.toThrow(/valid server API URL/);
    await expect(configureApiBaseUrl("http://user:pw@192.168.1.5:4000/api/v1")).rejects.toThrow(/credentials/);
    await expect(configureApiBaseUrl("https://my-server.example.com/api/v1")).resolves.toBeUndefined();
  });
});

import { testServerConnection } from "../src/api/client";
describe("test connection", () => {
  const realFetch = globalThis.fetch;
  afterEach(() => { globalThis.fetch = realFetch; });
  it("reports success from /health at the server root", async () => {
    let called = "";
    globalThis.fetch = (async (u: string) => { called = u; return { ok: true, status: 200, json: async () => ({ ok: true }) }; }) as never;
    const r = await testServerConnection("http://192.168.43.234:4000/api/v1/");
    expect(called).toBe("http://192.168.43.234:4000/health");
    expect(r.ok).toBe(true);
  });
  it("explains unreachable servers and bad addresses", async () => {
    globalThis.fetch = (async () => { throw new TypeError("Network request failed"); }) as never;
    const r = await testServerConnection("https://192.168.43.234:4000/api/v1");
    expect(r.ok).toBe(false); expect(r.message).toMatch(/same Wi-Fi/); expect(r.message).toMatch(/Firewall/);
    expect((await testServerConnection("nonsense")).ok).toBe(false);
  });
  it("rejects a non-LIFEOS answer", async () => {
    globalThis.fetch = (async () => ({ ok: true, status: 200, json: async () => ({}) })) as never;
    expect((await testServerConnection("http://10.0.0.5:4000/api/v1")).ok).toBe(false);
  });
});

import { mobileLogin, configureApiBaseUrl } from "../src/api/client";
describe("sign-in errors", () => {
  const realFetch = globalThis.fetch;
  afterEach(() => { globalThis.fetch = realFetch; });
  it("names the address when the server cannot be reached", async () => {
    await configureApiBaseUrl("http://192.168.43.234:4000/api/v1");
    globalThis.fetch = (async () => { throw new TypeError("Network request failed"); }) as never;
    await expect(mobileLogin("a@b.co", "x")).rejects.toThrow(/Cannot reach the server at http:\/\/192\.168\.43\.234:4000\/api\/v1/);
  });
  it("shows the server's code and message when it answers with an error", async () => {
    globalThis.fetch = (async () => ({ ok: false, status: 403, json: async () => ({ error: { code: "EMAIL_NOT_VERIFIED", message: "Verify your email first" } }) })) as never;
    await expect(mobileLogin("a@b.co", "x")).rejects.toThrow("EMAIL_NOT_VERIFIED (Verify your email first)");
  });
});

import { parseOauthDeepLink } from "../src/api/client";
describe("social sign-in deep link", () => {
  it("reads the one-time code or the error, and ignores other links", () => {
    expect(parseOauthDeepLink("lifeos://oauth?oauth_code=abc123")).toEqual({ code: "abc123", error: undefined });
    expect(parseOauthDeepLink("lifeos://oauth?oauth_error=OAUTH_DENIED")).toEqual({ code: undefined, error: "OAUTH_DENIED" });
    expect(parseOauthDeepLink("lifeos://goal/1")).toBeNull();
    expect(parseOauthDeepLink("https://evil.example/oauth?oauth_code=x")).toBeNull();
  });
});
