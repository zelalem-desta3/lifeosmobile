package com.example.lifeos.data.remote

import android.util.Base64
import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.domain.integrations.ConnectedAccountRecord
import com.example.lifeos.domain.integrations.EmailIntelligenceEngine
import com.example.lifeos.domain.integrations.EmailMessageRecord
import com.example.lifeos.domain.integrations.ExternalCalendarEvent
import com.example.lifeos.domain.integrations.IntegrationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PkceOAuthSession(
    val provider: IntegrationProvider,
    val state: String,
    val codeVerifier: String,
    val codeChallenge: String,
    val authorizeUrl: String,
    val redirectUri: String,
    val scopes: List<String>,
)

data class ProviderFetchResult(
    val emails: List<EmailMessageRecord> = emptyList(),
    val events: List<ExternalCalendarEvent> = emptyList(),
    val nextCursor: String = "",
    val errorMessage: String? = null,
)

/**
 * Pure AndroidX + OkHttp OAuth 2.0 PKCE + Gmail / Google Calendar / Microsoft Graph client.
 * Zero Google Play Services dependencies; tokens remain exclusively in EncryptedSharedPreferences.
 */
class ExternalIntegrationsClient(
    private val secureStorage: SecureStorage,
    private val gmailApiBase: String = "https://gmail.googleapis.com/gmail/v1",
    private val googleCalendarApiBase: String = "https://www.googleapis.com/calendar/v3",
    private val googleTokenUrl: String = "https://oauth2.googleapis.com/token",
    private val googleRevokeUrl: String = "https://oauth2.googleapis.com/revoke",
    private val microsoftGraphBase: String = "https://graph.microsoft.com/v1.0",
    private val microsoftTokenUrl: String = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun defaultScopesFor(provider: IntegrationProvider): List<String> = when (provider) {
        IntegrationProvider.GMAIL -> listOf(
            "https://www.googleapis.com/auth/gmail.readonly",
            "https://www.googleapis.com/auth/gmail.compose",
        )
        IntegrationProvider.GOOGLE_CALENDAR -> listOf(
            "https://www.googleapis.com/auth/calendar.readonly",
        )
        IntegrationProvider.MICROSOFT_OUTLOOK -> listOf(
            "offline_access",
            "User.Read",
            "Mail.Read",
            "Calendars.Read",
        )
        IntegrationProvider.MICROSOFT_CALENDAR -> listOf(
            "offline_access",
            "User.Read",
            "Calendars.Read",
        )
    }

    fun startPkceAuthSession(
        provider: IntegrationProvider,
        clientId: String,
        redirectUri: String = "lifeos://oauth/integration",
    ): PkceOAuthSession {
        val random = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val verifier = Base64.encodeToString(random, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val state = UUID.randomUUID().toString()
        val scopes = defaultScopesFor(provider)
        val encScope = URLEncoder.encode(scopes.joinToString(" "), "UTF-8")
        val encRedirect = URLEncoder.encode(redirectUri, "UTF-8")
        val encClient = URLEncoder.encode(clientId.trim(), "UTF-8")

        val baseAuthUrl = when (provider) {
            IntegrationProvider.GMAIL, IntegrationProvider.GOOGLE_CALENDAR ->
                "https://accounts.google.com/o/oauth2/v2/auth?response_type=code&access_type=offline&prompt=consent"
            IntegrationProvider.MICROSOFT_OUTLOOK, IntegrationProvider.MICROSOFT_CALENDAR ->
                "https://login.microsoftonline.com/common/oauth2/v2.0/authorize?response_type=code"
        }
        val fullUrl = "$baseAuthUrl&client_id=$encClient&redirect_uri=$encRedirect&scope=$encScope&state=$state&code_challenge=$challenge&code_challenge_method=S256"
        return PkceOAuthSession(
            provider = provider,
            state = state,
            codeVerifier = verifier,
            codeChallenge = challenge,
            authorizeUrl = fullUrl,
            redirectUri = redirectUri,
            scopes = scopes,
        )
    }

    suspend fun exchangeAuthorizationCode(
        session: PkceOAuthSession,
        clientId: String,
        authCode: String,
        accountId: String,
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val tokenEndpoint = when (session.provider) {
            IntegrationProvider.GMAIL, IntegrationProvider.GOOGLE_CALENDAR -> googleTokenUrl
            IntegrationProvider.MICROSOFT_OUTLOOK, IntegrationProvider.MICROSOFT_CALENDAR -> microsoftTokenUrl
        }
        val body = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId.trim())
            .add("code", authCode.trim())
            .add("code_verifier", session.codeVerifier)
            .add("redirect_uri", session.redirectUri)
            .build()
        val req = Request.Builder().url(tokenEndpoint).post(body).build()
        runCatching {
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException("OAuth token exchange failed (${res.code})")
                val obj = json.parseToJsonElement(raw).jsonObject
                val access = obj["access_token"]?.jsonPrimitive?.content.orEmpty()
                val refresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                if (access.isBlank()) throw IllegalStateException("OAuth provider did not return an access token.")
                secureStorage.saveIntegrationTokens(accountId, access, refresh)
                access to refresh
            }
        }
    }

    suspend fun revokeAccountTokens(account: ConnectedAccountRecord): Unit = withContext(Dispatchers.IO) {
        val access = secureStorage.getIntegrationAccessToken(account.id)
        if (access.isNotBlank() && (account.provider == IntegrationProvider.GMAIL || account.provider == IntegrationProvider.GOOGLE_CALENDAR)) {
            runCatching {
                val form = FormBody.Builder().add("token", access).build()
                http.newCall(Request.Builder().url(googleRevokeUrl).post(form).build()).execute().close()
            }
        }
        secureStorage.clearIntegrationTokens(account.id)
    }

    suspend fun fetchAccountUpdates(
        account: ConnectedAccountRecord,
        maxItems: Int = 15,
    ): ProviderFetchResult = withContext(Dispatchers.IO) {
        val accessToken = secureStorage.getIntegrationAccessToken(account.id)
        if (accessToken.isBlank()) {
            return@withContext ProviderFetchResult(errorMessage = "OAuth token not set for ${account.email}. Re-authorize to sync live messages.")
        }
        when (account.provider) {
            IntegrationProvider.GMAIL -> fetchGmailMessages(account, accessToken, maxItems)
            IntegrationProvider.GOOGLE_CALENDAR -> fetchGoogleCalendarEvents(account, accessToken, maxItems)
            IntegrationProvider.MICROSOFT_OUTLOOK -> {
                val emails = fetchOutlookMessages(account, accessToken, maxItems)
                val events = fetchMicrosoftCalendarEvents(account, accessToken, maxItems)
                ProviderFetchResult(
                    emails = emails.emails,
                    events = events.events,
                    nextCursor = emails.nextCursor.ifBlank { events.nextCursor },
                    errorMessage = emails.errorMessage ?: events.errorMessage,
                )
            }
            IntegrationProvider.MICROSOFT_CALENDAR -> fetchMicrosoftCalendarEvents(account, accessToken, maxItems)
        }
    }

    private fun fetchGmailMessages(
        account: ConnectedAccountRecord,
        accessToken: String,
        maxItems: Int,
    ): ProviderFetchResult {
        val pageQ = if (account.lastCursor.isNotBlank()) "&pageToken=${URLEncoder.encode(account.lastCursor, "UTF-8")}" else ""
        val listReq = Request.Builder()
            .url("$gmailApiBase/users/me/messages?maxResults=$maxItems$pageQ")
            .addHeader("authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            http.newCall(listReq).execute().use { res ->
                if (!res.isSuccessful) return@use ProviderFetchResult(errorMessage = "Gmail API returned HTTP ${res.code}")
                val listObj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val nextToken = listObj["nextPageToken"]?.jsonPrimitive?.content.orEmpty()
                val refs = listObj["messages"]?.jsonArray ?: JsonArray(emptyList())
                val parsed = mutableListOf<EmailMessageRecord>()
                for (ref in refs.take(maxItems)) {
                    val msgId = ref.jsonObject["id"]?.jsonPrimitive?.content ?: continue
                    val detailReq = Request.Builder()
                        .url("$gmailApiBase/users/me/messages/$msgId?format=full")
                        .addHeader("authorization", "Bearer $accessToken")
                        .get()
                        .build()
                    runCatching {
                        http.newCall(detailReq).execute().use { detailRes ->
                            if (!detailRes.isSuccessful) return@use
                            val msgObj = json.parseToJsonElement(detailRes.body?.string().orEmpty()).jsonObject
                            val payload = msgObj["payload"]?.jsonObject
                            val headers = payload?.get("headers")?.jsonArray.orEmpty()
                            fun hVal(name: String): String = headers.firstOrNull {
                                it.jsonObject["name"]?.jsonPrimitive?.content.equals(name, ignoreCase = true)
                            }?.jsonObject?.get("value")?.jsonPrimitive?.content.orEmpty()

                            val fromRaw = hVal("From")
                            val senderName = fromRaw.substringBefore("<").trim().trim('"')
                            val senderEmail = Regex("<([^>]+)>").find(fromRaw)?.groupValues?.get(1) ?: fromRaw.trim()
                            val subject = hVal("Subject").ifBlank { "(No Subject)" }
                            val to = hVal("To")
                            val snippet = msgObj["snippet"]?.jsonPrimitive?.content.orEmpty()
                            val internalDate = msgObj["internalDate"]?.jsonPrimitive?.content?.toLongOrNull() ?: System.currentTimeMillis()
                            val labels = msgObj["labelIds"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }.orEmpty()
                            val attachments = payload?.get("parts")?.jsonArray.orEmpty().mapNotNull { part ->
                                part.jsonObject["filename"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                            }
                            parsed += EmailIntelligenceEngine.analyzeEmail(
                                EmailMessageRecord(
                                    id = "gm_${account.id}_$msgId",
                                    accountId = account.id,
                                    externalMessageId = msgId,
                                    provider = IntegrationProvider.GMAIL,
                                    senderName = senderName,
                                    senderEmail = senderEmail.ifBlank { account.email },
                                    recipients = to,
                                    subject = subject,
                                    snippet = snippet,
                                    bodyPreview = snippet,
                                    receivedAt = internalDate,
                                    isUnread = "UNREAD" in labels,
                                    attachmentNames = attachments,
                                ),
                            )
                        }
                    }
                }
                ProviderFetchResult(emails = parsed, nextCursor = nextToken)
            }
        }.getOrElse { ProviderFetchResult(errorMessage = it.message ?: "Gmail sync failed") }
    }

    private fun fetchGoogleCalendarEvents(
        account: ConnectedAccountRecord,
        accessToken: String,
        maxItems: Int,
    ): ProviderFetchResult {
        val nowIso = Instant.now().toString()
        val req = Request.Builder()
            .url("$googleCalendarApiBase/calendars/primary/events?maxResults=$maxItems&singleEvents=true&orderBy=startTime&timeMin=${URLEncoder.encode(nowIso, "UTF-8")}")
            .addHeader("authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use ProviderFetchResult(errorMessage = "Google Calendar returned HTTP ${res.code}")
                val obj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val items = obj["items"]?.jsonArray ?: JsonArray(emptyList())
                val events = items.mapNotNull { el ->
                    val ev = el.jsonObject
                    val evId = ev["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val startObj = ev["start"]?.jsonObject
                    val endObj = ev["end"]?.jsonObject
                    val startStr = startObj?.get("dateTime")?.jsonPrimitive?.content
                        ?: startObj?.get("date")?.jsonPrimitive?.content?.let { "${it}T09:00:00Z" }
                        ?: return@mapNotNull null
                    val endStr = endObj?.get("dateTime")?.jsonPrimitive?.content
                        ?: endObj?.get("date")?.jsonPrimitive?.content?.let { "${it}T10:00:00Z" }
                        ?: startStr
                    val startMs = runCatching { Instant.parse(startStr).toEpochMilli() }.getOrElse { System.currentTimeMillis() }
                    val endMs = runCatching { Instant.parse(endStr).toEpochMilli() }.getOrElse { startMs + 3_600_000L }
                    val dateKey = Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                    ExternalCalendarEvent(
                        id = "gcal_${account.id}_$evId",
                        accountId = account.id,
                        externalEventId = evId,
                        provider = IntegrationProvider.GOOGLE_CALENDAR,
                        title = ev["summary"]?.jsonPrimitive?.content ?: "Calendar Event",
                        startMillis = startMs,
                        endMillis = endMs,
                        dateKey = dateKey,
                        location = ev["location"]?.jsonPrimitive?.content.orEmpty(),
                        description = ev["description"]?.jsonPrimitive?.content.orEmpty(),
                    )
                }
                ProviderFetchResult(events = events)
            }
        }.getOrElse { ProviderFetchResult(errorMessage = it.message ?: "Google Calendar sync failed") }
    }

    private fun fetchOutlookMessages(
        account: ConnectedAccountRecord,
        accessToken: String,
        maxItems: Int,
    ): ProviderFetchResult {
        val req = Request.Builder()
            .url("$microsoftGraphBase/me/messages?\$top=$maxItems&\$orderby=receivedDateTime%20desc")
            .addHeader("authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use ProviderFetchResult(errorMessage = "Microsoft Graph Mail returned HTTP ${res.code}")
                val root = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val nextLink = root["@odata.nextLink"]?.jsonPrimitive?.content.orEmpty()
                val arr = root["value"]?.jsonArray ?: JsonArray(emptyList())
                val emails = arr.mapNotNull { el ->
                    val m = el.jsonObject
                    val msgId = m["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val fromAddr = m["from"]?.jsonObject?.get("emailAddress")?.jsonObject
                    val senderName = fromAddr?.get("name")?.jsonPrimitive?.content.orEmpty()
                    val senderEmail = fromAddr?.get("address")?.jsonPrimitive?.content.orEmpty()
                    val subject = m["subject"]?.jsonPrimitive?.content ?: "(No Subject)"
                    val preview = m["bodyPreview"]?.jsonPrimitive?.content.orEmpty()
                    val receivedMs = m["receivedDateTime"]?.jsonPrimitive?.content
                        ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
                        ?: System.currentTimeMillis()
                    val isRead = m["isRead"]?.jsonPrimitive?.content == "true"
                    val hasAtt = m["hasAttachments"]?.jsonPrimitive?.content == "true"
                    EmailIntelligenceEngine.analyzeEmail(
                        EmailMessageRecord(
                            id = "ms_${account.id}_$msgId",
                            accountId = account.id,
                            externalMessageId = msgId,
                            provider = IntegrationProvider.MICROSOFT_OUTLOOK,
                            senderName = senderName,
                            senderEmail = senderEmail.ifBlank { account.email },
                            subject = subject,
                            snippet = preview,
                            bodyPreview = preview,
                            receivedAt = receivedMs,
                            isUnread = !isRead,
                            attachmentNames = if (hasAtt) listOf("Attachment") else emptyList(),
                        ),
                    )
                }
                ProviderFetchResult(emails = emails, nextCursor = nextLink)
            }
        }.getOrElse { ProviderFetchResult(errorMessage = it.message ?: "Outlook sync failed") }
    }

    private fun fetchMicrosoftCalendarEvents(
        account: ConnectedAccountRecord,
        accessToken: String,
        maxItems: Int,
    ): ProviderFetchResult {
        val req = Request.Builder()
            .url("$microsoftGraphBase/me/events?\$top=$maxItems")
            .addHeader("authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use ProviderFetchResult(errorMessage = "Microsoft Calendar returned HTTP ${res.code}")
                val root = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val arr = root["value"]?.jsonArray ?: JsonArray(emptyList())
                val events = arr.mapNotNull { el ->
                    val ev = el.jsonObject
                    val evId = ev["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val startRaw = ev["start"]?.jsonObject?.get("dateTime")?.jsonPrimitive?.content ?: return@mapNotNull null
                    val endRaw = ev["end"]?.jsonObject?.get("dateTime")?.jsonPrimitive?.content ?: startRaw
                    val startMs = parseGraphDateTime(startRaw)
                    val endMs = maxOf(startMs + 1_800_000L, parseGraphDateTime(endRaw))
                    val dateKey = Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                    ExternalCalendarEvent(
                        id = "mcal_${account.id}_$evId",
                        accountId = account.id,
                        externalEventId = evId,
                        provider = account.provider,
                        title = ev["subject"]?.jsonPrimitive?.content ?: "Calendar Event",
                        startMillis = startMs,
                        endMillis = endMs,
                        dateKey = dateKey,
                        location = ev["location"]?.jsonObject?.get("displayName")?.jsonPrimitive?.content.orEmpty(),
                    )
                }
                ProviderFetchResult(events = events)
            }
        }.getOrElse { ProviderFetchResult(errorMessage = it.message ?: "Microsoft Calendar sync failed") }
    }

    suspend fun sendEmailConfirmed(
        account: ConnectedAccountRecord,
        toEmail: String,
        subject: String,
        bodyText: String,
        explicitUserConfirmation: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!explicitUserConfirmation) {
            return@withContext Result.failure(SecurityException("Explicit user confirmation is required before sending email."))
        }
        val token = secureStorage.getIntegrationAccessToken(account.id)
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Account ${account.email} has no active OAuth token; draft saved locally."))
        }
        val media = "application/json; charset=utf-8".toMediaType()
        when (account.provider) {
            IntegrationProvider.GMAIL -> {
                val rfc2822 = "To: ${toEmail.trim()}\r\nSubject: ${subject.trim()}\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n$bodyText"
                val rawEncoded = Base64.encodeToString(rfc2822.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                val jsonBody = JsonObject(mapOf("raw" to JsonPrimitive(rawEncoded))).toString()
                val req = Request.Builder()
                    .url("$gmailApiBase/users/me/messages/send")
                    .addHeader("authorization", "Bearer $token")
                    .post(jsonBody.toRequestBody(media))
                    .build()
                runCatching {
                    http.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Gmail send failed (${res.code})")
                        "Sent via Gmail (${account.email})"
                    }
                }
            }
            IntegrationProvider.MICROSOFT_OUTLOOK -> {
                val msgObj = JsonObject(
                    mapOf(
                        "message" to JsonObject(
                            mapOf(
                                "subject" to JsonPrimitive(subject.trim()),
                                "body" to JsonObject(
                                    mapOf(
                                        "contentType" to JsonPrimitive("Text"),
                                        "content" to JsonPrimitive(bodyText),
                                    ),
                                ),
                                "toRecipients" to JsonArray(
                                    listOf(
                                        JsonObject(mapOf("emailAddress" to JsonObject(mapOf("address" to JsonPrimitive(toEmail.trim()))))),
                                    ),
                                ),
                            ),
                        ),
                        "saveToSentItems" to JsonPrimitive(true),
                    ),
                ).toString()
                val req = Request.Builder()
                    .url("$microsoftGraphBase/me/sendMail")
                    .addHeader("authorization", "Bearer $token")
                    .post(msgObj.toRequestBody(media))
                    .build()
                runCatching {
                    http.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Outlook sendMail failed (${res.code})")
                        "Sent via Outlook (${account.email})"
                    }
                }
            }
            else -> Result.failure(IllegalStateException("Provider ${account.provider.label} does not support email sending."))
        }
    }

    suspend fun createExternalCalendarEventConfirmed(
        account: ConnectedAccountRecord,
        title: String,
        startMillis: Long,
        endMillis: Long,
        location: String = "",
        description: String = "",
        timeZoneId: String = ZoneId.systemDefault().id,
        explicitUserConfirmation: Boolean,
    ): Result<ExternalCalendarEvent> = withContext(Dispatchers.IO) {
        if (!explicitUserConfirmation) {
            return@withContext Result.failure(SecurityException("Explicit user confirmation is required before writing to external calendar."))
        }
        val token = secureStorage.getIntegrationAccessToken(account.id)
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No active OAuth token for ${account.email}."))
        }
        val media = "application/json; charset=utf-8".toMediaType()
        val zone = runCatching { ZoneId.of(timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val startIso = Instant.ofEpochMilli(startMillis).atZone(zone).toOffsetDateTime().toString()
        val endIso = Instant.ofEpochMilli(endMillis).atZone(zone).toOffsetDateTime().toString()
        val dateKey = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate().toString()

        when (account.provider) {
            IntegrationProvider.GOOGLE_CALENDAR -> {
                val payload = JsonObject(
                    mapOf(
                        "summary" to JsonPrimitive(title.trim()),
                        "location" to JsonPrimitive(location.trim()),
                        "description" to JsonPrimitive(description.trim()),
                        "start" to JsonObject(mapOf("dateTime" to JsonPrimitive(startIso), "timeZone" to JsonPrimitive(zone.id))),
                        "end" to JsonObject(mapOf("dateTime" to JsonPrimitive(endIso), "timeZone" to JsonPrimitive(zone.id))),
                    ),
                ).toString()
                val req = Request.Builder()
                    .url("$googleCalendarApiBase/calendars/primary/events")
                    .addHeader("authorization", "Bearer $token")
                    .post(payload.toRequestBody(media))
                    .build()
                runCatching {
                    http.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Google Calendar write failed (${res.code})")
                        val obj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                        val extId = obj["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString()
                        ExternalCalendarEvent(
                            id = "gcal_${account.id}_$extId",
                            accountId = account.id,
                            externalEventId = extId,
                            provider = IntegrationProvider.GOOGLE_CALENDAR,
                            title = title.trim(),
                            startMillis = startMillis,
                            endMillis = endMillis,
                            dateKey = dateKey,
                            location = location.trim(),
                            description = description.trim(),
                        )
                    }
                }
            }
            IntegrationProvider.MICROSOFT_OUTLOOK, IntegrationProvider.MICROSOFT_CALENDAR -> {
                val startLocal = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDateTime().toString()
                val endLocal = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalDateTime().toString()
                val payload = JsonObject(
                    mapOf(
                        "subject" to JsonPrimitive(title.trim()),
                        "body" to JsonObject(mapOf("contentType" to JsonPrimitive("Text"), "content" to JsonPrimitive(description.trim()))),
                        "start" to JsonObject(mapOf("dateTime" to JsonPrimitive(startLocal), "timeZone" to JsonPrimitive(zone.id))),
                        "end" to JsonObject(mapOf("dateTime" to JsonPrimitive(endLocal), "timeZone" to JsonPrimitive(zone.id))),
                        "location" to JsonObject(mapOf("displayName" to JsonPrimitive(location.trim()))),
                    ),
                ).toString()
                val req = Request.Builder()
                    .url("$microsoftGraphBase/me/events")
                    .addHeader("authorization", "Bearer $token")
                    .post(payload.toRequestBody(media))
                    .build()
                runCatching {
                    http.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Microsoft Calendar write failed (${res.code})")
                        val obj = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                        val extId = obj["id"]?.jsonPrimitive?.content ?: UUID.randomUUID().toString()
                        ExternalCalendarEvent(
                            id = "mcal_${account.id}_$extId",
                            accountId = account.id,
                            externalEventId = extId,
                            provider = account.provider,
                            title = title.trim(),
                            startMillis = startMillis,
                            endMillis = endMillis,
                            dateKey = dateKey,
                            location = location.trim(),
                            description = description.trim(),
                        )
                    }
                }
            }
            else -> Result.failure(IllegalStateException("${account.provider.label} does not support calendar write-back."))
        }
    }

    suspend fun updateExternalCalendarEventConfirmed(
        account: ConnectedAccountRecord,
        externalEventId: String,
        title: String,
        startMillis: Long,
        endMillis: Long,
        location: String = "",
        description: String = "",
        timeZoneId: String = ZoneId.systemDefault().id,
        explicitUserConfirmation: Boolean,
    ): Result<ExternalCalendarEvent> = withContext(Dispatchers.IO) {
        if (!explicitUserConfirmation) {
            return@withContext Result.failure(SecurityException("Explicit user confirmation is required before updating external calendar event."))
        }
        val token = secureStorage.getIntegrationAccessToken(account.id)
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No active OAuth token for ${account.email}."))
        }
        val media = "application/json; charset=utf-8".toMediaType()
        val zone = runCatching { ZoneId.of(timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val startIso = Instant.ofEpochMilli(startMillis).atZone(zone).toOffsetDateTime().toString()
        val endIso = Instant.ofEpochMilli(endMillis).atZone(zone).toOffsetDateTime().toString()
        val dateKey = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate().toString()

        when (account.provider) {
            IntegrationProvider.GOOGLE_CALENDAR -> {
                val payload = JsonObject(
                    mapOf(
                        "summary" to JsonPrimitive(title.trim()),
                        "location" to JsonPrimitive(location.trim()),
                        "description" to JsonPrimitive(description.trim()),
                        "start" to JsonObject(mapOf("dateTime" to JsonPrimitive(startIso), "timeZone" to JsonPrimitive(zone.id))),
                        "end" to JsonObject(mapOf("dateTime" to JsonPrimitive(endIso), "timeZone" to JsonPrimitive(zone.id))),
                    ),
                ).toString()
                val req = Request.Builder()
                    .url("$googleCalendarApiBase/calendars/primary/events/${URLEncoder.encode(externalEventId, "UTF-8")}")
                    .addHeader("authorization", "Bearer $token")
                    .patch(payload.toRequestBody(media))
                    .build()
                runCatching {
                    http.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Google Calendar update failed (${res.code})")
                        ExternalCalendarEvent(
                            id = "gcal_${account.id}_$externalEventId",
                            accountId = account.id,
                            externalEventId = externalEventId,
                            provider = IntegrationProvider.GOOGLE_CALENDAR,
                            title = title.trim(),
                            startMillis = startMillis,
                            endMillis = endMillis,
                            dateKey = dateKey,
                            location = location.trim(),
                            description = description.trim(),
                        )
                    }
                }
            }
            IntegrationProvider.MICROSOFT_OUTLOOK, IntegrationProvider.MICROSOFT_CALENDAR -> {
                val startLocal = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDateTime().toString()
                val endLocal = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalDateTime().toString()
                val payload = JsonObject(
                    mapOf(
                        "subject" to JsonPrimitive(title.trim()),
                        "body" to JsonObject(mapOf("contentType" to JsonPrimitive("Text"), "content" to JsonPrimitive(description.trim()))),
                        "start" to JsonObject(mapOf("dateTime" to JsonPrimitive(startLocal), "timeZone" to JsonPrimitive(zone.id))),
                        "end" to JsonObject(mapOf("dateTime" to JsonPrimitive(endLocal), "timeZone" to JsonPrimitive(zone.id))),
                    ),
                ).toString()
                val req = Request.Builder()
                    .url("$microsoftGraphBase/me/events/${URLEncoder.encode(externalEventId, "UTF-8")}")
                    .addHeader("authorization", "Bearer $token")
                    .patch(payload.toRequestBody(media))
                    .build()
                runCatching {
                    http.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) throw IllegalStateException("Microsoft Calendar update failed (${res.code})")
                        ExternalCalendarEvent(
                            id = "mcal_${account.id}_$externalEventId",
                            accountId = account.id,
                            externalEventId = externalEventId,
                            provider = account.provider,
                            title = title.trim(),
                            startMillis = startMillis,
                            endMillis = endMillis,
                            dateKey = dateKey,
                            location = location.trim(),
                            description = description.trim(),
                        )
                    }
                }
            }
            else -> Result.failure(IllegalStateException("${account.provider.label} does not support calendar update."))
        }
    }

    private fun parseGraphDateTime(raw: String): Long {
        val norm = if (raw.endsWith("Z") || raw.contains("+")) raw else "${raw.substringBefore('.')}Z"
        return runCatching { Instant.parse(norm).toEpochMilli() }.getOrElse { System.currentTimeMillis() }
    }
}
