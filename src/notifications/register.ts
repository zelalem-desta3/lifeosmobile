
import * as Notifications from "expo-notifications";
import { Platform } from "react-native";
import { mobileApi } from "../api/client";

export async function registerForPush() {
  const { status: existing } = await Notifications.getPermissionsAsync();
  let status = existing;
  if (status !== "granted") {
    const ask = await Notifications.requestPermissionsAsync();
    status = ask.status;
  }
  if (status !== "granted") return { registered: false };
  const token = (await Notifications.getExpoPushTokenAsync()).data;
  const platform = Platform.OS === "ios" ? "ios" : Platform.OS === "web" ? "web" : "android";
  await mobileApi.post("/devices/register", { token, platform });
  return { registered: true, token };
}
