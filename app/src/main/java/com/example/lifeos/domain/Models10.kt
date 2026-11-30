package com.example.lifeos.domain

import kotlinx.serialization.Serializable

// ===================== LIFEOS 10.0 DOMAIN MODELS =====================

@Serializable
enum class AiProviderType(val label: String) {
    GEMINI("Google Gemini"),
    OPENAI_COMPATIBLE("OpenAI-Compatible HTTP"),
    LOCAL_DETERMINISTIC("Local Offline Engine"),
}

@Serializable
data class AiModelCapabilities(
    val supportsToolCalling: Boolean = true,
    val supportsJsonMode: Boolean = true,
    val supportsStreaming: Boolean = false,
    val maxContextTokens: Int = 32_768,
    val costPer1kInputUsd: Double = 0.0,
    val costPer1kOutputUsd: Double = 0.0,
)

@Serializable
data class AiProviderConfig(
    val id: String,
    val type: AiProviderType,
    val displayName: String,
    val baseUrl: String = "",
    val model: String = "",
    val enabled: Boolean = true,
    val priority: Int = 1,
    val maxTokens: Int = 1400,
    val temperature: Double = 0.45,
    val capabilities: AiModelCapabilities = AiModelCapabilities(),
)

@Serializable
data class AiMemoryPrivacyConfig(
    val enableMemoryRecall: Boolean = true,
    val autoSaveFacts: Boolean = true,
    val sendMemoriesToRemoteProviders: Boolean = true,
    val excludedCategories: Set<String> = emptySet(),
)

@Serializable
data class AiPlatformPrefs(
    val activeProviderId: String = "gemini_default",
    val enableFallbackChain: Boolean = true,
    val enableStructuredToolCalling: Boolean = true,
    val providers: List<AiProviderConfig> = defaultProviders(),
    val memoryPrivacy: AiMemoryPrivacyConfig = AiMemoryPrivacyConfig(),
) {
    companion object {
        fun defaultProviders(): List<AiProviderConfig> = listOf(
            AiProviderConfig(
                id = "gemini_default",
                type = AiProviderType.GEMINI,
                displayName = "Google Gemini",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta",
                model = "gemini-3.1-flash-lite",
                enabled = true,
                priority = 1,
                capabilities = AiModelCapabilities(
                    supportsToolCalling = true,
                    supportsJsonMode = true,
                    maxContextTokens = 1_000_000,
                    costPer1kInputUsd = 0.0001,
                    costPer1kOutputUsd = 0.0004,
                ),
            ),
            AiProviderConfig(
                id = "openai_custom",
                type = AiProviderType.OPENAI_COMPATIBLE,
                displayName = "OpenAI-Compatible / Local LLM",
                baseUrl = "https://api.openai.com/v1",
                model = "gpt-4o-mini",
                enabled = false,
                priority = 2,
                capabilities = AiModelCapabilities(
                    supportsToolCalling = true,
                    supportsJsonMode = true,
                    maxContextTokens = 128_000,
                    costPer1kInputUsd = 0.00015,
                    costPer1kOutputUsd = 0.0006,
                ),
            ),
            AiProviderConfig(
                id = "local_offline",
                type = AiProviderType.LOCAL_DETERMINISTIC,
                displayName = "LIFEOS Offline Engine",
                baseUrl = "local://deterministic",
                model = "lifeos-rules-v10",
                enabled = true,
                priority = 99,
                capabilities = AiModelCapabilities(
                    supportsToolCalling = true,
                    supportsJsonMode = true,
                    maxContextTokens = 64_000,
                    costPer1kInputUsd = 0.0,
                    costPer1kOutputUsd = 0.0,
                ),
            ),
        )
    }
}

data class AiProviderTestResult(
    val providerId: String,
    val reachable: Boolean,
    val latencyMs: Long,
    val message: String,
)

data class AiToolExecutionTrace(
    val toolId: String,
    val status: String,
    val outputSummary: String,
)

data class AiPlatformResponse(
    val text: String,
    val usedProviderId: String,
    val usedProviderType: AiProviderType,
    val usedModel: String,
    val fallbackTriggered: Boolean,
    val promptTokens: Int,
    val completionTokens: Int,
    val estimatedCostUsd: Double,
    val latencyMs: Long,
    val recalledMemoryCount: Int,
    val toolTraces: List<AiToolExecutionTrace> = emptyList(),
    val error: String? = null,
)

