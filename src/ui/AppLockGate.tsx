import { useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { AppState, Text, View } from "react-native";
import { Btn } from "./kit";
import { c } from "./theme";
import { authenticate, isLockEnabled, shouldRelock } from "../lib/app-lock";

/** Hides the app behind the phone's biometrics/screen lock when the user turned the lock on. */
export function AppLockGate({ children }: { children: ReactNode }) {
  const [state, setState] = useState<"checking" | "locked" | "open">("checking");
  const away = useRef<number | null>(null);
  const prompting = useRef(false);

  const unlock = useCallback(async () => {
    if (prompting.current) return; prompting.current = true;
    try { setState((await authenticate()) ? "open" : "locked"); } finally { prompting.current = false; }
  }, []);

  useEffect(() => { void isLockEnabled().then((on) => (on ? void unlock() : setState("open"))); }, [unlock]);
  useEffect(() => {
    const sub = AppState.addEventListener("change", (next) => {
      if (next === "background") away.current = Date.now();
      if (next === "active") {
        const was = away.current; away.current = null;
        if (shouldRelock(was, Date.now())) void isLockEnabled().then((on) => { if (on) { setState("locked"); void unlock(); } });
      }
    });
    return () => sub.remove();
  }, [unlock]);

  // The app (and its navigator) always mounts once, right away. When locked, an opaque cover sits on top
  // instead of swapping the whole tree, so the navigator is never re-created and touch handling stays stable.
  return <View style={{ flex: 1 }}>
    {children}
    {state !== "open" ? <View style={{ position: "absolute", top: 0, right: 0, bottom: 0, left: 0, backgroundColor: c.bg, alignItems: "center", justifyContent: "center", padding: 24, gap: 14 }}>
      {state === "locked" ? <><Text style={{ color: c.text, fontSize: 22, fontWeight: "800" }}>LIFEOS is locked</Text><Btn label="Unlock" onPress={() => void unlock()} /></> : null}
    </View> : null}
  </View>;
}
