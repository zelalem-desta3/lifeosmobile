package com.example.lifeos.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class Outcome(
    val description: String? = null,
    val metric: String? = null,
    val unit: String? = null,
    val targetValue: Double? = null,
    val currentValue: Double? = null,
)

@Serializable
data class Goal(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val description: String? = null,
    val category: String = "personal",
    val priority: String = "medium", // low | medium | high | critical
    val status: String = "active", // active | completed | archived | paused | cancelled
    val motivation: String? = null,
    val targetDate: String? = null,
    val completedAt: Long? = null,
    val outcome: Outcome? = null,
)

@Serializable
data class Milestone(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val goalId: String,
    val title: String,
    val targetDate: String? = null,
    val completed: Boolean = false,
    val completedAt: Long? = null,
)

@Serializable
data class TaskItem(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val goalId: String? = null,
    val milestoneId: String? = null,
    val status: String = "not_started", // not_started | in_progress | completed | skipped | cancelled
    val priority: String = "medium", // low | medium | high | critical
    val dueAt: String? = null,
    val estimatedMinutes: Int? = null,
    val completedAt: Long? = null,
    val scheduledStartHour: Int? = null, // 0..23 optional slot
    val isManualSchedule: Boolean = false,
    val subtasks: List<SubTaskItem> = emptyList(),
    val dependsOnTaskIds: List<String> = emptyList(),
    val recurrence: String = "none", // none | daily | weekdays | weekly | monthly
    val actualMinutes: Int? = null,
    val contextTag: String = "",
    val notes: String = "",
)

@Serializable
data class Evidence(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val goalId: String,
    val note: String? = null,
    val value: Double? = null,
    val prevCurrent: Double? = null,
    val unit: String? = null,
    val link: String? = null,
)

@Serializable
data class Checkin(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val goalId: String,
    val dateKey: String,
    val status: String = "on_track", // on_track | behind | blocked | completed
    val nextAction: String? = null,
    val blocker: String? = null,
)

@Serializable
data class Reminder(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val refKind: String = "custom", // goal | milestone | task | custom
    val refId: String? = null,
    val fireAt: String,
    val repeat: String = "none", // none | daily | weekly
    val cancelled: Boolean = false,
)

@Serializable
data class Habit(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val cadence: String = "daily", // daily | weekly | custom
    val why: String? = null,
    val startedAt: String? = null,
    val journeyDays: Int = 21, // 21 | 42 | 63
    val minimumAction: String? = null,
    val active: Boolean = true,
    val measurementMethod: String = "checkbox", // checkbox | count | minutes
    val target: Double? = null,
    val scheduledTime: String? = null, // HH:MM optional target hour for early win detection
    val pausedUntilDate: String? = null, // YYYY-MM-DD when habit plan is delayed without breaking streak
    val delayReason: String? = null,
    val recurrenceDays: List<Int> = emptyList(), // ISO day of week 1(Mon)..7(Sun) for custom recurrence
    val intervalDays: Int = 1, // every N days when cadence == custom & recurrenceDays empty
    val dependsOnHabitId: String? = null, // optional anchor/preceding habit
    val preferredWindow: String = "any", // morning | afternoon | evening | any
)

@Serializable
data class HabitLog(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val habitId: String,
    val dateKey: String,
    val value: Double? = null,
    val note: String? = null,
    val timingStatus: String = "on_time", // early | on_time | delayed | recovered
)

@Serializable
data class CoachMessage(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val role: String, // user | assistant
    val content: String,
    val status: String = "sent", // sent | pending | failed
    val goalId: String? = null,
)

@Serializable
data class QuestionnaireRun(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val familyId: String,
    val goalId: String? = null,
    val answers: Map<String, JsonElement> = emptyMap(),
    val status: String = "draft", // draft | completed
)

@Serializable
data class VaultIndexItem(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val type: String = "Account", // Account | Recovery code | API Key | Other
    val version: Int = 1,
)

@Serializable
data class VaultSecret(
    val account: String = "",
    val username: String = "",
    val secret: String = "",
    val note: String = "",
)

@Serializable
data class SubTaskItem(
    val id: String,
    val title: String,
    val done: Boolean = false,
)

@Serializable
data class FeatureRecord(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val fields: Map<String, String> = emptyMap(),
    val status: String = "",
    val subtasks: List<SubTaskItem> = emptyList(),
)