// ===================== UNIVERSAL TOOL EXECUTION =====================

@Serializable
data class ToolParamSpec(
    val name: String,
    val type: String, // string | int | double | boolean
    val required: Boolean = false,
    val description: String = "",
)

data class UniversalToolSpec(
    val toolId: String,
    val name: String,
    val description: String,
    val requiredScope: DataScope,
    val isWriteAction: Boolean = false,
    val requiresConfirmationByDefault: Boolean = false,
    val defaultTimeoutMs: Long = 5_000L,
    val params: List<ToolParamSpec> = emptyList(),
)

data class UniversalToolRequest(
    val toolId: String,
    val params: Map<String, String> = emptyMap(),
    val callerType: String = "UI", // COACH | VOICE | AGENT | AUTOMATION | UI
    val callerId: String = "",
    val dedupKey: String = "",
    val confirmed: Boolean = false,
    val timeoutMs: Long? = null,
)

data class UniversalToolOutcome(
    val executionId: String,
    val toolId: String,
    val status: String, // SUCCEEDED | FAILED | DENIED | TIMEOUT | CANCELLED | VALIDATION_FAILED | CONFIRMATION_REQUIRED | DEDUP_SKIPPED
    val authorized: Boolean,
    val outputText: String,
    val structuredData: Map<String, String> = emptyMap(),
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
)

// ===================== PREDICTIVE & PERFORMANCE REPORT 10.0 =====================

@Serializable
enum class PredictionBasisType(val label: String) {
    MEASURED_DATA("Measured History"),
    MODEL_ESTIMATE("Model Estimate"),
}

data class PersonalPerformanceReport(
    val periodLabel: String, // Weekly | Monthly
    val generatedAt: Long,
    val executionRatePct: Int,
    val habitConsistencyPct: Int,
    val focusMinutesTotal: Int,
    val reflectionCount: Int,
    val avgReflectionMood: Double?,
    val netFinanceCashFlow: Double,
    val timeBalanceScore: Int,
    val measuredHighlights: List<String>,
    val modelForecasts: List<String>,
    val topRisks: List<String>,
    val recommendedFocus: String,
)

// ===================== AUTOMATION 10.0 =====================

data class AutomationDryRunResult(
    val workflowId: String,
    val workflowName: String,
    val version: Int,
    val emergencyKilled: Boolean,
    val workflowEnabled: Boolean,
    val userPermitted: Boolean,
    val conditionsMatched: Boolean,
    val withinDailyCap: Boolean,
    val loopSafe: Boolean,
    val simulatedActions: List<String>,
    val summary: String,
)

// ===================== CROSS-MODULE DUPLICATE & PROVENANCE =====================

data class DuplicateCandidate(
    val collection: String,
    val idA: String,
    val idB: String,
    val titleA: String,
    val titleB: String,
    val similarityScore: Double,
)

// ===================== COMMAND CENTER 10.0 =====================

@Serializable
enum class CommandCenterWidgetId(val title: String) {
    OS_HERO("Personal OS Score & Quick Actions"),
    NEXT_BEST_ACTION("Next Best Action"),
    FOCUS_TIMER("Live Focus Timer"),
    PREDICTIVE_PULSE("Predictive & Estimate Pulse"),
    AUTOMATION_GUARD("Automation Status & Kill Switch"),
    TODAY_TASKS("Today's Priority Tasks"),
    TODAY_HABITS("Today's Habits"),
    GOAL_PROGRESS("Goal Progress"),
    WEEKLY_TREND("6-Week Execution Trend"),
    SYSTEM_SCORECARDS("System Scorecards"),
}

@Serializable
data class CommandCenterLayoutConfig(
    val orderedWidgets: List<CommandCenterWidgetId> = CommandCenterWidgetId.entries.toList(),
    val hiddenWidgets: Set<CommandCenterWidgetId> = emptySet(),
    val showMeasuredVsEstimateBadges: Boolean = true,
) {
    fun visibleOrderedWidgets(): List<CommandCenterWidgetId> {
        val complete = orderedWidgets + CommandCenterWidgetId.entries.filter { it !in orderedWidgets }
        return complete.filter { it !in hiddenWidgets }
    }
}
