import { describe, expect, it } from "vitest";
import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";

const walk = (d: string): string[] => readdirSync(d).flatMap((n) => { const p = join(d, n); return statSync(p).isDirectory() ? walk(p) : p.endsWith(".tsx") ? [p] : []; });

describe("React Native text rules", () => {
  it("has no literal space between JSX elements on one line (crashes: 'Text strings must be rendered within a <Text>')", () => {
    const bad: string[] = [];
    for (const f of [...walk("app"), ...walk("src")]) {
      readFileSync(f, "utf8").split("\n").forEach((line, i) => { if (/(\/>|\})\s+(\{|<[A-Z])/.test(line.replace(/^\s+/, "")) && /\/>\s+[{<]/.test(line)) bad.push(`${f}:${i + 1}`); });
    }
    expect(bad).toEqual([]);
  });
});
