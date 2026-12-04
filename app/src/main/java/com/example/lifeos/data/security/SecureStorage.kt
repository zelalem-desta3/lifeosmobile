package com.example.lifeos.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.lifeos.domain.VaultSecret
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SecureStorage(context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val prefs: SharedPreferences by lazy {
        val appCtx = context.applicationContext
        runCatching {
            val masterKey = MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appCtx,
                "lifeos_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse {
            appCtx.getSharedPreferences("lifeos_secure_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    fun getGeminiApiKey(): String = cleanKey(prefs.getString(KEY_GEMINI_API, "") ?: "")

    fun saveGeminiApiKey(raw: String): Result<String> {
        val cleaned = cleanKey(raw)
        if (!isValidKeyFormat(cleaned)) {
            return Result.failure(IllegalArgumentException("Enter a valid Gemini API key (at least 20 characters, no spaces)."))
        }
        prefs.edit().putString(KEY_GEMINI_API, cleaned).apply()
        return Result.success(cleaned)
    }

    fun clearGeminiApiKey() {
        prefs.edit().remove(KEY_GEMINI_API).apply()
    }

    fun getGeminiModel(): String = prefs.getString(KEY_GEMINI_MODEL, DEFAULT_GEMINI_MODEL) ?: DEFAULT_GEMINI_MODEL

    fun setGeminiModel(model: String) {
        prefs.edit().putString(KEY_GEMINI_MODEL, model).apply()
    }

    fun isAppLockEnabled(): Boolean = prefs.getBoolean(KEY_APP_LOCK, false)

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
    }

    fun isAiConsentAccepted(): Boolean = prefs.getBoolean(KEY_AI_CONSENT, false)

    fun setAiConsentAccepted(accepted: Boolean) {
        prefs.edit().putBoolean(KEY_AI_CONSENT, accepted).apply()
    }

    fun getServerBaseUrl(): String = prefs.getString(KEY_SERVER_URL, "") ?: ""

    fun setServerBaseUrl(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url.trim()).apply()
    }

    fun getAccessToken(): String = prefs.getString(KEY_ACCESS_TOKEN, "") ?: ""

    fun getRefreshToken(): String = prefs.getString(KEY_REFRESH_TOKEN, "") ?: ""

    fun saveSessionTokens(accessToken: String, refreshToken: String, userEmail: String) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putString(KEY_USER_EMAIL, userEmail)
            .apply()
    }

    fun getSessionEmail(): String = prefs.getString(KEY_USER_EMAIL, "") ?: ""

    fun clearSessionTokens() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_EMAIL)
            .apply()
    }

    fun getVaultSecret(id: String): VaultSecret? {
        val raw = prefs.getString("vault_$id", null) ?: return null
        return runCatching { json.decodeFromString<VaultSecret>(raw) }.getOrNull()
    }

    fun saveVaultSecret(id: String, secret: VaultSecret): String? {
        val error = validateVaultSecret(secret)
        if (error != null) return error
        val encoded = json.encodeToString(secret)
        prefs.edit().putString("vault_$id", encoded).apply()
        return null
    }

    fun deleteVaultSecret(id: String) {
        prefs.edit().remove("vault_$id").apply()
    }

    fun validateVaultSecret(secret: VaultSecret): String? {
        if (secret.secret.isBlank()) return "Secret value is required."
        val bytes = json.encodeToString(secret).toByteArray(Charsets.UTF_8).size
        if (bytes > 1800) {
            return "This entry is too large for secure device storage. Split it into smaller entries (maximum approximately 1.8 KB)."
        }
        return null
    }

    fun getProviderApiKey(providerId: String): String {
        if (providerId == "gemini_default") return getGeminiApiKey()
        return cleanKey(prefs.getString("ai_provider_key_$providerId", "") ?: "")
    }

    fun saveProviderApiKey(providerId: String, raw: String): Result<String> {
        if (providerId == "gemini_default") return saveGeminiApiKey(raw)
        val cleaned = cleanKey(raw)
        if (cleaned.length < 8) {
            return Result.failure(IllegalArgumentException("Enter a valid API key (at least 8 characters, no spaces)."))
        }
        prefs.edit().putString("ai_provider_key_$providerId", cleaned).apply()
        return Result.success(cleaned)
    }

    fun clearProviderApiKey(providerId: String) {
        if (providerId == "gemini_default") clearGeminiApiKey()
        else prefs.edit().remove("ai_provider_key_$providerId").apply()
    }

    fun saveIntegrationTokens(accountId: String, accessToken: String, refreshToken: String = "") {
        prefs.edit()
            .putString("int_access_$accountId", accessToken)
            .apply {
                if (refreshToken.isNotBlank()) putString("int_refresh_$accountId", refreshToken)
            }
            .apply()
    }

    fun getIntegrationAccessToken(accountId: String): String =
        prefs.getString("int_access_$accountId", "") ?: ""

    fun getIntegrationRefreshToken(accountId: String): String =
        prefs.getString("int_refresh_$accountId", "") ?: ""

    fun clearIntegrationTokens(accountId: String) {
        prefs.edit()
            .remove("int_access_$accountId")
            .remove("int_refresh_$accountId")
            .apply()
    }

    fun getIntegrationClientId(providerKey: String): String =
        prefs.getString("int_client_id_$providerKey", "") ?: ""

    fun setIntegrationClientId(providerKey: String, clientId: String) {
        prefs.edit().putString("int_client_id_$providerKey", clientId.trim()).apply()
    }

    fun getDevOpsToken(scopeKey: String): String =
        prefs.getString("devops_token_${scopeKey.trim().lowercase()}", "") ?: ""

    fun saveDevOpsToken(scopeKey: String, rawToken: String): Result<String> {
        val cleaned = rawToken.trim()
        if (cleaned.length < 4) {
            return Result.failure(IllegalArgumentException("Token/secret must be at least 4 characters."))
        }
        prefs.edit().putString("devops_token_${scopeKey.trim().lowercase()}", cleaned).apply()
        return Result.success(cleaned)
    }

    fun clearDevOpsToken(scopeKey: String) {
        prefs.edit().remove("devops_token_${scopeKey.trim().lowercase()}").apply()
    }

    fun wipeAllSecrets() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.1-flash-lite"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_AI_CONSENT = "ai_consent_accepted"
        private const val KEY_SERVER_URL = "server_base_url"
        private const val KEY_ACCESS_TOKEN = "server_access_token"
        private const val KEY_REFRESH_TOKEN = "server_refresh_token"
        private const val KEY_USER_EMAIL = "server_user_email"

        fun cleanKey(raw: String): String = raw.trim().replace(Regex("\\s+"), "")

        fun isValidKeyFormat(cleaned: String): Boolean =
            Regex("^[A-Za-z0-9_.~\\-]{20,}$").matches(cleaned)

        fun maskKey(key: String): String {
            if (key.length < 10) return if (key.isEmpty()) "Not set" else "••••"
            return "${key.take(6)}••••${key.takeLast(4)}"
        }
    }
}
