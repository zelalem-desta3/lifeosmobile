import { Platform } from "react-native";
import * as Notifications from "expo-notifications";

Notifications.setNotificationHandler({ handleNotification: async () => ({ shouldShowAlert: true, shouldPlaySound: false, shouldSetBadge: false }) });

export async function ensureNotificationPermission(): Promise<boolean> {
  try {
    if (Platform.OS === "android") await Notifications.setNotificationChannelAsync("reminders", { name: "Reminders", importance: Notifications.AndroidImportance.HIGH });
    const cur = await Notifications.getPermissionsAsync();
    if (cur.granted) return true;
    return (await Notifications.requestPermissionsAsync()).granted;
  } catch { return false; }
}

/** Schedules an on-device notification (works with no network). Returns the notification id, or undefined if not permitted. */
export async function scheduleReminder(title: string, fireAt: Date, repeat: "none" | "daily" | "weekly"): Promise<string | undefined> {
  if (!(await ensureNotificationPermission())) return undefined;
  const content = { title: "LIFEOS reminder", body: title, sound: false };
  const trigger = repeat === "daily" ? { hour: fireAt.getHours(), minute: fireAt.getMinutes(), repeats: true as const }
    : repeat === "weekly" ? { weekday: fireAt.getDay() + 1, hour: fireAt.getHours(), minute: fireAt.getMinutes(), repeats: true as const }
    : { date: fireAt };
  return Notifications.scheduleNotificationAsync({ content, trigger: trigger as Notifications.NotificationTriggerInput });
}
export async function cancelReminder(id?: string) { if (id) await Notifications.cancelScheduledNotificationAsync(id).catch(() => undefined); }
