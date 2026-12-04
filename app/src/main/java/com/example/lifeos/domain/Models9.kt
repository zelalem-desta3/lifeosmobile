package com.example.lifeos.domain

import kotlinx.serialization.Serializable

// ===================== PHASE 9.1: VOICE INTELLIGENCE =====================

@Serializable
enum class VoiceIntentKind {
    COMMAND,
    CONFIRMATION_REQUIRED,
    QUESTION,
}

@Serializable
enum class VoiceActionType {
    START_FOCUS,
    PAUSE_FOCUS,
    RESUME_FOCUS,
    RESET_FOCUS,
    NAVIGATE,
    CREATE_TASK,
    CREATE_GOAL,
    CHECKIN_HABIT,
    VOICE_JOURNAL,
    SEARCH_RECORDS,
    DAILY_BRIEFING,
    DELETE_TASK,
    LOG_WELLBEING,
    ASK_COACH,
}

@Serializable
data class ParsedVoiceIntent(
    val rawTranscript: String,
    val kind: VoiceIntentKind,
    val actionType: VoiceActionType,
    val title: String = "",
    val targetRouteKey: String? = null,
    val durationMinutes: Int? = null,
    val dueDate: String? = null,
    val priority: String = "medium",
    val searchQuery: String? = null,
    val confirmationPrompt: String? = null,
    val confidence: Double = 0.9,
    val wellbeingEnergy: Int? = null,
    val wellbeingStress: Int? = null,
    val wellbeingSleepHours: Double? = null,
)

@Serializable
data class VoiceSettings(
    val autoSpeakResponses: Boolean = true,
    val preferOfflineSpeech: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val confirmGoalCreation: Boolean = true,
    val saveVoiceJournalsToSecondBrain: Boolean = true,
)

sealed class VoiceExecutionResult {
    data class Executed(val spokenMessage: String, val navigateTo: String? = null) : VoiceExecutionResult()
    data class NeedsConfirmation(val intent: ParsedVoiceIntent, val prompt: String) : VoiceExecutionResult()
    data class Rejected(val reason: String) : VoiceExecutionResult()
}

// ===================== PHASE 9.2: MULTI-AGENT INTELLIGENCE =====================

@Serializable
enum class AgentId(val displayName: String, val responsibility: String) {
    CHIEF_INTELLIGENCE("Chief Intelligence Agent", "Central coordinator delegating specialist tasks, validating outputs & resolving conflicts"),
    STRATEGY("Strategy Agent", "Long-range goal portfolio alignment, conflict resolution & strategic pivots"),
    PRODUCTIVITY("Productivity Agent", "Daily schedule distribution, focus capacity & priority sequencing"),
    FINANCE("Finance Agent", "Cash-flow diagnostics, savings velocity & budget risk guardrails"),
    CAREER("Career Agent", "Career objective planning, skill gap evaluation & job/interview readiness"),
    LEARNING("Learning Agent", "Learning roadmaps, deliberate practice blocks & resource synthesis"),
    RESEARCH("Research Agent", "Second Brain, Knowledge Graph, Wisdom models & questionnaire synthesis"),
    KNOWLEDGE("Knowledge Agent", "Cross-module note & document indexing, cross-linking & retrieval"),
    HABIT("Habit Agent", "Habit streak protection, minimum-action fallbacks & recovery plans"),
    PROJECT_MANAGER("Project Manager Agent", "Execution project tracking, milestone dependencies & critical path review"),
    DECISION_ANALYST("Decision Analyst Agent", "Decision option weighting, reversibility checks & second-order analysis"),
    SECURITY("Security Agent", "Vault posture, encryption verification, privacy scope audit & access guardrails"),
    AUTOMATION("Automation Agent", "Workflow safety verification, trigger tuning & autonomy boundary checks"),
    SYSTEM_RELIABILITY("System Reliability Agent", "Database health, worker latency, backup readiness & telemetry audit"),
    ACCOUNTABILITY("Accountability Agent", "Execution follow-through, check-in cadence & milestone verification"),
    NETWORK_OPERATIONS("Network Operations Agent", "CIDR/VLAN planning, endpoint topology hygiene & change-window readiness"),
    DOCUMENT_INTELLIGENCE("Document Intelligence Agent", "Imported document extraction, version diffs & confidentiality enforcement"),
    TRAVEL_INTELLIGENCE("Travel Intelligence Agent", "Itinerary readiness, multi-timezone alignment & travel logistics tasks"),
    HEALTH_WELLNESS("Health & Wellness Agent", "Sleep, energy, stress balance, burnout prevention & recovery pacing"),
    COMMUNICATION_SPECIALIST("Communication Specialist Agent", "Inbox triage, thread summarization & approval-gated response drafts"),
    ASSET_MANAGEMENT("Asset Management Agent", "Hardware/network asset lifecycle, warranty tracking & infrastructure inventory"),
    MEETING_INTELLIGENCE("Meeting Intelligence Agent", "Agenda readiness, schedule conflict screening & action-item follow-through"),
    OPPORTUNITY_DISCOVERY("Opportunity Discovery Agent", "Grants, jobs & research opportunity scoring, deadline watch & prep pipelines"),
    INTEGRATION_DATA_SYNC("Integration & Sync Agent", "Connected accounts audit, pending sync queue & two-way merge integrity"),
}

