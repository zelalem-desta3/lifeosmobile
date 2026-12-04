package com.example.lifeos.domain

import kotlinx.serialization.Serializable

// ===================== LIFEOS 10.0 DOMAIN MODELS =====================

@Serializable
enum class AiProviderType(val label: String) {
    GEMINI("Google Gemini"),
    OPENAI_COMPATIBLE("OpenAI-Compatible HTTP"),
    ANTHROPIC("Anthropic Claude"),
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
                id = "anthropic_claude",
                type = AiProviderType.ANTHROPIC,
                displayName = "Anthropic Claude",
                baseUrl = "https://api.anthropic.com/v1",
                model = "claude-3-5-haiku-latest",
                enabled = false,
                priority = 3,
                capabilities = AiModelCapabilities(
                    supportsToolCalling = true,
                    supportsJsonMode = true,
                    maxContextTokens = 200_000,
                    costPer1kInputUsd = 0.0008,
                    costPer1kOutputUsd = 0.004,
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
    EMAIL_TRIAGE("Important Emails & Briefings"),
    TIME_BLOCKS("Calendar Events & 90m Blocks"),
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

@Serializable
enum class TodayWidgetId(val title: String) {
    HERO_SCORE("Daily Victory & Summary"),
    LIVE_FOCUS("Live Focus Session"),
    ALERTS_STRIP("Important Alerts & Proposals"),
    NEXT_BEST_ACTION("Next Best Action"),
    QUICK_CAPTURE("Quick Task Capture"),
    DAILY_CHECKIN("Daily Reflection & Energy"),
    AI_BRIEFING("AI Daily Briefing"),
    UPCOMING_AGENDA("Upcoming Events & Deadlines"),
    HABITS("Active Habits"),
    GOALS("Active Goals"),
    EXPLORE_MODULES("Explore Modules"),
}

@Serializable
data class TodayLayoutConfig(
    val orderedWidgets: List<TodayWidgetId> = TodayWidgetId.entries.toList(),
    val hiddenWidgets: Set<TodayWidgetId> = emptySet(),
) {
    fun visibleOrderedWidgets(): List<TodayWidgetId> {
        val complete = orderedWidgets + TodayWidgetId.entries.filter { it !in orderedWidgets }
        return complete.filter { it !in hiddenWidgets }
    }
}

// ===================== LIFEOS X CONTROL PLANE & TELEMETRY =====================

@Serializable
enum class MemoryTier(val label: String, val description: String) {
    SHORT_TERM("Short-Term", "Session scratchpad & recent conversational context"),
    LONG_TERM("Long-Term", "Consolidated durable context across weeks/months"),
    EPISODIC("Episodic", "Specific dated events, milestones, and focus outcomes"),
    SEMANTIC("Semantic", "General domain facts, skill profiles, and mental models"),
    PREFERENCE("Preference", "Explicit scheduling, lifestyle, and workflow preferences"),
}

@Serializable
enum class AutonomyLevel(
    val levelIndex: Int,
    val label: String,
    val description: String,
) {
    LEVEL_0_OBSERVE(0, "L0 · Observe Only", "Read-only diagnostics and manual coaching; zero autonomous changes."),
    LEVEL_1_ASSIST(1, "L1 · Assist & Suggest", "Creates proposals and reminders for review; never modifies records."),
    LEVEL_2_SAFE_EXECUTION(2, "L2 · Bounded Safe Actions", "Can auto-create daily briefings and reschedule tasks cleanly; destructive/financial/goal actions still require approval."),
    LEVEL_3_PROACTIVE_PLANNING(3, "L3 · Proactive Planning", "Auto-runs multi-agent planning & habit 2-min fallback recovery; critical actions still gated."),
    LEVEL_4_BOUNDED_WORKFLOWS(4, "L4 · Bounded Workflows", "Executes approved low-risk workflows automatically within daily caps; financial, security, and destructive changes remain confirmation-gated."),
}

@Serializable
data class AutonomyState(
    val level: AutonomyLevel = AutonomyLevel.LEVEL_1_ASSIST,
    val globalPaused: Boolean = false,
    val emergencyStopped: Boolean = false,
    val allowTaskReschedule: Boolean = true,
    val allowHabitRecovery: Boolean = true,
    val allowBriefingAutoRun: Boolean = true,
    val requireConfirmFinancial: Boolean = true,
    val requireConfirmSecurity: Boolean = true,
    val requireConfirmDestructive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class DeviceIntegrationPrefs(
    val enabledAdapters: Map<String, Boolean> = mapOf(
        "calendar" to true,
        "health_connect" to true,
        "speech" to true,
        "tts" to true,
        "usage_stats" to true,
        "notifications" to true,
        "bluetooth_audio" to true,
        "location_reminders" to true,
    ),
) {
    fun isEnabled(adapterId: String): Boolean = enabledAdapters[adapterId] ?: true
}

data class SelfImprovementRecommendation(
    val id: String,
    val subsystem: String,
    val finding: String,
    val recommendedAction: String,
    val severity: HealthCheckStatus,
)

data class PerformanceTelemetry(
    val avgAiLatencyMs: Long,
    val slowAiCallsCount: Int,
    val automationFailureRatePct: Int,
    val dirtySyncBacklog: Int,
    val activeRecordsCount: Int,
    val recommendations: List<SelfImprovementRecommendation>,
)