@Serializable
data class WorkspaceRecord(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val slug: String,
    val values: Map<String, String> = emptyMap(),
)

@Serializable
data class BookHighlight(
    val id: String,
    val chapterId: String,
    val excerpt: String,
    val note: String = "",
    val createdAt: Long = 0L,
)

@Serializable
data class BookProgress(
    val id: String, // bookId
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val chapterId: String? = null,
    val readChapters: List<String> = emptyList(),
    val notes: String? = null,
    val fontSizeLevel: Int = 1, // 0..3 -> A..A+++
    val status: String = "reading", // want_to_read | reading | completed
    val bookmarks: List<String> = emptyList(),
    val highlights: List<BookHighlight> = emptyList(),
    val lineSpacingLevel: Int = 1, // 0..2
    val readerSurface: String = "theme", // theme | midnight | sepia | paper
    val dailyGoalMinutes: Int = 20,
    val minutesReadToday: Int = 0,
    val lastReadDateKey: String? = null,
    val linkedGoalId: String? = null,
    val linkedSkillId: String? = null,
    val challengeTargetBooks: Int = 12,
)

// Bundled assets models
@Serializable
data class Chapter(
    val id: String,
    val part: String? = null,
    val title: String,
    val tool: String? = null,
    val body: List<String> = emptyList(),
    val keyIdeas: List<String> = emptyList(),
    val exercise: String? = null,
    val reflection: String? = null,
    val example: String? = null,
)

@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val tagline: String,
    val icon: String = "book",
    val kind: String = "notes", // condensed | notes
    val fullWords: Int? = null,
    val note: String = "",
    val chapters: List<Chapter> = emptyList(),
    val category: String = "Personal Development",
    val difficulty: String = "Intermediate",
    val rating: Double? = null,
    val ratingSource: String? = null,
    val publishedYear: Int? = null,
    val previewUrl: String? = null,
    val infoUrl: String? = null,
    val sourceProvider: String = "LIFEOS Curated",
)

@Serializable
data class QuestionOption(
    val value: String,
    val label: String,
)

@Serializable
data class QuestionValidation(
    val min: Double? = null,
    val max: Double? = null,
    val minLength: Int? = null,
    val maxLength: Int? = null,
    val minSelections: Int? = null,
)

@Serializable
data class QuestionCondition(
    val questionId: String,
    val operator: String,
    val value: JsonElement? = null,
)

@Serializable
data class ConditionGroup(
    val all: List<JsonElement> = emptyList(),
    val any: List<JsonElement> = emptyList(),
)

@Serializable
data class TemplateQuestion(
    val id: String,
    val section: String,
    val order: Int,
    val type: String,
    val label: String,
    val required: Boolean = false,
    val description: String? = null,
    val options: List<QuestionOption> = emptyList(),
    val validation: QuestionValidation? = null,
    val conditions: List<QuestionCondition> = emptyList(),
    val visibleWhen: ConditionGroup? = null,
)

@Serializable
data class TemplateSection(
    val id: String,
    val title: String,
    val order: Int,
)

@Serializable
data class Template(
    val familyId: String,
    val name: String,
    val description: String,
    val category: String,
    val version: Int = 1,
    val sections: List<TemplateSection> = emptyList(),
    val questions: List<TemplateQuestion> = emptyList(),
)

@Serializable
data class WisdomAdvisor(
    val id: String,
    val name: String,
    val voice: String,
    val lens: String,
    val opens: String,
)

@Serializable
data class BurnoutDimension(
    val id: String,
    val name: String,
    val prompt: String,
    val meaning: String,
)

@Serializable
data class CognitiveBias(
    val id: String,
    val quadrant: String,
    val name: String,
    val description: String,
    val check: String,
    val defense: String,
)

@Serializable
data class DarkTactic(
    val id: String,
    val name: String,
    val look: String,
    val defense: String,
)

@Serializable
data class FearSettingStep(
    val step: Int,
    val prompt: String,
)

@Serializable
data class FourHorseman(
    val id: String,
    val name: String,
    val look: String,
    val antidote: String,
)

@Serializable
data class MentalModel(
    val id: String,
    val name: String,
    val prompt: String,
)

@Serializable
data class DyingRegret(
    val id: String,
    val text: String,
)