@Serializable
enum class DataScope {
    GOALS,
    TASKS,
    HABITS,
    FOCUS,
    FINANCE,
    WELLBEING,
    QUESTIONNAIRES,
    KNOWLEDGE,
    CAREER_LEARNING,
    ACHIEVEMENTS,
}

@Serializable
enum class AgentTool {
    READ_GOALS,
    READ_TASKS,
    READ_HABITS,
    READ_FOCUS,
    READ_FINANCE,
    READ_WELLBEING,
    READ_CAREER_LEARNING,
    SEARCH_KNOWLEDGE,
    READ_PREDICTIONS,
    READ_PROJECTS,
    READ_DECISIONS,
    READ_SECURITY_POSTURE,
    READ_AUTOMATION,
    READ_SYSTEM_HEALTH,
    READ_DEVOPS,
    READ_DOCUMENTS,
    READ_OPPORTUNITIES,
    READ_COMMUNICATIONS,
    READ_CALENDAR_MEETINGS,
    READ_SYNC_STATUS,
    READ_EXPERIMENTS,
    PROPOSE_GOAL,
    PROPOSE_MILESTONE,
    PROPOSE_TASKS,
    PROPOSE_HABIT,
    PROPOSE_SCHEDULE,
    PROPOSE_GOAL_ADJUSTMENT,
    PROPOSE_LEARNING_PROJECT,
    PROPOSE_PROJECT_ACTION,
    PROPOSE_BUDGET_ACTION,
    PROPOSE_OPPORTUNITY_ACTION,
    LINK_KNOWLEDGE_EDGE,
    ORCHESTRATE_DELEGATION,
}

@Serializable
enum class AgentExecutionMode {
    SEQUENTIAL,
    PARALLEL,
}

@Serializable
data class AgentMessageEnvelope(
    val id: String,
    val runId: String,
    val fromAgent: AgentId,
    val toAgent: AgentId,
    val topic: String,
    val payload: String,
    val priority: String = "normal",
    val status: String = "DELIVERED",
    val createdAt: Long,
)

