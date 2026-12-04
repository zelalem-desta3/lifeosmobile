package com.example.lifeos.data.remote

import com.example.lifeos.data.db.AiUsageLogEntity
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AiPlatformPrefs
import com.example.lifeos.domain.AiPlatformResponse
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderTestResult
import com.example.lifeos.domain.AiProviderType
import com.example.lifeos.domain.AiToolExecutionTrace
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.CoachMessage
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.ai.AiMemoryEngine
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.domain.tools.UniversalToolRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.max

/**
 * LIFEOS 10.0 Unified Multi-Provider AI Platform.
 * Supports Google Gemini (configurable endpoint), OpenAI-Compatible HTTP endpoints, and
 * Local Deterministic fallback, with automatic fallback chains, Personal AI Memory injection,
 * token/cost accounting in Room, and Universal Tool Calling.
 */
class AiPlatformService(
    private val repo: LifeosRepository,
    private val toolRegistry: UniversalToolRegistry = UniversalToolRegistry(repo),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun loadPrefs(): AiPlatformPrefs {
        val raw = repo.store.getMeta(META_KEY) ?: return syncedDefaultPrefs()
        val parsed = runCatching { json.decodeFromString<AiPlatformPrefs>(raw) }.getOrNull() ?: return syncedDefaultPrefs()
        return parsed
    }

    private fun syncedDefaultPrefs(): AiPlatformPrefs {
        val defaults = AiPlatformPrefs()
        val geminiModel = repo.secureStorage.getGeminiModel()
        val updated = defaults.providers.map { p ->
            if (p.id == "gemini_default") p.copy(model = geminiModel) else p
        }
        return defaults.copy(providers = updated)
    }

    suspend fun savePrefs(prefs: AiPlatformPrefs) {
        repo.store.setMeta(META_KEY, json.encodeToString(AiPlatformPrefs.serializer(), prefs))
    }

    suspend fun testProviderConnection(config: AiProviderConfig, apiKeyOverride: String? = null): AiProviderTestResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            if (config.type == AiProviderType.LOCAL_DETERMINISTIC) {
                return@withContext AiProviderTestResult(
                    providerId = config.id,
                    reachable = true,
                    latencyMs = System.currentTimeMillis() - started,
                    message = "Local offline engine active (${config.model}).",
                )
            }
            val base = defaultOrConfiguredBaseUrl(config)
            val urlValidation = validateEndpointUrl(base)
            if (urlValidation != null) {
                return@withContext AiProviderTestResult(
                    providerId = config.id,
                    reachable = false,
                    latencyMs = 0L,
                    message = urlValidation,
                )
            }
            val key = (apiKeyOverride ?: repo.secureStorage.getProviderApiKey(config.id)).trim()
            val allowsKeylessLocal = config.type == AiProviderType.OPENAI_COMPATIBLE && isLocalUrl(base)
            if (key.isEmpty() && !allowsKeylessLocal) {
                return@withContext AiProviderTestResult(
                    providerId = config.id,
                    reachable = false,
                    latencyMs = 0L,
                    message = "Missing API key for ${config.displayName}.",
                )
            }
            runCatching {
                val req = when (config.type) {
                    AiProviderType.GEMINI -> {
                        val encModel = URLEncoder.encode(config.model.ifBlank { GeminiClient.DEFAULT_MODEL }, "UTF-8")
                        val payload = """{"contents":[{"role":"user","parts":[{"text":"Reply OK"}]}],"generationConfig":{"maxOutputTokens":8}}"""
                        Request.Builder()
                            .url("$base/models/$encModel:generateContent")
                            .addHeader("content-type", "application/json")
                            .addHeader("x-goog-api-key", key)
                            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProviderType.OPENAI_COMPATIBLE -> {
                        val b = Request.Builder().url("$base/models").get()
                        if (key.isNotEmpty()) b.addHeader("authorization", "Bearer $key")
                        b.build()
                    }
                    AiProviderType.ANTHROPIC -> {
                        val payload = JsonObject(
                            mapOf(
                                "model" to JsonPrimitive(config.model.ifBlank { "claude-3-5-haiku-latest" }),
                                "max_tokens" to JsonPrimitive(12),
                                "messages" to JsonArray(listOf(JsonObject(mapOf("role" to JsonPrimitive("user"), "content" to JsonPrimitive("Reply OK"))))),
                            ),
                        ).toString()
                        Request.Builder()
                            .url("$base/messages")
                            .addHeader("content-type", "application/json")
                            .addHeader("x-api-key", key)
                            .addHeader("anthropic-version", "2023-06-01")
                            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                            .build()
                    }
                    AiProviderType.LOCAL_DETERMINISTIC -> error("unreachable")
                }
                http.newCall(req).execute().use { res ->
                    val latency = System.currentTimeMillis() - started
                    if (res.isSuccessful) {
                        AiProviderTestResult(config.id, true, latency, "${config.displayName} connected (${latency}ms).")
                    } else {
                        AiProviderTestResult(config.id, false, latency, "${config.displayName} returned HTTP ${res.code}.")
                    }
                }
            }.getOrElse { err ->
                AiProviderTestResult(
                    config.id,
                    false,
                    System.currentTimeMillis() - started,
                    LifeosReliability.redactSensitive(err.message ?: "Connection failed"),
                )
            }
        }

    suspend fun chat(
        systemPrompt: String,
        history: List<CoachMessage>,
        userPrompt: String,
        privacy: IntelligencePrivacyConfig,
        perms: AgentPermissionConfig = AgentPermissionConfig(),
        apiKeyOverrides: Map<String, String> = emptyMap(),
        autonomyState: AutonomyState = AutonomyState(),
    ): AiPlatformResponse {
        val prefs = loadPrefs()
        val orderedProviders = buildProviderChain(prefs)
        val rawMemories = repo.listAiMemories()
        val expiredIds = AiMemoryEngine.pruneExpiredIds(rawMemories)
        expiredIds.forEach { repo.deleteAiMemory(it) }
        val allMemories = if (expiredIds.isEmpty()) rawMemories else rawMemories.filter { it.id !in expiredIds }

        if (prefs.memoryPrivacy.autoSaveFacts) {
            AiMemoryEngine.extractCandidateFact(userPrompt)?.let { (fact, cat) ->
                repo.saveAiMemory(
                    AiMemoryEngine.buildMemoryEntity(
                        content = fact,
                        category = cat,
                        sourceType = "coach",
                        sourceRef = "coach_chat",
                    ),
                )
            }
        }

        val toolCatalogBlock = if (prefs.enableStructuredToolCalling) {
            "\n\nAVAILABLE LIFEOS TOOLS (emit at most one ```tool_call {\"toolId\":\"...\",\"params\":{...}} ``` JSON block if a read/write tool is strictly needed):\n${toolRegistry.describeToolsForPrompt()}"
        } else {
            ""
        }

        var lastError: String? = null
        var attempts = 0
        for (provider in orderedProviders) {
            val isRemote = provider.type != AiProviderType.LOCAL_DETERMINISTIC
            val effectiveBase = defaultOrConfiguredBaseUrl(provider)
            val key = apiKeyOverrides[provider.id] ?: repo.secureStorage.getProviderApiKey(provider.id)
            val allowsKeylessLocal = provider.type == AiProviderType.OPENAI_COMPATIBLE && isLocalUrl(effectiveBase)
            if (isRemote) {
                val urlErr = validateEndpointUrl(effectiveBase)
                if (urlErr != null) {
                    lastError = urlErr
                    if (!prefs.enableFallbackChain) break
                    continue
                }
                if (key.isBlank() && !allowsKeylessLocal) {
                    lastError = "No API key configured for ${provider.displayName}."
                    if (!prefs.enableFallbackChain) break
                    continue
                }
            }

            attempts++
            val recalled = AiMemoryEngine.recallRelevantMemories(
                query = userPrompt,
                memories = allMemories,
                privacy = prefs.memoryPrivacy,
                isRemoteProvider = isRemote,
            )
            val useToolsForProvider = prefs.enableStructuredToolCalling && provider.capabilities.supportsToolCalling
            val fullSystem = listOf(
                systemPrompt,
                AiMemoryEngine.formatMemoryBlock(recalled),
                if (useToolsForProvider) toolCatalogBlock else "",
            ).filter { it.isNotBlank() }.joinToString("\n\n")

            val started = System.currentTimeMillis()
            val singleRes = invokeProvider(provider, key, fullSystem, history, userPrompt)
            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)

            if (singleRes.isSuccess) {
                var rawText = singleRes.getOrThrow().text
                val promptTokens = singleRes.getOrThrow().promptTokens
                val completionTokens = singleRes.getOrThrow().completionTokens
                val traces = mutableListOf<AiToolExecutionTrace>()

                if (useToolsForProvider) {
                    val toolReq = parseToolCallRequest(rawText)
                    if (toolReq != null) {
                        val outcome = toolRegistry.execute(
                            request = toolReq.copy(callerType = "COACH", callerId = provider.id, confirmed = false),
                            privacy = privacy,
                            perms = perms,
                            autonomyState = autonomyState,
                        )
                        val queuedProposalNote = if (outcome.status == "CONFIRMATION_REQUIRED") {
                            queueConfirmationProposal(toolReq, provider)
                        } else {
                            null
                        }
                        val traceText = queuedProposalNote ?: outcome.outputText
                        traces += AiToolExecutionTrace(outcome.toolId, outcome.status, traceText)
                        rawText = stripToolBlock(rawText).ifBlank {
                            "Tool ${outcome.toolId} (${outcome.status}): $traceText"
                        }
                        if (!rawText.contains(traceText.take(24))) {
                            rawText = "$rawText\n\nTool Result (${outcome.toolId}): $traceText"
                        }
                    }
                }

                val costUsd = estimateCostUsd(provider, promptTokens, completionTokens)
                repo.recordAiUsage(
                    AiUsageLogEntity(
                        id = UUID.randomUUID().toString(),
                        providerId = provider.id,
                        providerType = provider.type.name,
                        model = provider.model,
                        promptTokens = promptTokens,
                        completionTokens = completionTokens,
                        estimatedCostUsd = costUsd,
                        latencyMs = latency,
                        success = true,
                        createdAt = System.currentTimeMillis(),
                    ),
                )

                return AiPlatformResponse(
                    text = rawText,
                    usedProviderId = provider.id,
                    usedProviderType = provider.type,
                    usedModel = provider.model,
                    fallbackTriggered = attempts > 1 || provider.id != prefs.activeProviderId,
                    promptTokens = promptTokens,
                    completionTokens = completionTokens,
                    estimatedCostUsd = costUsd,
                    latencyMs = latency,
                    recalledMemoryCount = recalled.size,
                    toolTraces = traces,
                )
            } else {
                val errMsg = LifeosReliability.redactSensitive(singleRes.exceptionOrNull()?.message ?: "Provider request failed")
                lastError = errMsg
                repo.recordAiUsage(
                    AiUsageLogEntity(
                        id = UUID.randomUUID().toString(),
                        providerId = provider.id,
                        providerType = provider.type.name,
                        model = provider.model,
                        latencyMs = latency,
                        success = false,
                        errorMessage = errMsg.take(200),
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                if (!prefs.enableFallbackChain) break
            }
        }

        // Last resort failure (only reached if fallback chain disabled & primary failed)
        return AiPlatformResponse(
            text = "",
            usedProviderId = prefs.activeProviderId,
            usedProviderType = AiProviderType.LOCAL_DETERMINISTIC,
            usedModel = "unavailable",
            fallbackTriggered = false,
            promptTokens = 0,
            completionTokens = 0,
            estimatedCostUsd = 0.0,
            latencyMs = 0L,
            recalledMemoryCount = 0,
            error = lastError ?: "All configured AI providers failed.",
        )
    }

    private fun buildProviderChain(prefs: AiPlatformPrefs): List<AiProviderConfig> {
        val enabled = prefs.providers.filter { it.enabled }
        val active = enabled.firstOrNull { it.id == prefs.activeProviderId }
        val rest = enabled.filter { it.id != prefs.activeProviderId }.sortedBy { it.priority }
        val chain = listOfNotNull(active) + rest
        return if (chain.isEmpty()) AiPlatformPrefs.defaultProviders().filter { it.enabled } else chain
    }

    private data class ProviderOutput(
        val text: String,
        val promptTokens: Int,
        val completionTokens: Int,
    )

    private suspend fun invokeProvider(
        provider: AiProviderConfig,
        apiKey: String,
        systemPrompt: String,
        history: List<CoachMessage>,
        userPrompt: String,
    ): Result<ProviderOutput> = when (provider.type) {
        AiProviderType.GEMINI -> callGeminiEndpoint(provider, apiKey, systemPrompt, history, userPrompt)
        AiProviderType.OPENAI_COMPATIBLE -> callOpenAiCompatible(provider, apiKey, systemPrompt, history, userPrompt)
        AiProviderType.ANTHROPIC -> callAnthropicMessages(provider, apiKey, systemPrompt, history, userPrompt)
        AiProviderType.LOCAL_DETERMINISTIC -> buildDeterministicReply(systemPrompt, userPrompt)
    }

    private suspend fun callGeminiEndpoint(
        provider: AiProviderConfig,
        apiKey: String,
        systemPrompt: String,
        history: List<CoachMessage>,
        userPrompt: String,
    ): Result<ProviderOutput> = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.ifBlank { "https://generativelanguage.googleapis.com/v1beta" }.trimEnd('/')
        val model = provider.model.ifBlank { GeminiClient.DEFAULT_MODEL }
        val contentsArr = JsonArray(
            history.takeLast(8).map { msg ->
                JsonObject(
                    mapOf(
                        "role" to JsonPrimitive(if (msg.role == "assistant") "model" else "user"),
                        "parts" to JsonArray(listOf(JsonObject(mapOf("text" to JsonPrimitive(msg.content.take(4000)))))),
                    ),
                )
            } + JsonObject(
                mapOf(
                    "role" to JsonPrimitive("user"),
                    "parts" to JsonArray(listOf(JsonObject(mapOf("text" to JsonPrimitive(userPrompt.take(4000)))))),
                ),
            ),
        )
        val payloadObj = JsonObject(
            mapOf(
                "systemInstruction" to JsonObject(
                    mapOf("parts" to JsonArray(listOf(JsonObject(mapOf("text" to JsonPrimitive(systemPrompt)))))),
                ),
                "contents" to contentsArr,
                "generationConfig" to JsonObject(
                    mapOf(
                        "temperature" to JsonPrimitive(provider.temperature),
                        "maxOutputTokens" to JsonPrimitive(provider.maxTokens),
                    ),
                ),
            ),
        )
        val url = "$base/models/${URLEncoder.encode(model, "UTF-8")}:generateContent"
        val req = Request.Builder()
            .url(url)
            .addHeader("content-type", "application/json")
            .addHeader("x-goog-api-key", apiKey.trim())
            .post(payloadObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        runCatching {
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException("Gemini HTTP ${res.code}")
                }
                val root = json.parseToJsonElement(raw).jsonObject
                val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    ?.joinToString("")?.trim().orEmpty()
                if (text.isBlank()) throw IllegalStateException("Gemini returned empty text.")
                val usage = root["usageMetadata"]?.jsonObject
                val pTok = usage?.get("promptTokenCount")?.jsonPrimitive?.content?.toIntOrNull()
                    ?: approxTokens(systemPrompt.length + userPrompt.length)
                val cTok = usage?.get("candidatesTokenCount")?.jsonPrimitive?.content?.toIntOrNull()
                    ?: approxTokens(text.length)
                ProviderOutput(text, pTok, cTok)
            }
        }
    }

    private suspend fun callOpenAiCompatible(
        provider: AiProviderConfig,
        apiKey: String,
        systemPrompt: String,
        history: List<CoachMessage>,
        userPrompt: String,
    ): Result<ProviderOutput> = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        val model = provider.model.ifBlank { "gpt-4o-mini" }
        val messages = buildList {
            add(JsonObject(mapOf("role" to JsonPrimitive("system"), "content" to JsonPrimitive(systemPrompt))))
            history.takeLast(8).forEach { m ->
                add(JsonObject(mapOf("role" to JsonPrimitive(if (m.role == "assistant") "assistant" else "user"), "content" to JsonPrimitive(m.content.take(4000)))))
            }
            add(JsonObject(mapOf("role" to JsonPrimitive("user"), "content" to JsonPrimitive(userPrompt.take(4000)))))
        }
        val payloadObj = JsonObject(
            mapOf(
                "model" to JsonPrimitive(model),
                "messages" to JsonArray(messages),
                "temperature" to JsonPrimitive(provider.temperature),
                "max_tokens" to JsonPrimitive(provider.maxTokens),
            ),
        )
        val reqBuilder = Request.Builder()
            .url("$base/chat/completions")
            .addHeader("content-type", "application/json")
            .post(payloadObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (apiKey.isNotBlank()) {
            reqBuilder.addHeader("authorization", "Bearer ${apiKey.trim()}")
        }
        val req = reqBuilder.build()

        runCatching {
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException("Provider HTTP ${res.code}")
                val root = json.parseToJsonElement(raw).jsonObject
                val choiceMsg = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                val contentText = choiceMsg?.get("content")?.jsonPrimitive?.content.orEmpty().trim()
                val toolCalls = choiceMsg?.get("tool_calls")?.jsonArray
                val synthesizedToolBlock = toolCalls?.firstOrNull()?.jsonObject?.let { tc ->
                    val fn = tc["function"]?.jsonObject
                    val fnName = fn?.get("name")?.jsonPrimitive?.content.orEmpty().trim()
                    val rawArgs = fn?.get("arguments")?.jsonPrimitive?.content ?: "{}"
                    if (fnName.isNotBlank()) {
                        val parsedParams = runCatching { json.parseToJsonElement(rawArgs).jsonObject }
                            .getOrElse { JsonObject(emptyMap()) }
                        val blockObj = JsonObject(
                            mapOf(
                                "toolId" to JsonPrimitive(fnName),
                                "params" to parsedParams,
                            ),
                        )
                        "\n```tool_call\n$blockObj\n```"
                    } else {
                        ""
                    }
                }.orEmpty()
                val combined = (contentText + synthesizedToolBlock).trim()
                if (combined.isBlank()) throw IllegalStateException("OpenAI-compatible endpoint returned empty message.")
                val usage = root["usage"]?.jsonObject
                val pTok = usage?.get("prompt_tokens")?.jsonPrimitive?.content?.toIntOrNull()
                    ?: approxTokens(systemPrompt.length + userPrompt.length)
                val cTok = usage?.get("completion_tokens")?.jsonPrimitive?.content?.toIntOrNull()
                    ?: approxTokens(combined.length)
                ProviderOutput(combined, pTok, cTok)
            }
        }
    }

    private suspend fun callAnthropicMessages(
        provider: AiProviderConfig,
        apiKey: String,
        systemPrompt: String,
        history: List<CoachMessage>,
        userPrompt: String,
    ): Result<ProviderOutput> = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.ifBlank { "https://api.anthropic.com/v1" }.trimEnd('/')
        val model = provider.model.ifBlank { "claude-3-5-haiku-latest" }
        val messages = buildList {
            history.takeLast(8).forEach { m ->
                add(JsonObject(mapOf("role" to JsonPrimitive(if (m.role == "assistant") "assistant" else "user"), "content" to JsonPrimitive(m.content.take(4000)))))
            }
            add(JsonObject(mapOf("role" to JsonPrimitive("user"), "content" to JsonPrimitive(userPrompt.take(4000)))))
        }
        val payloadObj = JsonObject(
            mapOf(
                "model" to JsonPrimitive(model),
                "system" to JsonPrimitive(systemPrompt),
                "messages" to JsonArray(messages),
                "max_tokens" to JsonPrimitive(provider.maxTokens),
                "temperature" to JsonPrimitive(provider.temperature),
            ),
        )
        val req = Request.Builder()
            .url("$base/messages")
            .addHeader("content-type", "application/json")
            .addHeader("x-api-key", apiKey.trim())
            .addHeader("anthropic-version", "2023-06-01")
            .post(payloadObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        runCatching {
            http.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException("Anthropic HTTP ${res.code}")
                val root = json.parseToJsonElement(raw).jsonObject
                val text = root["content"]?.jsonArray
                    ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    ?.joinToString("")?.trim().orEmpty()
                if (text.isBlank()) throw IllegalStateException("Anthropic returned empty content.")
                val usage = root["usage"]?.jsonObject
                val pTok = usage?.get("input_tokens")?.jsonPrimitive?.content?.toIntOrNull()
                    ?: approxTokens(systemPrompt.length + userPrompt.length)
                val cTok = usage?.get("output_tokens")?.jsonPrimitive?.content?.toIntOrNull()
                    ?: approxTokens(text.length)
                ProviderOutput(text, pTok, cTok)
            }
        }
    }

    private suspend fun buildDeterministicReply(
        systemPrompt: String,
        userPrompt: String,
    ): Result<ProviderOutput> {
        val goals = repo.store.list<Goal>("goals").filter { it.status == "active" }
        val tasks = repo.store.list<TaskItem>("tasks")
        val ranked = rankOpenTasks(tasks)
        val topTask = ranked.firstOrNull()
        val reply = buildString {
            appendLine("## NEXT ACTION")
            if (topTask != null) {
                appendLine("Complete \"${topTask.title}\" (${topTask.priority} priority, ~${topTask.estimatedMinutes ?: 25} min).")
            } else {
                appendLine("Define one concrete next task aligned with your top goal.")
            }
            appendLine("\n## ESTIMATED EFFORT")
            appendLine("${topTask?.estimatedMinutes ?: 25} minutes")
            appendLine("\n## LIFEOS DATA")
            appendLine("- ${goals.size} active goal(s), ${ranked.size} open task(s).")
            ranked.take(2).forEach { t -> appendLine("- Open: \"${t.title}\" (${t.priority})") }
            appendLine("\n## ASSUMPTION")
            appendLine("Generated by LIFEOS Offline Engine (no remote AI key active or network unreachable). Prompt: \"${userPrompt.take(80)}\".")
        }.trim()
        return Result.success(
            ProviderOutput(
                text = reply,
                promptTokens = approxTokens(systemPrompt.length + userPrompt.length),
                completionTokens = approxTokens(reply.length),
            ),
        )
    }

    private fun parseToolCallRequest(text: String): UniversalToolRequest? {
        val rx = Regex("```tool_call\\s*(\\{[\\s\\S]*?\\})\\s*```", RegexOption.IGNORE_CASE)
        val match = rx.find(text) ?: return null
        return runCatching {
            val obj = json.parseToJsonElement(match.groupValues[1]).jsonObject
            val toolId = obj["toolId"]?.jsonPrimitive?.content ?: return null
            val paramsObj = obj["params"]?.jsonObject
            val params = paramsObj?.mapValues { (_, v) ->
                (v as? JsonPrimitive)?.content ?: v.toString()
            }.orEmpty()
            UniversalToolRequest(toolId = toolId, params = params)
        }.getOrNull()
    }

    private fun stripToolBlock(text: String): String =
        text.replace(Regex("```tool_call[\\s\\S]*?```", RegexOption.IGNORE_CASE), "").trim()

    private suspend fun queueConfirmationProposal(req: UniversalToolRequest, provider: AiProviderConfig): String? {
        if (req.toolId == "goal.create") {
            val title = req.params["title"]?.trim().orEmpty()
            if (title.length >= 3) {
                val now = System.currentTimeMillis()
                val prop = CoachFormat.validateProposal(
                    AiProposal(
                        id = UUID.randomUUID().toString(),
                        createdAt = now,
                        updatedAt = now,
                        actionType = "CREATE_GOAL",
                        title = title,
                        explanation = "Tool call from ${provider.displayName} requires explicit user confirmation.",
                        sourceContext = "${provider.displayName} (${provider.model})",
                        priority = req.params["priority"]?.takeIf { it.isNotBlank() } ?: "medium",
                        targetDate = req.params["targetDate"]?.takeIf { it.isNotBlank() },
                        dedupKey = "TOOL_GOAL_${title.lowercase()}",
                    ),
                )
                repo.store.put("ai_proposals", prop.id, prop)
                return "Queued goal proposal \"$title\" for your approval in Proposals."
            }
        }
        return null
    }

    private fun defaultOrConfiguredBaseUrl(config: AiProviderConfig): String = when (config.type) {
        AiProviderType.GEMINI -> config.baseUrl.ifBlank { "https://generativelanguage.googleapis.com/v1beta" }.trimEnd('/')
        AiProviderType.OPENAI_COMPATIBLE -> config.baseUrl.ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        AiProviderType.ANTHROPIC -> config.baseUrl.ifBlank { "https://api.anthropic.com/v1" }.trimEnd('/')
        AiProviderType.LOCAL_DETERMINISTIC -> config.baseUrl
    }

    private fun isLocalUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host.isNotBlank() && repo.apiClient.isLocalDevelopmentHost(host)
    }

    private fun validateEndpointUrl(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull()
            ?: return "Invalid AI endpoint URL."
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host.orEmpty()
        if (scheme !in listOf("http", "https") || host.isBlank()) {
            return "AI endpoint URL must start with https:// or http://."
        }
        if (scheme != "https" && !repo.apiClient.isLocalDevelopmentHost(host)) {
            return "Remote AI endpoints must use HTTPS (plain HTTP allowed only for localhost/LAN)."
        }
        return null
    }

    private fun approxTokens(charCount: Int): Int = max(1, (charCount + 3) / 4)

    private fun estimateCostUsd(provider: AiProviderConfig, promptTokens: Int, completionTokens: Int): Double =
        (promptTokens / 1000.0) * provider.capabilities.costPer1kInputUsd +
            (completionTokens / 1000.0) * provider.capabilities.costPer1kOutputUsd

    companion object {
        const val META_KEY = "prefs.ai_platform"
    }
}
