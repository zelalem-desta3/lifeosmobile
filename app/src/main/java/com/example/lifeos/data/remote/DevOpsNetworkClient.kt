package com.example.lifeos.data.remote

import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.domain.devops.ApiEnvVariable
import com.example.lifeos.domain.devops.ApiRequestItem
import com.example.lifeos.domain.devops.GitHubRepoRecord
import com.example.lifeos.domain.devops.ServerHostRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Real HTTP / Socket / Authorized Gateway clients for LIFEOS Developer & IT Operations Center.
 * Never fabricates CPU/memory telemetry or fake API responses; read-only by default.
 */
class DevOpsNetworkClient(
    private val secureStorage: SecureStorage,
    private val githubApiBase: String = "https://api.github.com",
) {
    private val prettyJson = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }
    private val rawJson = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchGitHubRepo(fullName: String): Result<GitHubRepoRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = fullName.trim().trim('/')
            require(clean.contains("/") && clean.split("/").size == 2) {
                "Enter repository in owner/repo format (e.g. zelalem-desta3/lifeosmobile)."
            }
            val token = secureStorage.getDevOpsToken("github_pat")
            val base = githubApiBase.trimEnd('/')

            val repoObj = getGitHubJson("$base/repos/$clean", token).jsonObject
            val branchesArr = runCatching { getGitHubJson("$base/repos/$clean/branches?per_page=10", token).jsonArray }.getOrNull()
            val commitsArr = runCatching { getGitHubJson("$base/repos/$clean/commits?per_page=8", token).jsonArray }.getOrNull()
            val pullsArr = runCatching { getGitHubJson("$base/repos/$clean/pulls?state=open&per_page=10", token).jsonArray }.getOrNull()
            val issuesArr = runCatching { getGitHubJson("$base/repos/$clean/issues?state=open&per_page=10", token).jsonArray }.getOrNull()
            val releasesArr = runCatching { getGitHubJson("$base/repos/$clean/releases?per_page=5", token).jsonArray }.getOrNull()
            val runsObj = runCatching { getGitHubJson("$base/repos/$clean/actions/runs?per_page=5", token).jsonObject }.getOrNull()
            val milestonesArr = runCatching { getGitHubJson("$base/repos/$clean/milestones?state=open&per_page=5", token).jsonArray }.getOrNull()

            val ciStatus = runsObj?.get("workflow_runs")?.let { it as? JsonArray }?.firstOrNull()?.jsonObject?.let { run ->
                val status = run["status"]?.jsonPrimitive?.content ?: ""
                val conclusion = run["conclusion"]?.jsonPrimitive?.content ?: ""
                when {
                    conclusion.equals("success", ignoreCase = true) -> "PASSED"
                    conclusion.equals("failure", ignoreCase = true) -> "FAILED"
                    status.equals("in_progress", ignoreCase = true) || status.equals("queued", ignoreCase = true) -> "RUNNING"
                    else -> "UNKNOWN"
                }
            } ?: "UNKNOWN"

            val branches = branchesArr?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }.orEmpty()
            val commits = commitsArr?.mapNotNull { c ->
                val sha = c.jsonObject["sha"]?.jsonPrimitive?.content?.take(7) ?: return@mapNotNull null
                val msg = c.jsonObject["commit"]?.jsonObject?.get("message")?.jsonPrimitive?.content?.lineSequence()?.firstOrNull().orEmpty()
                "$sha: ${msg.take(72)}"
            }.orEmpty()
            val prs = pullsArr?.mapNotNull { p ->
                val num = p.jsonObject["number"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val title = p.jsonObject["title"]?.jsonPrimitive?.content.orEmpty()
                "#$num $title"
            }.orEmpty()
            val issues = issuesArr?.mapNotNull { i ->
                if (i.jsonObject.containsKey("pull_request")) return@mapNotNull null
                val num = i.jsonObject["number"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val title = i.jsonObject["title"]?.jsonPrimitive?.content.orEmpty()
                "#$num $title"
            }.orEmpty()
            val releases = releasesArr?.mapNotNull { r ->
                val tag = r.jsonObject["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = r.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                "$tag ${name.take(40)}".trim()
            }.orEmpty()
            val milestones = milestonesArr?.mapNotNull { m ->
                val title = m.jsonObject["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val open = m.jsonObject["open_issues"]?.jsonPrimitive?.intOrNull ?: 0
                val closed = m.jsonObject["closed_issues"]?.jsonPrimitive?.intOrNull ?: 0
                "$title ($closed/${open + closed} closed)"
            }.orEmpty()

            val openIssues = repoObj["open_issues_count"]?.jsonPrimitive?.intOrNull ?: issues.size
            val desc = repoObj["description"]?.jsonPrimitive?.content.orEmpty()
            val defaultBranch = repoObj["default_branch"]?.jsonPrimitive?.content ?: "main"
            val stars = repoObj["stargazers_count"]?.jsonPrimitive?.intOrNull ?: 0
            val forks = repoObj["forks_count"]?.jsonPrimitive?.intOrNull ?: 0
            val htmlUrl = repoObj["html_url"]?.jsonPrimitive?.content ?: "https://github.com/$clean"

            val healthScore = (
                50 +
                    (if (ciStatus == "PASSED") 20 else if (ciStatus == "FAILED") -15 else 5) +
                    (if (desc.isNotBlank()) 10 else 0) +
                    (if (releases.isNotEmpty()) 10 else 0) +
                    (if (commits.isNotEmpty()) 10 else 0) -
                    (openIssues.coerceAtMost(20) / 2)
                ).coerceIn(0, 100)

            GitHubRepoRecord(
                id = "gh_${clean.lowercase().replace("/", "_")}",
                fullName = clean,
                description = desc,
                defaultBranch = defaultBranch,
                htmlUrl = htmlUrl,
                stars = stars,
                forks = forks,
                openIssuesCount = openIssues,
                openPrsCount = prs.size,
                branches = branches,
                recentCommits = commits,
                pullRequests = prs,
                issues = issues,
                releases = releases,
                ciStatus = ciStatus,
                healthScore = healthScore,
                milestones = milestones,
                syncedAt = System.currentTimeMillis(),
            )
        }
    }

    suspend fun searchGitHubRepos(query: String): Result<List<GitHubRepoRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = query.trim()
            require(q.length >= 2) { "Enter at least 2 characters to search repositories." }
            val token = secureStorage.getDevOpsToken("github_pat")
            val encoded = URLEncoder.encode(q, "UTF-8")
            val obj = getGitHubJson("${githubApiBase.trimEnd('/')}/search/repositories?q=$encoded&per_page=8", token).jsonObject
            val items = obj["items"]?.jsonArray ?: JsonArray(emptyList())
            items.mapNotNull { el ->
                val item = el.jsonObject
                val full = item["full_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                GitHubRepoRecord(
                    id = "gh_${full.lowercase().replace("/", "_")}",
                    fullName = full,
                    description = item["description"]?.jsonPrimitive?.content.orEmpty(),
                    defaultBranch = item["default_branch"]?.jsonPrimitive?.content ?: "main",
                    htmlUrl = item["html_url"]?.jsonPrimitive?.content ?: "https://github.com/$full",
                    stars = item["stargazers_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    forks = item["forks_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    openIssuesCount = item["open_issues_count"]?.jsonPrimitive?.intOrNull ?: 0,
                    syncedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    suspend fun executeApiRequest(
        item: ApiRequestItem,
        envVars: List<ApiEnvVariable>,
    ): Result<ApiRequestItem> = withContext(Dispatchers.IO) {
        runCatching {
            val envMap = envVars.associate { it.key to it.value }
            fun resolve(raw: String): String = Regex("""\{\{([A-Za-z0-9_.-]+)\}\}""").replace(raw) { m ->
                envMap[m.groupValues[1]] ?: m.value
            }

            val resolvedUrl = resolve(item.url.trim())
            val parsedBase = resolvedUrl.toHttpUrlOrNull()
                ?: error("Invalid URL: $resolvedUrl (must start with http:// or https://)")
            val urlBuilder = parsedBase.newBuilder()
            item.queryParams.forEach { (k, v) ->
                if (k.isNotBlank()) urlBuilder.addQueryParameter(k.trim(), resolve(v))
            }

            val method = item.method.uppercase().takeIf { it in setOf("GET", "POST", "PUT", "PATCH", "DELETE") } ?: "GET"
            val reqBuilder = Request.Builder().url(urlBuilder.build())
            item.headers.forEach { (k, v) ->
                if (k.isNotBlank()) reqBuilder.addHeader(k.trim(), resolve(v))
            }

            val secretVal = item.authSecretScope.takeIf { it.isNotBlank() }?.let { secureStorage.getDevOpsToken(it) }.orEmpty()
            when (item.authType.uppercase()) {
                "BEARER" -> if (secretVal.isNotBlank()) reqBuilder.header("Authorization", "Bearer $secretVal")
                "API_KEY" -> if (secretVal.isNotBlank()) reqBuilder.header("X-API-Key", secretVal)
                "BASIC" -> if (secretVal.isNotBlank()) {
                    val b64 = Base64.getEncoder().encodeToString(secretVal.toByteArray(Charsets.UTF_8))
                    reqBuilder.header("Authorization", "Basic $b64")
                }
            }

            if (method in setOf("POST", "PUT", "PATCH")) {
                val contentType = item.headers.entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value
                    ?: "application/json"
                reqBuilder.method(method, resolve(item.body).toRequestBody(contentType.toMediaType()))
            } else if (method == "DELETE" && item.body.isNotBlank()) {
                reqBuilder.delete(resolve(item.body).toRequestBody("application/json".toMediaType()))
            } else {
                reqBuilder.method(method, null)
            }

            val start = System.nanoTime()
            http.newCall(reqBuilder.build()).execute().use { resp ->
                val latencyMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                val rawBody = resp.body?.string().orEmpty()
                val formatted = runCatching {
                    val el = rawJson.parseToJsonElement(rawBody)
                    prettyJson.encodeToString(JsonElement.serializer(), el)
                }.getOrElse { rawBody }

                val headersMap = linkedMapOf<String, String>()
                resp.headers.names().take(12).forEach { name ->
                    headersMap[name] = resp.headers[name].orEmpty()
                }

                val statusOk = resp.code == item.expectedStatus
                val bodyOk = item.expectedBodyContains.isBlank() ||
                    rawBody.contains(item.expectedBodyContains, ignoreCase = true)
                val latencyOk = latencyMs <= item.maxLatencyMs
                val allPassed = statusOk && bodyOk && latencyOk
                val detail = buildString {
                    append("HTTP ${resp.code} (expected ${item.expectedStatus})")
                    append(" · ${latencyMs}ms (max ${item.maxLatencyMs}ms)")
                    if (item.expectedBodyContains.isNotBlank()) {
                        append(if (bodyOk) " · body match OK" else " · missing '${item.expectedBodyContains}'")
                    }
                }

                item.copy(
                    lastStatus = resp.code,
                    lastLatencyMs = latencyMs,
                    lastResponsePretty = formatted.take(12_000),
                    lastResponseHeaders = headersMap,
                    lastAssertionsPassed = allPassed,
                    lastAssertionDetail = detail,
                    lastRunAt = System.currentTimeMillis(),
                )
            }
        }
    }

    /**
     * Real reachability & telemetry probe.
     * - TCP: measures real socket connect RTT.
     * - HTTP: performs real HTTP GET/HEAD probe and measures latency.
     * - GATEWAY_SNMP_SSH: queries user-configured authorized monitoring gateway JSON endpoint;
     *   never fabricates CPU/memory values when no gateway is configured or reachable.
     */
    suspend fun probeServerHost(host: ServerHostRecord): ServerHostRecord = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        when (host.probeType.uppercase()) {
            "HTTP" -> {
                val url = if (host.hostOrIp.startsWith("http://") || host.hostOrIp.startsWith("https://")) {
                    host.hostOrIp
                } else {
                    "https://${host.hostOrIp}:${host.port}"
                }
                val start = System.nanoTime()
                runCatching {
                    val req = Request.Builder().url(url).get().build()
                    http.newCall(req).execute().use { resp ->
                        val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                        host.copy(
                            lastReachable = resp.isSuccessful || resp.code < 500,
                            lastLatencyMs = ms,
                            lastDetail = "HTTP ${resp.code} in ${ms}ms (read-only HTTP probe)",
                            lastCheckedAt = now,
                        )
                    }
                }.getOrElse { err ->
                    host.copy(
                        lastReachable = false,
                        lastLatencyMs = null,
                        lastDetail = "HTTP probe failed: ${err.message ?: "unreachable"}",
                        lastCheckedAt = now,
                    )
                }
            }

            "GATEWAY_SNMP_SSH" -> {
                val gw = host.gatewayUrl.trim()
                if (gw.isBlank()) {
                    return@withContext host.copy(
                        lastReachable = false,
                        lastLatencyMs = null,
                        cpuPct = null,
                        memoryPct = null,
                        interfaceErrors = null,
                        lastDetail = "No authorized SNMP/SSH monitoring gateway URL configured.",
                        lastCheckedAt = now,
                    )
                }
                val start = System.nanoTime()
                runCatching {
                    val token = secureStorage.getDevOpsToken("infra_gateway")
                    val reqBuilder = Request.Builder().url(gw).get()
                    if (token.isNotBlank()) reqBuilder.header("Authorization", "Bearer $token")
                    http.newCall(reqBuilder.build()).execute().use { resp ->
                        val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            return@use host.copy(
                                lastReachable = false,
                                lastLatencyMs = ms,
                                lastDetail = "Gateway returned HTTP ${resp.code}",
                                lastCheckedAt = now,
                            )
                        }
                        val obj = rawJson.parseToJsonElement(body).jsonObject
                        val cpu = obj["cpuPct"]?.jsonPrimitive?.doubleOrNull
                            ?: obj["cpu"]?.jsonPrimitive?.doubleOrNull
                        val mem = obj["memoryPct"]?.jsonPrimitive?.doubleOrNull
                            ?: obj["memory"]?.jsonPrimitive?.doubleOrNull
                        val ifErr = obj["interfaceErrors"]?.jsonPrimitive?.intOrNull
                        host.copy(
                            lastReachable = true,
                            lastLatencyMs = ms,
                            cpuPct = cpu?.let { (it * 10.0).roundToInt() / 10.0 },
                            memoryPct = mem?.let { (it * 10.0).roundToInt() / 10.0 },
                            interfaceErrors = ifErr,
                            lastDetail = "Gateway metrics verified in ${ms}ms",
                            lastCheckedAt = now,
                        )
                    }
                }.getOrElse { err ->
                    host.copy(
                        lastReachable = false,
                        lastLatencyMs = null,
                        cpuPct = null,
                        memoryPct = null,
                        interfaceErrors = null,
                        lastDetail = "Gateway probe failed: ${err.message ?: "error"}",
                        lastCheckedAt = now,
                    )
                }
            }

            else -> {
                val start = System.nanoTime()
                runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(host.hostOrIp.trim(), host.port.coerceIn(1, 65535)), 4_000)
                    }
                    val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                    host.copy(
                        lastReachable = true,
                        lastLatencyMs = ms,
                        lastDetail = "TCP :${host.port} reachable in ${ms}ms (no host telemetry agent)",
                        lastCheckedAt = now,
                    )
                }.getOrElse { err ->
                    host.copy(
                        lastReachable = false,
                        lastLatencyMs = null,
                        lastDetail = "TCP :${host.port} unreachable (${err.message ?: "timeout"})",
                        lastCheckedAt = now,
                    )
                }
            }
        }
    }

    private fun getGitHubJson(url: String, token: String): JsonElement {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LIFEOS-Android/2.0")
            .apply {
                if (token.isNotBlank()) header("Authorization", "Bearer $token")
            }
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("GitHub API HTTP ${resp.code}: ${text.take(180)}")
            }
            return rawJson.parseToJsonElement(text)
        }
    }

    fun generateApiDocumentationMarkdown(requests: List<ApiRequestItem>): String = buildString {
        appendLine("# LIFEOS API Workspace Documentation")
        appendLine()
        requests.groupBy { it.collection.ifBlank { "Default" } }.forEach { (col, items) ->
            appendLine("## Collection: $col")
            items.forEach { r ->
                appendLine("### `${r.method}` ${r.name}")
                appendLine("- **URL:** `${r.url}`")
                appendLine("- **Auth:** `${r.authType}` | **Expected:** HTTP `${r.expectedStatus}` (< ${r.maxLatencyMs}ms)")
                if (r.headers.isNotEmpty()) appendLine("- **Headers:** ${r.headers.keys.joinToString(", ")}")
                if (r.lastStatus != null) appendLine("- **Last Run:** HTTP ${r.lastStatus} in ${r.lastLatencyMs}ms")
                appendLine()
            }
        }
    }
}
