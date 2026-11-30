
import * as FileSystem from "expo-file-system";
import * as SecureStore from "expo-secure-store";
import { mobileApi } from "./client";

interface BeginResult {
  key: string;
  uploadUrl: string;
  method: string;
  headers: Record<string, string>;
  expiresAt: string;
}

export async function uploadFileMobile(
  uri: string,
  filename: string,
  mimeType: string,
  purpose: string,
): Promise<{ key: string; filename: string; contentType: string; sizeBytes: number }> {
  const info = await FileSystem.getInfoAsync(uri);
  if (!info.exists) throw new Error("FILE_MISSING");
  const sizeBytes = info.size ?? 0;

  const begin = await mobileApi.post<BeginResult>("/storage/uploads", {
    purpose,
    filename,
    contentType: mimeType,
    sizeBytes,
  });

  const isLocal = begin.uploadUrl.startsWith("/");
  if (isLocal) {
    const base = (process.env.EXPO_PUBLIC_API_URL ?? "http://localhost:4100/api/v1").replace(/\/api\/v1$/, "");
    const fullUrl = base + begin.uploadUrl + `&exp=${new Date(begin.expiresAt).getTime()}`;
    const token = await SecureStore.getItemAsync("at");
    const res = await FileSystem.uploadAsync(fullUrl, uri, {
      httpMethod: "PUT",
      uploadType: FileSystem.FileSystemUploadType.BINARY_CONTENT,
      headers: { "content-type": mimeType, authorization: `Bearer ${token ?? ""}` },
    });
    if (res.status !== 200) throw new Error(`UPLOAD_FAILED_${res.status}`);
  } else {
    const res = await FileSystem.uploadAsync(begin.uploadUrl, uri, {
      httpMethod: begin.method as any,
      uploadType: FileSystem.FileSystemUploadType.BINARY_CONTENT,
      headers: { ...begin.headers },
    });
    if (res.status < 200 || res.status >= 300) throw new Error(`UPLOAD_FAILED_${res.status}`);
  }

  return mobileApi.post("/storage/uploads/confirm", { key: begin.key });
}
