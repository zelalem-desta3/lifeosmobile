import { describe, expect, it } from "vitest";
import { validateVaultSecret } from "../src/features/vault-rules";

describe("Secure Vault validation", () => {
  it("requires a non-empty secret", () => {
    expect(validateVaultSecret({ account: "", username: "", secret: "  ", note: "" })).toMatch(/required/i);
  });
  it("accepts a small credential", () => {
    expect(validateVaultSecret({ account: "GitHub", username: "zelalem", secret: "AQ.example-secret", note: "personal" })).toBeNull();
  });
  it("rejects values exceeding the secure-storage item budget", () => {
    expect(validateVaultSecret({ account: "", username: "", secret: "x".repeat(1900), note: "" })).toMatch(/too large/i);
  });
});