@Serializable
data class AgentQueueRunState(
    val runId: String,
    val objective: String,
    val mode: AgentExecutionMode,
    val status: String, // RUNNING | COMPLETED | CANCELLED | PARTIAL
    val totalAgents: Int,
    val completedAgents: Int,
    val activeAgent: String = "",
    val totalDurationMs: Long = 0L,
    val estimatedTokens: Int = 0,
    val cancelled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class AgentPermissionConfig(
    val enabledAgents: Set<AgentId> = AgentId.entries.toSet(),
    val authorizedScopes: Set<DataScope> = DataScope.entries.toSet(),
    val allowToolProposals: Boolean = true,
    val maxToolsPerAgentRun: Int = 4,
    val useGeminiEnrichment: Boolean = true,
)

@Serializable
data class AgentToolCallRecord(
    val agent: AgentId,
    val tool: AgentTool,
    val authorized: Boolean,
    val inputSummary: String,
    val outputSummary: String,
)

@Serializable
data class AgentContribution(
    val agent: AgentId,
    val findings: List<String>,
    val handoffNotes: List<String>,
    val toolCalls: List<AgentToolCallRecord>,
    val status: String = "COMPLETED",
)

@Serializable
data class ConsolidatedAgentPlan(
    val runId: String,
    val objective: String,
    val executiveSummary: String,
    val usedGemini: Boolean,
    val contributions: List<AgentContribution>,
    val proposals: List<AiProposal>,
    val generatedAt: Long,
    val executionMode: AgentExecutionMode = AgentExecutionMode.SEQUENTIAL,
    val totalDurationMs: Long = 0L,
    val estimatedTokens: Int = 0,
    val cancelled: Boolean = false,
)

// ===================== PHASE 9.3: PREDICTIVE LIFE INTELLIGENCE =====================

@Serializable
enum class PredictionDomain(val label: String) {
    GOAL_COMPLETION("Goal Completion Probability"),
    DEADLINE_RISK("Deadline Risk"),
    HABIT_ABANDONMENT("Habit Abandonment Risk"),
    TASK_DELAY("Task Delay Probability"),
    SCHEDULE_OVERLOAD("Schedule Overload"),
    FOCUS_DETERIORATION("Focus Consistency Deterioration"),
    FINANCIAL_BUDGET("Financial Budget Risk"),
    LEARNING_PROGRESS("Learning Progress Forecast"),
    CAREER_GAP("Career Gap Risk"),
    PROJECT_DELAY("Project Delay Risk"),
}

@Serializable
enum class RiskLevel { LOW, MODERATE, HIGH, CRITICAL }

@Serializable
data class LifePrediction(
    val id: String,
    val domain: PredictionDomain,
    val subjectTitle: String,
    val predictedValue: String,
    val probabilityScore: Double, // 0.0..1.0
    val riskLevel: RiskLevel,
    val confidence: Double, // 0.0..1.0
    val confidenceLabel: String,
    val supportingEvidence: List<String>,
    val assumptions: List<String>,
    val recommendedIntervention: String,
    val calculatedAt: Long,
    val basisType: PredictionBasisType = PredictionBasisType.MODEL_ESTIMATE,
    val measuredBasis: String = "",
    val uncertaintyMarginPct: Int = 15,
    val timePeriod: String = "Next 30 days",
    val limitations: String = "Model estimate derived strictly from locally stored records; external context is excluded.",
)

data class PredictiveReport(
    val predictions: List<LifePrediction>,
    val highRiskCount: Int,
    val averageConfidence: Double,
    val calculatedAt: Long,
)

// ===================== PHASE 9.4: PERSONAL KNOWLEDGE GRAPH =====================

@Serializable
enum class KnowledgeNodeType(val key: String, val label: String) {
    GOAL("goal", "Goal"),
    MILESTONE("milestone", "Milestone"),
    TASK("task", "Task"),
    PROJECT("project", "Project"),
    HABIT("habit", "Habit"),
    BOOK("book", "Book"),
    NOTE("note", "Note"),
    DECISION("decision", "Decision"),
    QUESTIONNAIRE("questionnaire", "Questionnaire"),
    LEARNING("learning", "Learning"),
    CAREER("career", "Career"),
}

@Serializable
enum class KnowledgeRelationType(val key: String, val label: String) {
    SUPPORTS("supports", "Supports"),
    BLOCKS("blocks", "Blocks"),
    DEPENDS_ON("depends_on", "Depends on"),
    DERIVED_FROM("derived_from", "Derived from"),
    PREPARES_FOR("prepares_for", "Prepares for"),
    MEASURES("measures", "Measures"),
    APPLIES_TO("applies_to", "Applies to"),
}

data class KnowledgeNode(
    val id: String,
    val type: KnowledgeNodeType,
    val title: String,
    val snippet: String,
    val tags: List<String> = emptyList(),
)

data class KnowledgeEdgeView(
    val id: String,
    val from: KnowledgeNode,
    val to: KnowledgeNode,
    val relationType: KnowledgeRelationType,
    val label: String,
    val strength: Double,
    val notes: String,
)

// ===================== PHASE 9.5: AUTOMATION STUDIO =====================

@Serializable
enum class AutomationTriggerType(val label: String) {
    TASK_COMPLETED("Task completed"),
    TASK_OVERDUE("Task overdue"),
    HABIT_MISSED("Habit missed"),
    HABIT_COMPLETED("Habit completed"),
    GOAL_MILESTONE_REACHED("Goal milestone reached"),
    FOCUS_SESSION_FINISHED("Focus session finished"),
    NEW_FINANCIAL_TRANSACTION("New financial transaction"),
    DAILY_SCHEDULE_REACHED("Daily schedule reached"),
    WEEKLY_REVIEW_SCHEDULED("Weekly review scheduled"),
    IMPORTANT_EMAIL_RECEIVED("Important email received"),
}

@Serializable
enum class AutomationConditionType(val label: String) {
    DATE_TIME_WINDOW("Hour window (e.g. 6-22)"),
    PRIORITY_AT_LEAST("Task/Goal priority at least"),
    COMPLETION_STATUS("Completion status equals"),
    GOAL_PROGRESS_BELOW("Goal progress below %"),
    AVAILABLE_TIME_AT_LEAST("Available focus minutes at least"),
    BUDGET_THRESHOLD_EXCEEDED("Expense exceeds budget threshold"),
    CUSTOM_FIELD_MATCH("Custom keyword/tag contains"),
}

@Serializable
enum class AutomationActionType(val label: String) {
    CREATE_TASK("Create task"),
    UPDATE_TASK("Update task"),
    PROPOSE_RESCHEDULING("Propose rescheduling"),
    CREATE_REMINDER("Create reminder"),
    GENERATE_REPORT("Generate report"),
    CREATE_AI_BRIEFING("Create AI briefing"),
    TRIGGER_HABIT_RECOVERY("Trigger approved habit recovery"),
    NOTIFY_USER("Notify user"),
    ANALYZE_EMAIL_AND_PROPOSE("Analyze email & propose task"),
}

@Serializable
data class AutomationCondition(
    val type: AutomationConditionType,
    val value: String,
)

@Serializable
data class AutomationAction(
    val type: AutomationActionType,
    val title: String = "",
    val detail: String = "",
    val priority: String = "medium",
    val minutesOffset: Int = 60,
)

@Serializable
data class AutomationTriggerEvent(
    val eventId: String,
    val triggerType: AutomationTriggerType,
    val sourceRecordId: String = "global",
    val sourceTitle: String = "",
    val priority: String = "medium",
    val completionStatus: String = "",
    val goalProgressPct: Double? = null,
    val availableMinutes: Int = 180,
    val transactionAmount: Double = 0.0,
    val metadataText: String = "",
    val originWorkflowId: String? = null, // prevents automation loops
    val recursionDepth: Int = 0,
    val timestampMs: Long = System.currentTimeMillis(),
)

// ===================== PHASE 9.6: PERSONAL DIGITAL TWIN =====================

@Serializable
enum class TwinScenarioDomain(val label: String) {
    DAILY_TIME_ALLOCATION("Daily Time Allocation"),
    WEEKLY_SCHEDULE("Weekly Schedule Simulation"),
    FINANCIAL_GROWTH("Financial Growth"),
    LEARNING_PROGRESS("Learning Progress"),
    GOAL_COMPLETION("Goal Completion Forecast"),
    HABIT_CONSISTENCY("Habit Consistency"),
    ALTERNATIVE_CAREER_PATH("Alternative Career Path"),
}

@Serializable
data class TwinAssumptions(
    val dailyDeepWorkHours: Double = 2.5,
    val dailyAdminHours: Double = 1.5,
    val sleepHours: Double = 7.5,
    val weeklyTasksCapacity: Int = 18,
    val startingSavings: Double = 5000.0,
    val monthlyContribution: Double = 400.0,
    val annualReturnPct: Double = 7.0,
    val learningHoursPerWeek: Double = 6.0,
    val targetSkillGapHours: Double = 120.0,
    val habitAdherencePct: Double = 85.0,
    val careerSalaryDeltaPct: Double = 25.0,
    val careerTransitionMonths: Int = 6,
    val horizonDays: Int = 90,
    val monthlyIncome: Double = 4500.0,
    val monthlyFixedExpenses: Double = 2800.0,
    val debtBalance: Double = 0.0,
    val debtAprPct: Double = 6.5,
    val goalPriorityWeight: Double = 1.0,
)

@Serializable
enum class TwinScenarioTier(val label: String) {
    CONSERVATIVE("Conservative"),
    EXPECTED("Expected"),
    AMBITIOUS("Ambitious"),
    USER_DEFINED("User-Defined"),
}

@Serializable
data class TwinSensitivityItem(
    val parameter: String,
    val impactScore: Double,
    val directionNote: String,
)

@Serializable
data class TwinScenarioTierResult(
    val tier: TwinScenarioTier,
    val headlineMetric: String,
    val riskSummary: String,
    val result: TwinSimulationResult,
)

@Serializable
data class TwinScenarioPack(
    val domain: TwinScenarioDomain,
    val tiers: List<TwinScenarioTierResult>,
    val sensitivityDrivers: List<TwinSensitivityItem>,
    val netMonthlyCashFlow: Double,
    val projectedDebtPayoffMonths: Int,
)

@Serializable
data class TwinMetricComparison(
    val metricName: String,
    val baselineValue: String,
    val alternativeValue: String,
    val deltaLabel: String,
)

@Serializable
data class TwinSimulationResult(
    val domain: TwinScenarioDomain,
    val summary: String,
    val comparisons: List<TwinMetricComparison>,
    val expectedOutcomes: List<String>,
    val risks: List<String>,
    val uncertaintyRange: String,
    val keyAssumptions: List<String>,
)

// ===================== PHASE 9.7: CAREER & LEARNING INTELLIGENCE =====================

@Serializable
data class CareerObjective(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val title: String,
    val targetRole: String = "",
    val targetCompanyOrDomain: String = "",
    val targetDate: String? = null,
    val requiredSkills: List<String> = emptyList(),
    val status: String = "Active", // Active | Paused | Achieved
    val notes: String = "",
)

@Serializable
data class SkillItem(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val name: String,
    val category: String = "Technical",
    val currentLevel: Int = 2, // 1..5
    val targetLevel: Int = 4, // 1..5
    val practiceHoursLogged: Double = 0.0,
    val lastPracticedDate: String? = null,
)

data class SkillGapItem(
    val skillName: String,
    val currentLevel: Int,
    val targetLevel: Int,
    val gapLevels: Int,
    val estimatedHoursToClose: Int,
    val linkedObjectiveTitle: String,
)

@Serializable
data class LearningRoadmap(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val title: String,
    val careerObjectiveId: String? = null,
    val phases: List<String> = emptyList(),
    val completedPhases: List<String> = emptyList(),
    val estimatedTotalHours: Int = 40,
    val completedHours: Int = 0,
)

@Serializable
data class CertificationItem(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val title: String,
    val issuer: String = "",
    val targetDate: String? = null,
    val readinessPct: Int = 0,
    val status: String = "In Progress", // Planned | In Progress | Earned
)

@Serializable
data class LearningResource(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val title: String,
    val kind: String = "Course", // Course | Book | Paper | Video | Docs
    val url: String = "",
    val progressPct: Int = 0,
    val relatedSkill: String = "",
)

@Serializable
data class PortfolioProject(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val title: String,
    val stack: String = "",
    val outcomeProof: String = "",
    val link: String = "",
    val status: String = "Building", // Planned | Building | Shipped
)

@Serializable
data class InterviewPrepItem(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val question: String,
    val category: String = "System Design", // Behavioral | Coding | System Design | Leadership
    val starNotes: String = "",
    val confidenceScore: Int = 3, // 1..5
)

@Serializable
data class JobApplication(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val company: String,
    val role: String,
    val stage: String = "Wishlist", // Wishlist | Applied | Interview | Offer | Closed
    val appliedDate: String? = null,
    val notes: String = "",
)

data class CareerLearningAnalytics(
    val activeObjectives: Int,
    val totalSkills: Int,
    val averageProficiency: Double,
    val openSkillGaps: Int,
    val totalPracticeHours: Double,
    val roadmapProgressPct: Int,
    val certificationsEarned: Int,
    val activeApplications: Int,
    val interviewReadinessPct: Int,
)

// ===================== PHASE 9.8: DEVICE INTEGRATION =====================

data class DeviceIntegrationStatus(
    val id: String,
    val name: String,
    val availableOnDevice: Boolean,
    val permissionGranted: Boolean,
    val permissionName: String? = null,
    val summary: String,
    val degradedFallback: String,
    val userEnabled: Boolean = true,
)

data class DeviceCalendarEvent(
    val id: String,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val location: String = "",
)

data class DeviceUsageSummary(
    val available: Boolean,
    val totalForegroundMinutesToday: Int,
    val topPackages: List<Pair<String, Int>>,
    val note: String,
)

@Serializable
data class LocationReminderRule(
    val id: String,
    val label: String,
    val radiusMeters: Int = 250,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val enabled: Boolean = true,
)

data class DeviceIntegrationSnapshot(
    val statuses: List<DeviceIntegrationStatus>,
    val calendarEvents: List<DeviceCalendarEvent>,
    val usageSummary: DeviceUsageSummary,
    val bluetoothAudioConnected: Boolean,
    val bluetoothAudioLabels: List<String>,
    val lastKnownCoarseLocation: String?,
)

// ===================== PHASE 9.9: ACHIEVEMENTS & ACCOUNTABILITY =====================

data class AchievementCatalogItem(
    val key: String,
    val title: String,
    val description: String,
    val category: String, // Goal | Focus | Habit | Recovery
    val xp: Int,
    val unlocked: Boolean,
    val unlockedAt: Long? = null,
    val progressLabel: String = "",
)

data class PersonalRecordsSummary(
    val longestHabitStreak: Int,
    val highestDailyScore: Int,
    val totalFocusMinutes: Int,
    val completedGoalsCount: Int,
    val gracefulRecoveriesCount: Int,
)

data class ChallengeProgress(
    val id: String,
    val timeframe: String, // Weekly | Monthly
    val title: String,
    val current: Int,
    val target: Int,
    val xpReward: Int,
) {
    val completed: Boolean get() = current >= target
    val fraction: Float get() = if (target <= 0) 0f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

data class AchievementDashboardState(
    val totalXp: Int,
    val level: Int,
    val xpInCurrentLevel: Int,
    val xpForNextLevel: Int,
    val achievements: List<AchievementCatalogItem>,
    val personalRecords: PersonalRecordsSummary,
    val challenges: List<ChallengeProgress>,
    val antiOverworkNote: String,
)

// ===================== PHASE 9.10: SELF-DIAGNOSTICS & RELIABILITY =====================

enum class HealthCheckStatus { HEALTHY, DEGRADED, FAILING }

data class HealthCheckItem(
    val id: String,
    val title: String,
    val category: String,
    val status: HealthCheckStatus,
    val detail: String,
    val recoveryActionLabel: String? = null,
)

data class SystemHealthDashboard(
    val overallStatus: HealthCheckStatus,
    val checks: List<HealthCheckItem>,
    val checkedAt: Long,
    val lastCrashSummary: String?,
    val unresolvedErrorCount: Int,
)
