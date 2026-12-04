package com.example.lifeos.data.remote

import android.content.Context
import com.example.lifeos.data.security.SecureStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit

@Serializable
data class OAuthProviderInfo(val id: String, val label: String)

@Serializable
data class AuthSessionResult(
    val requiresMfa: Boolean = false,
    val email: String = "",
    val displayName: String = "",
    val message: String = "",
)

@Serializable
data class QueuedServerOp(
    val id: String,
    val method: String,
    val path: String,
    val bodyJson: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class CloudSessionInfo(
    val id: String,
    val device: String = "Active Session",
    val ip: String = "",
    val createdAt: String = "",
    val lastUsedAt: String = "",
    val current: Boolean = false,
)

class LifeosApiClient(
    private val context: Context,
    private val secureStorage: SecureStorage,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private var pendingMfaToken: String? = null
    private var pendingMfaEmail: String? = null

    fun defaultBaseUrl(): String = "http://10.0.2.2:4000/api/v1"

    fun currentBaseUrl(): String =
        secureStorage.getServerBaseUrl().ifBlank { defaultBaseUrl() }.trimEnd('/')

    fun hasActiveSession(): Boolean =
        secureStorage.getAccessToken().isNotEmpty() || secureStorage.getRefreshToken().isNotEmpty()

    fun sessionEmail(): String = secureStorage.getSessionEmail()

    fun isLocalDevelopmentHost(hostname: String): Boolean {
        if (hostname in listOf("localhost", "10.0.2.2", "127.0.0.1")) return true
        val m = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(hostname) ?: return false
        val nums = m.groupValues.drop(1).mapNotNull { it.toIntOrNull() }
        if (nums.size != 4 || nums.any { it !in 0..255 }) return false
        val (a, b, _, _) = nums
        return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
    }

    fun configureBaseUrl(rawUrl: String): Result<String> {
        val normalized = rawUrl.trim().trimEnd('/')
        val uri = runCatching { URI(normalized) }.getOrElse {
            return Result.failure(IllegalArgumentException("Enter a valid server API URL, including https:// or http://."))
        }
        val scheme = uri.scheme?.lowercase() ?: ""
        val host = uri.host ?: ""
        if (scheme !in listOf("http", "https") || host.isEmpty() || uri.userInfo != null || uri.query != null || uri.fragment != null) {
            return Result.failure(IllegalArgumentException("The API URL must be a plain HTTP(S) base URL without credentials, query, or fragment."))
        }
        if (scheme != "https" && !isLocalDevelopmentHost(host)) {
            return Result.failure(IllegalArgumentException("Use HTTPS for a remote server. Plain HTTP is allowed only for localhost and private LAN addresses."))
        }
        secureStorage.setServerBaseUrl(normalized)
        return Result.success(normalized)
    }

    suspend fun testConnection(candidateUrl: String? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val base = (candidateUrl?.takeIf { it.isNotBlank() } ?: currentBaseUrl()).trim().trimEnd('/')
        val uri = runCatching { URI(base) }.getOrElse {
            return@withContext false to "That is not a valid address. Example: http://192.168.1.20:4000/api/v1"
        }
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host.orEmpty()
        if (scheme !in listOf("http", "https") || host.isBlank()) {
            return@withContext false to "Enter a full URL starting with http:// or https:// (e.g. http://192.168.1.20:4000/api/v1)."
        }
        val portPart = if (uri.port != -1) ":${uri.port}" else ""
        val healthUrl = "$scheme://$host$portPart/health"
        val req = Request.Builder().url(healthUrl).get().build()
        runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@use false to "The server answered ${res.code}, but not as LIFEOS. Check the port in the address."
                }
                val raw = res.body?.string().orEmpty()
                val ok = runCatching {
                    val obj = json.parseToJsonElement(raw).jsonObject
                    (obj["ok"] as? JsonPrimitive)?.content == "true"
                }.getOrDefault(false)
                if (ok) true to "Connected to ${uri.scheme}://${uri.host}$portPart. The server is running."
                else false to "Something answered, but it is not the LIFEOS server. Check the port."
            }
        }.getOrElse {
            val portDisplay = if (uri.port != -1) uri.port.toString() else "4000"
            false to "Could not reach the server. Check that the server is running, on the same Wi-Fi, uses http:// for LAN, and allows port $portDisplay."
        }
    }

    suspend fun login(email: String, password: String): Result<AuthSessionResult> = withContext(Dispatchers.IO) {
        pendingMfaEmail = email.trim()
        postAuth("/auth/login", mapOf("email" to email.trim(), "password" to password))
    }

    suspend fun register(email: String, password: String, displayName: String): Result<AuthSessionResult> = withContext(Dispatchers.IO) {
        postAuth("/auth/register", mapOf("email" to email.trim(), "password" to password, "displayName" to displayName.trim()))
    }

    suspend fun verifyMfa(code: String): Result<AuthSessionResult> = withContext(Dispatchers.IO) {
        val token = pendingMfaToken ?: return@withContext Result.failure(IllegalStateException("MFA challenge expired. Sign in again."))
        val res = postAuth("/auth/login/mfa", mapOf("mfaToken" to token, "code" to code.trim()))
        if (res.isSuccess) {
            pendingMfaToken = null
            pendingMfaEmail = null
        }
        res
    }

    suspend fun fetchOauthProviders(): List<OAuthProviderInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${currentBaseUrl()}/auth/oauth/providers")
                .addHeader("x-client-type", "mobile")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyList()
                val obj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val data = obj["data"]?.jsonObject ?: return@use emptyList()
                val list = data["providers"] ?: return@use emptyList()
                json.decodeFromJsonElement(kotlinx.serialization.builtins.ListSerializer(OAuthProviderInfo.serializer()), list)
            }
        }.getOrDefault(emptyList())
    }

    fun oauthStartUrl(providerId: String): String =
        "${currentBaseUrl()}/auth/oauth/$providerId/start?client=mobile"

    suspend fun exchangeOauthCode(code: String): Result<AuthSessionResult> = withContext(Dispatchers.IO) {
        postAuth("/auth/oauth/exchange", mapOf("code" to code))
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val refresh = secureStorage.getRefreshToken()
        if (refresh.isNotEmpty()) {
            runCatching {
                val payload = json.encodeToString(mapOf("refreshToken" to refresh))
                val req = Request.Builder()
                    .url("${currentBaseUrl()}/auth/logout")
                    .addHeader("x-client-type", "mobile")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                http.newCall(req).execute().close()
            }
        }
        secureStorage.clearSessionTokens()
    }

    suspend fun listActiveSessions(): Result<List<CloudSessionInfo>> {
        return requestJson("GET", "/auth/sessions").map { el ->
            val arr = when (el) {
                is JsonArray -> el.toList()
                is JsonObject -> (el["sessions"] as? JsonArray)?.toList()
                    ?: (el["items"] as? JsonArray)?.toList()
                    ?: emptyList()
                else -> emptyList()
            }
            arr.mapNotNull { item ->
                val obj = item as? JsonObject ?: return@mapNotNull null
                val sid = (obj["id"] as? JsonPrimitive)?.content
                    ?: (obj["_id"] as? JsonPrimitive)?.content
                    ?: return@mapNotNull null
                CloudSessionInfo(
                    id = sid,
                    device = (obj["device"] as? JsonPrimitive)?.content
                        ?: (obj["userAgent"] as? JsonPrimitive)?.content
                        ?: "Active Session",
                    ip = (obj["ip"] as? JsonPrimitive)?.content.orEmpty(),
                    createdAt = (obj["createdAt"] as? JsonPrimitive)?.content.orEmpty(),
                    lastUsedAt = (obj["lastUsedAt"] as? JsonPrimitive)?.content.orEmpty(),
                    current = (obj["current"] as? JsonPrimitive)?.content == "true",
                )
            }
        }
    }

    suspend fun revokeSession(sessionId: String): Result<Unit> {
        return requestJson("DELETE", "/auth/sessions/${sessionId.trim()}").map { Unit }
    }

    suspend fun deleteCloudAccount(): Result<Unit> {
        val primary = requestJson("DELETE", "/account")
        val finalRes = if (primary.isSuccess) primary else requestJson("DELETE", "/auth/account")
        if (finalRes.isSuccess) {
            secureStorage.clearSessionTokens()
        }
        return finalRes.map { Unit }
    }

    private fun postAuth(path: String, fields: Map<String, String>): Result<AuthSessionResult> {
        val base = currentBaseUrl()
        val payload = JsonObject(fields.mapValues { JsonPrimitive(it.value) }).toString()
        val req = Request.Builder()
            .url("$base$path")
            .addHeader("content-type", "application/json")
            .addHeader("x-client-type", "mobile")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                val obj = json.parseToJsonElement(raw).jsonObject
                if (!res.isSuccessful) {
                    val err = obj["error"]?.jsonObject
                    val code = (err?.get("code") as? JsonPrimitive)?.content ?: "REQUEST_FAILED"
                    val msg = (err?.get("message") as? JsonPrimitive)?.content ?: code
                    return@use Result.failure(IllegalStateException(msg))
                }
                val data = obj["data"]?.jsonObject ?: return@use Result.success(AuthSessionResult())
                val reqMfa = (data["requiresMfa"] as? JsonPrimitive)?.content == "true"
                if (reqMfa) {
                    pendingMfaToken = (data["mfaToken"] as? JsonPrimitive)?.content
                    return@use Result.success(AuthSessionResult(requiresMfa = true))
                }
                val at = (data["accessToken"] as? JsonPrimitive)?.content.orEmpty()
                val rt = (data["refreshToken"] as? JsonPrimitive)?.content.orEmpty()
                val userObj = data["user"]?.jsonObject
                val email = (userObj?.get("email") as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                    ?: (data["email"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
                    ?: fields["email"]?.trim()?.takeIf { it.isNotBlank() }
                    ?: pendingMfaEmail?.takeIf { it.isNotBlank() }
                    ?: if (at.isNotEmpty() || rt.isNotEmpty()) "cloud-account" else ""
                val display = (userObj?.get("displayName") as? JsonPrimitive)?.content.orEmpty()
                if (at.isNotEmpty() || rt.isNotEmpty()) secureStorage.saveSessionTokens(at, rt, email)
                Result.success(AuthSessionResult(requiresMfa = false, email = email, displayName = display))
            }
        }.getOrElse {
            Result.failure(IllegalStateException("Cannot reach the server at $base. Open Settings > Server connection and test your connection."))
        }
    }

    suspend fun requestJson(method: String, path: String, bodyJson: String? = null): Result<JsonElement> = withContext(Dispatchers.IO) {
        var token = secureStorage.getAccessToken()
        if (token.isEmpty() && secureStorage.getRefreshToken().isNotEmpty()) {
            if (rotateTokens()) token = secureStorage.getAccessToken()
        }
        if (token.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Sign in to your LIFEOS cloud account in Settings > Account first."))
        }
        val base = currentBaseUrl()
        val firstAttempt = executeAuthorizedRequest(base, method, path, bodyJson, token)
        if (firstAttempt.statusCode == 401 && rotateTokens()) {
            val refreshedToken = secureStorage.getAccessToken()
            if (refreshedToken.isNotEmpty()) {
                return@withContext executeAuthorizedRequest(base, method, path, bodyJson, refreshedToken).result
            }
        }
        firstAttempt.result
    }

    private data class HttpJsonOutcome(val statusCode: Int, val result: Result<JsonElement>)

    private fun executeAuthorizedRequest(
        base: String,
        method: String,
        path: String,
        bodyJson: String?,
        token: String,
    ): HttpJsonOutcome {
        val reqBuilder = Request.Builder()
            .url("$base$path")
            .addHeader("authorization", "Bearer $token")
            .addHeader("content-type", "application/json")
        val media = "application/json; charset=utf-8".toMediaType()
        when (method.uppercase()) {
            "GET" -> reqBuilder.get()
            "POST" -> reqBuilder.post((bodyJson ?: "{}").toRequestBody(media))
            "PATCH" -> reqBuilder.patch((bodyJson ?: "{}").toRequestBody(media))
            "DELETE" -> reqBuilder.delete(bodyJson?.toRequestBody(media))
            else -> reqBuilder.get()
        }
        return runCatching {
            http.newCall(reqBuilder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val err = runCatching {
                        json.parseToJsonElement(raw).jsonObject["error"]?.jsonObject?.get("message")?.let {
                            (it as? JsonPrimitive)?.content
                        }
                    }.getOrNull()
                    return@use HttpJsonOutcome(res.code, Result.failure(IllegalStateException(err ?: "Server error (${res.code})")))
                }
                val parsed = json.parseToJsonElement(raw).jsonObject
                HttpJsonOutcome(res.code, Result.success(parsed["data"] ?: parsed))
            }
        }.getOrElse { err ->
            HttpJsonOutcome(0, Result.failure(err))
        }
    }

    private fun rotateTokens(): Boolean {
        val rt = secureStorage.getRefreshToken()
        if (rt.isEmpty()) return false
        val payload = JsonObject(mapOf("refreshToken" to JsonPrimitive(rt))).toString()
        val req = Request.Builder()
            .url("${currentBaseUrl()}/auth/refresh")
            .addHeader("x-client-type", "mobile")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use false
                val rootObj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val data = rootObj["data"]?.jsonObject ?: rootObj
                val newAt = (data["accessToken"] as? JsonPrimitive)?.content ?: return@use false
                val newRt = (data["refreshToken"] as? JsonPrimitive)?.content ?: rt
                secureStorage.saveSessionTokens(newAt, newRt, secureStorage.getSessionEmail())
                true
            }
        }.getOrDefault(false)
    }

    fun pendingQueueSize(): Int {
        return readOfflineQueue().size
    }

    fun readOfflineQueue(): List<QueuedServerOp> {
        val file = File(context.filesDir, OFFLINE_QUEUE_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<QueuedServerOp>>(file.readText())
        }.getOrDefault(emptyList())
    }

    fun enqueueOfflineOperation(method: String, path: String, bodyJson: String? = null): QueuedServerOp {
        val op = QueuedServerOp(
            id = java.util.UUID.randomUUID().toString(),
            method = method.uppercase(),
            path = path,
            bodyJson = bodyJson,
            createdAt = System.currentTimeMillis(),
        )
        val updated = readOfflineQueue() + op
        writeOfflineQueue(updated)
        return op
    }

    suspend fun flushOfflineQueue(): Int {
        val queue = readOfflineQueue()
        if (queue.isEmpty()) return 0
        val remaining = mutableListOf<QueuedServerOp>()
        var flushed = 0
        for (op in queue) {
            val res = requestJson(op.method, op.path, op.bodyJson)
            if (res.isSuccess) {
                flushed++
            } else {
                remaining += op
            }
        }
        writeOfflineQueue(remaining)
        return flushed
    }

    private fun writeOfflineQueue(ops: List<QueuedServerOp>) {
        val file = File(context.filesDir, OFFLINE_QUEUE_FILE)
        if (ops.isEmpty()) {
            if (file.exists()) file.delete()
        } else {
            file.writeText(json.encodeToString(ops))
        }
    }

    companion object {
        private const val OFFLINE_QUEUE_FILE = "lifeos-offline-queue.json"
    }
}
