package com.example.lifeos.data.remote

import com.example.lifeos.domain.opportunities.OpportunityCategory
import com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine
import com.example.lifeos.domain.opportunities.OpportunityRecord
import com.example.lifeos.domain.opportunities.OpportunityStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Authorized public/open JSON discovery connectors with rate limiting & verified source attribution.
 * Never fabricates opportunities when endpoints are offline or unavailable.
 */
class OpportunityDiscoveryClient(
    private val remoteOkApiUrl: String = "https://remoteok.com/api",
    private val arbeitnowApiUrl: String = "https://www.arbeitnow.com/api/job-board-api",
    private val openAlexApiBase: String = "https://api.openalex.org",
    private val minIntervalMs: Long = 2_000L,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val lastRequestAt = ConcurrentHashMap<String, Long>()

    private fun checkRateLimit(sourceKey: String) {
        val now = System.currentTimeMillis()
        val prev = lastRequestAt[sourceKey] ?: 0L
        if (now - prev < minIntervalMs) {
            error("Rate limit active for $sourceKey; wait a moment before refreshing.")
        }
        lastRequestAt[sourceKey] = now
    }

    suspend fun fetchLiveOpportunities(query: String, includeResearchGrants: Boolean = true): Result<List<OpportunityRecord>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val q = query.trim().lowercase()
                val collected = mutableListOf<OpportunityRecord>()
                var anySucceeded = false
                var lastErr: Throwable? = null

                // 1. Arbeitnow public board
                runCatching {
                    checkRateLimit("arbeitnow")
                    val obj = getJson(arbeitnowApiUrl).jsonObject
                    val dataArr = obj["data"]?.jsonArray.orEmpty()
                    val now = System.currentTimeMillis()
                    dataArr.forEach { el ->
                        val item = el.jsonObject
                        val title = item["title"]?.jsonPrimitive?.content.orEmpty()
                        val company = item["company_name"]?.jsonPrimitive?.content.orEmpty()
                        val url = item["url"]?.jsonPrimitive?.content.orEmpty()
                        val desc = item["description"]?.jsonPrimitive?.content.orEmpty()
                        val tags = item["tags"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }.orEmpty()
                        if (q.isBlank() || "$title $company ${tags.joinToString(" ")} $desc".lowercase().contains(q)) {
                            collected.add(
                                OpportunityRecord(
                                    id = "arbeitnow_${url.hashCode()}",
                                    title = title,
                                    organization = company,
                                    category = OpportunityCategory.JOB,
                                    stage = OpportunityStage.DISCOVERED,
                                    sourceName = "Arbeitnow Public API",
                                    sourceUrl = url,
                                    fetchedAt = now,
                                    deadlineDate = OpportunityIntelligenceEngine.extractDeadline(desc),
                                    requiredSkills = tags.take(6),
                                    eligibilityNotes = item["location"]?.jsonPrimitive?.content.orEmpty(),
                                    notes = desc.replace(Regex("<[^>]+>"), " ").take(260),
                                ),
                            )
                        }
                    }
                    anySucceeded = true
                }.onFailure { lastErr = it }

                // 2. RemoteOK public API (first element may be legal notice object)
                runCatching {
                    checkRateLimit("remoteok")
                    val arr = getJson(remoteOkApiUrl).jsonArray
                    val now = System.currentTimeMillis()
                    arr.drop(1).take(40).forEach { el ->
                        val item = el.jsonObject
                        val position = item["position"]?.jsonPrimitive?.content.orEmpty()
                        if (position.isBlank()) return@forEach
                        val company = item["company"]?.jsonPrimitive?.content.orEmpty()
                        val url = item["url"]?.jsonPrimitive?.content.orEmpty()
                        val tags = item["tags"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }.orEmpty()
                        if (q.isBlank() || "$position $company ${tags.joinToString(" ")}".lowercase().contains(q)) {
                            collected.add(
                                OpportunityRecord(
                                    id = "remoteok_${item["id"]?.jsonPrimitive?.content ?: UUID.randomUUID()}",
                                    title = position,
                                    organization = company,
                                    category = OpportunityCategory.JOB,
                                    stage = OpportunityStage.DISCOVERED,
                                    sourceName = "RemoteOK API",
                                    sourceUrl = url,
                                    fetchedAt = now,
                                    requiredSkills = tags.take(6),
                                    compensationOrAward = item["salary_max"]?.jsonPrimitive?.content?.takeIf { it != "0" }?.let { "Up to $$it" }.orEmpty(),
                                    eligibilityNotes = item["location"]?.jsonPrimitive?.content.orEmpty(),
                                ),
                            )
                        }
                    }
                    anySucceeded = true
                }.onFailure { lastErr = it }

                // 3. OpenAlex Grants / Fellowships / Research topics when query provided
                if (includeResearchGrants && q.isNotBlank()) {
                    runCatching {
                        checkRateLimit("openalex")
                        val encoded = URLEncoder.encode(q, "UTF-8")
                        val obj = getJson("${openAlexApiBase.trimEnd('/')}/works?search=$encoded&per-page=8").jsonObject
                        val results = obj["results"]?.jsonArray.orEmpty()
                        val now = System.currentTimeMillis()
                        results.forEach { el ->
                            val item = el.jsonObject
                            val title = item["display_name"]?.jsonPrimitive?.content.orEmpty()
                            if (title.isBlank()) return@forEach
                            val doiUrl = item["doi"]?.jsonPrimitive?.content
                                ?: item["id"]?.jsonPrimitive?.content.orEmpty()
                            val grantsArr = item["grants"]?.jsonArray.orEmpty()
                            val funder = grantsArr.firstOrNull()?.jsonObject?.get("funder_display_name")?.jsonPrimitive?.content.orEmpty()
                            val concepts = item["concepts"]?.jsonArray?.mapNotNull {
                                it.jsonObject["display_name"]?.jsonPrimitive?.content
                            }?.take(4).orEmpty()
                            collected.add(
                                OpportunityRecord(
                                    id = "oa_${doiUrl.hashCode()}",
                                    title = title,
                                    organization = funder.ifBlank { "OpenAlex Research Index" },
                                    category = if (grantsArr.isNotEmpty()) OpportunityCategory.GRANT else OpportunityCategory.FELLOWSHIP,
                                    stage = OpportunityStage.DISCOVERED,
                                    sourceName = "OpenAlex API",
                                    sourceUrl = doiUrl,
                                    fetchedAt = now,
                                    requiredSkills = concepts,
                                    eligibilityNotes = "Published ${item["publication_year"]?.jsonPrimitive?.content ?: ""}".trim(),
                                ),
                            )
                        }
                        anySucceeded = true
                    }.onFailure { lastErr = it }
                }

                if (!anySucceeded && lastErr != null) throw lastErr!!
                collected.take(30)
            }
        }

    private fun getJson(url: String) = http.newCall(
        Request.Builder()
            .url(url)
            .header("User-Agent", "LIFEOS-Android/2.0")
            .header("Accept", "application/json")
            .get()
            .build(),
    ).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) error("HTTP ${resp.code} from $url")
        json.parseToJsonElement(raw)
    }
}
