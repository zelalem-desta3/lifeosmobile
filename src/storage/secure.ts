
import * as SecureStore from "expo-secure-store";

export async function saveTokens(access: string, refresh: string) {
  await SecureStore.setItemAsync("at", access);
  await SecureStore.setItemAsync("rt", refresh);
}
export async function clearTokens() {
  await SecureStore.deleteItemAsync("at");
  await SecureStore.deleteItemAsync("rt");
}
export async function getAccessToken(): Promise<string | null> {
  return SecureStore.getItemAsync("at");
}
