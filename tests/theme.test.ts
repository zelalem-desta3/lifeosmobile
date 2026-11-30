import { describe, expect, it } from "vitest";
import { applyTheme, c, currentTheme, heatColors, isThemeMode, resolveMode, themed } from "../src/ui/theme";

describe("theme", () => {
  it("resolves system, light and dark while preserving classic as a manual theme", () => {
    expect(resolveMode("system", "light")).toBe("light");
    expect(resolveMode("system", "dark")).toBe("dark");
    expect(resolveMode("system", null)).toBe("dark");
    expect(resolveMode("light", "dark")).toBe("light");
    expect(resolveMode("dark", "light")).toBe("dark");
    expect(resolveMode("classic", "light")).toBe("classic");
  });
  it("validates stored modes", () => {
    expect(isThemeMode("light")).toBe(true);
    expect(isThemeMode("classic")).toBe(true);
    expect(isThemeMode("sepia")).toBe(false);
    expect(isThemeMode(undefined)).toBe(false);
  });
  it("switches the live palette and rebuilds themed styles", () => {
    applyTheme("dark");
    const styles = themed(() => ({ box: { backgroundColor: c.bg, color: c.text } }));
    const darkBg = styles.box.backgroundColor;
    applyTheme("light");
    expect(currentTheme()).toBe("light");
    expect(styles.box.backgroundColor).not.toBe(darkBg);
    expect(styles.box.backgroundColor).toBe(c.bg);
    applyTheme("dark");
    expect(styles.box.backgroundColor).toBe(darkBg);
  });
  it("gives readable contrast: text differs strongly from background in both themes", () => {
    const lum = (hex: string) => { const n = parseInt(hex.slice(1), 16); const ch = [n >> 16, (n >> 8) & 255, n & 255].map((v) => { const s = v / 255; return s <= 0.03928 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4; }); return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2]; };
    const ratio = (a: string, b: string) => { const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05); };
    for (const mode of ["dark", "light", "classic"] as const) {
      applyTheme(mode);
      expect(ratio(c.text, c.bg)).toBeGreaterThan(7);
      expect(ratio(c.text, c.surface)).toBeGreaterThan(7);
      expect(ratio(c.muted, c.bg)).toBeGreaterThan(4.5);
      expect(ratio(c.muted, c.surface)).toBeGreaterThan(4.5);
      expect(ratio(c.accent, c.bg)).toBeGreaterThan(4.5);
      expect(ratio(c.onAccent, c.accent)).toBeGreaterThan(4.5);
      expect(ratio(c.badText, c.badBg)).toBeGreaterThan(4.5);
    }
    applyTheme("classic");
  });
  it("has five heat colors", () => { expect(heatColors()).toHaveLength(5); });
});
