export type ThemeMode = "system" | "light" | "dark" | "classic";
export type Resolved = "light" | "dark" | "classic";

// Preserve the original LIFEOS green appearance as Classic; Dark is a separate neutral charcoal theme.
const classic = {
  bg: "#06100c", surface: "#0d1c15", surface2: "#12271d", line: "#1f3a2c", text: "#e9f6ef", sub: "#bcd5c7", muted: "#8cae9d",
  accent: "#3ee6a0", accentDim: "#16875a", onAccent: "#04130d", warn: "#f2c14e", bad: "#ff7a6b", info: "#7cc7ff",
  card: "#10251a", cardLine: "#28513a", badText: "#ff9b9b", badBg: "#351d25", accentSoft: "#0f2a1f", focusBg: "#173426", warnLine: "#5a4a1b",
  heat0: "#14281f", heat1: "#17583d", heat2: "#1f8a5e", heat3: "#2fc283", heat4: "#3ee6a0",
};
export type Palette = typeof classic;

const dark: Palette = {
  bg: "#0b1017", surface: "#141c26", surface2: "#202b38", line: "#344252", text: "#f2f6fb", sub: "#c5d0dc", muted: "#a4b2c1",
  accent: "#69dcb0", accentDim: "#318b6c", onAccent: "#07150f", warn: "#f4c76b", bad: "#ff8178", info: "#83c8ff",
  card: "#17212d", cardLine: "#3b4b5d", badText: "#ffaaa5", badBg: "#3b2025", accentSoft: "#17372e", focusBg: "#1c302b", warnLine: "#66542b",
  heat0: "#1d2934", heat1: "#285b4b", heat2: "#368a6d", heat3: "#4db58d", heat4: "#69dcb0",
};

const light: Palette = {
  bg: "#f3f8f5", surface: "#ffffff", surface2: "#e7f0eb", line: "#cddbd3", text: "#10231a", sub: "#37503f", muted: "#587265",
  accent: "#0b7a52", accentDim: "#7cc9a6", onAccent: "#ffffff", warn: "#9a6700", bad: "#c4372a", info: "#1a64a8",
  card: "#ffffff", cardLine: "#cddbd3", badText: "#b3261e", badBg: "#fdeceb", accentSoft: "#dcf3e7", focusBg: "#eef8f2", warnLine: "#e0c06a",
  heat0: "#e3ede7", heat1: "#b4e0c9", heat2: "#6fc79c", heat3: "#2fa273", heat4: "#0b7a52",
};

/** Live palette. Mutated in place by applyTheme(); the app root re-mounts when the theme changes so every screen re-reads it. */
export const c: Palette = { ...classic };
let version = 0;
let current: Resolved = "classic";

export function applyTheme(resolved: Resolved): void {
  if (resolved === current && version > 0) return;
  Object.assign(c, resolved === "dark" ? dark : resolved === "classic" ? classic : light);
  current = resolved; version += 1;
}
export const currentTheme = (): Resolved => current;
export function resolveMode(mode: ThemeMode, system: string | null | undefined): Resolved {
  return mode === "system" ? (system === "light" ? "light" : "dark") : mode;
}
export const isThemeMode = (v: unknown): v is ThemeMode => v === "system" || v === "light" || v === "dark" || v === "classic";

/**
 * Module-level style sheets are built once, so they would freeze the first theme.
 * themed() rebuilds them lazily whenever the theme has changed.
 */
export function themed<T extends object>(factory: () => T): T {
  let cache: T | null = null; let seen = -1;
  return new Proxy({} as T, {
    get(_t, prop) {
      if (cache === null || seen !== version) { cache = factory(); seen = version; }
      return (cache as Record<string | symbol, unknown>)[prop];
    },
  });
}

export const heatColors = (): readonly string[] => [c.heat0, c.heat1, c.heat2, c.heat3, c.heat4];
export const radius = { sm: 8, md: 12, lg: 18, pill: 99 };
export const font = { xs: 12, sm: 13.5, md: 15.5, lg: 18, xl: 24, xxl: 30 };