@Serializable
data class SchwartzValue(
    val id: String,
    val name: String,
    val desc: String,
)

@Serializable
data class WisdomData(
    @SerialName("ADVISOR_PERSONAS") val advisors: List<WisdomAdvisor> = emptyList(),
    @SerialName("BURNOUT_DIMENSIONS") val burnoutDimensions: List<BurnoutDimension> = emptyList(),
    @SerialName("COGNITIVE_BIASES") val cognitiveBiases: List<CognitiveBias> = emptyList(),
    @SerialName("DARK_TACTICS") val darkTactics: List<DarkTactic> = emptyList(),
    @SerialName("FEAR_SETTING_PROMPTS") val fearSettingPrompts: List<FearSettingStep> = emptyList(),
    @SerialName("FOUR_HORSEMEN") val fourHorsemen: List<FourHorseman> = emptyList(),
    @SerialName("MENTAL_MODELS") val mentalModels: List<MentalModel> = emptyList(),
    @SerialName("REGRETS_OF_DYING") val regretsOfDying: List<DyingRegret> = emptyList(),
    @SerialName("SCHWARTZ_VALUES") val schwartzValues: List<SchwartzValue> = emptyList(),
    @SerialName("SHADOW_PROMPTS") val shadowPrompts: List<String> = emptyList(),
)

@Serializable
data class WorkspaceField(
    val key: String,
    val label: String,
    val type: String = "text", // text | number | date | select | textarea | checkbox
    val required: Boolean = false,
    val options: List<String> = emptyList(),
)

@Serializable
data class WorkspaceDef(
    val slug: String,
    val title: String,
    val description: String,
    val fields: List<WorkspaceField> = emptyList(),
)

@Serializable
data class DailyReflection(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val dateKey: String,
    val period: String = "night", // morning | night
    val score: Int = 0,
    val winsSummary: String = "",
    val gratitude: String = "",
    val tomorrowTopOne: String = "",
    val celebratedAt: Long = 0L,
)

@Serializable
data class DecisionCriterion(
    val id: String,
    val name: String,
    val weight: Int = 5, // 1..10
)

@Serializable
data class DecisionOption(
    val id: String,
    val name: String,
    val note: String = "",
    val scores: Map<String, Int> = emptyMap(), // criterionId -> 1..10
)

@Serializable
data class DecisionRecord(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val context: String = "",
    val status: String = "Evaluating", // Evaluating | Decided | Reviewed
    val criteria: List<DecisionCriterion> = emptyList(),
    val options: List<DecisionOption> = emptyList(),
    val chosenOptionId: String? = null,
    val biasCheck: String = "",
)

@Serializable
data class FearSettingWorksheet(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val title: String,
    val defineFears: String = "",
    val preventSteps: String = "",
    val repairSteps: String = "",
    val inactionCost: String = "",
    val nextAction: String = "",
)

@Serializable
data class FocusPresetItem(
    val id: String,
    val label: String,
    val minutes: Int,
)

@Serializable
data class AiProposalTaskSpec(
    val title: String,
    val priority: String = "medium",
    val dueDate: String? = null,
    val estimatedMinutes: Int? = null,
    val startHour: Int? = null,
)

@Serializable
data class AiProposal(
    val id: String,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val messageId: String = "",
    val actionType: String = "CREATE_TASKS", // CREATE_GOAL | CREATE_MILESTONE | CREATE_TASKS | CREATE_HABIT | RESCHEDULE_TASKS | BUILD_DAILY_SCHEDULE | GENERATE_WEEKLY_PLAN | RECOMMEND_GOAL_ADJUSTMENT
    val title: String = "",
    val explanation: String = "",
    val sourceContext: String = "LIFEOS Personal Intelligence",
    val validationErrors: List<String> = emptyList(),
    val isValid: Boolean = true,
    val status: String = "PENDING", // PENDING | APPROVED | REJECTED
    // Structured payload fields
    val goalId: String? = null,
    val priority: String = "medium",
    val category: String = "personal",
    val dueDate: String? = null,
    val targetDate: String? = null,
    val estimatedMinutes: Int? = null,
    val minimumAction: String? = null,
    val journeyDays: Int = 21,
    val cadence: String = "daily",
    val tasksBatch: List<AiProposalTaskSpec> = emptyList(),
    val recommendedStatus: String? = null,
    val dedupKey: String = "",
)

