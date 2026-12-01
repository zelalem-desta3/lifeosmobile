package com.example.lifeos.domain

import kotlinx.serialization.Serializable

/**
 * Isolated Feature Flags for all LIFEOS X Experience & Engagement modules.
 * Disabling any flag safely hides or degrades the feature without breaking core LifeOS operations.
 */
enum class LifeXFeatureFlag(
    val key: String,
    val title: String,
    val description: String,
    val phaseGroup: String,
) {
    LIFE_RPG("life_rpg", "Life RPG", "Unified XP, domain orbs, levels & growth progression", "Engagement"),
    AI_MISSION_CONTROL("ai_mission_control", "AI Mission Control", "Live multi-agent HUD, tool monitor & approval deck", "Intelligence"),
    PERSONAL_UNIVERSE("personal_universe", "Personal Universe", "Interactive 6-world cosmic map of your whole life", "Core Experience"),
    SKILL_TREE("skill_tree", "Skill Tree & Mastery Lab", "Visual skill paths, lessons, practical labs & quizzes", "Mastery"),
    VOICE_COMMAND_CENTER("voice_command_center", "Voice Command Center", "Spoken briefings, focus commands & search", "Interface"),
    LIFE_TIMELINE("life_timeline", "Life Timeline & Replay", "Chronological replay across Day, Week, Month & Year", "Reflection"),
    DISCOVERY_ENGINE("discovery_engine", "Discovery Engine", "Cross-record insight connections & forgotten knowledge", "Intelligence"),
    DAILY_MISSIONS("daily_missions", "Daily Missions & Campaigns", "Adaptive daily missions & weekly milestone campaigns", "Engagement"),
    FOCUS_ROOMS("focus_rooms", "Immersive Focus Rooms", "Acoustic focus presets, ambient modes & session goals", "Execution"),
    DECISION_ARENA("decision_arena", "Decision Arena", "Side-by-side scenario risks, upside & opportunity cost", "Strategy"),
    WEALTH_BUILDER("wealth_builder", "Wealth Builder", "Visual savings, debt payoff & financial missions", "Finance"),
    RESEARCH_RADAR("research_radar", "Personal Research Radar", "Tracked subjects, findings & project cross-links", "Knowledge"),
    ACHIEVEMENT_MUSEUM("achievement_museum", "Achievement Museum", "Gallery of completed projects, labs & breakthroughs", "Engagement"),
    AUTOMATION_MARKETPLACE("automation_marketplace", "Automation Marketplace", "One-tap personal automation workflow templates", "Automation"),
    ENERGY_RECOVERY("energy_recovery", "Energy & Recovery", "Cognitive load balance & anti-burnout pacing", "Wellbeing");

    companion object {
        fun fromKey(raw: String): LifeXFeatureFlag? = entries.firstOrNull { it.key == raw }
    }
}

@Serializable
data class FeatureFlagsConfig(
    val disabledFlags: Set<String> = emptySet(),
    val updatedAt: Long = 0L,
) {
    fun isEnabled(flag: LifeXFeatureFlag): Boolean = flag.key !in disabledFlags

    fun withFlag(flag: LifeXFeatureFlag, enabled: Boolean, now: Long = System.currentTimeMillis()): FeatureFlagsConfig {
        val next = if (enabled) disabledFlags - flag.key else disabledFlags + flag.key
        return copy(disabledFlags = next, updatedAt = now)
    }
}

@Serializable
data class RollbackCheckpoint(
    val id: String,
    val label: String,
    val featureFlags: FeatureFlagsConfig,
    val createdAt: Long,
)

data class LifeXPluginSpec(
    val id: String,
    val flag: LifeXFeatureFlag,
    val title: String,
    val version: String,
    val capabilities: List<String>,
    val offlineCapable: Boolean = true,
)

// ==================== PERSONAL UNIVERSE ====================

enum class UniverseWorldId(
    val key: String,
    val title: String,
    val tagline: String,
    val colorHex: Long,
) {
    KNOWLEDGE("knowledge", "Knowledge World", "Notes, books, wisdom & research discoveries", 0xFF38BDF8),
    CAREER("career", "Career World", "Skills, objectives, mastery labs & portfolio proof", 0xFFA78BFA),
    WEALTH("wealth", "Wealth World", "Cash flow, budgets, debt reduction & savings missions", 0xFFF59E0B),
    PRODUCTIVITY("productivity", "Productivity World", "Tasks, focus sprints & project momentum", 0xFF34D399),
    GROWTH("growth", "Growth World", "Habits, energy recovery, life RPG & resilience", 0xFFEC4899),
    STRATEGY("strategy", "Strategy World", "Goals, weighted decisions & future scenarios", 0xFF60A5FA);
}

data class UniverseNodeItem(
    val id: String,
    val label: String,
    val worldId: UniverseWorldId,
    val weight: Float,
    val status: String,
)

data class UniverseEdgeLink(
    val fromWorld: UniverseWorldId,
    val toWorld: UniverseWorldId,
    val strength: Float,
    val reason: String,
)

data class UniverseWorldState(
    val worldId: UniverseWorldId,
    val title: String,
    val tagline: String,
    val luminosityScore: Int, // 0..100
    val nodeCount: Int,
    val activeHighlights: List<String>,
    val nextBestMove: String,
    val impactExplanation: String,
    val nodes: List<UniverseNodeItem>,
)

data class PersonalUniverseSnapshot(
    val totalCosmicPower: Int,
    val dominantWorld: UniverseWorldId,
    val worlds: List<UniverseWorldState>,
    val crossWorldEdges: List<UniverseEdgeLink>,
    val systemNarrative: String,
    val generatedAt: Long,
)

// ==================== SKILL TREE & MASTERY LAB ====================

enum class SkillDomain(val key: String, val label: String) {
    PROGRAMMING("programming", "Programming"),
    CYBERSECURITY("cybersecurity", "Cybersecurity"),
    NETWORKING("networking", "Networking"),
    AI_ENGINEERING("ai_engineering", "AI Engineering"),
    BUSINESS_STRATEGY("business_strategy", "Business Strategy");

    companion object {
        fun fromKey(raw: String?): SkillDomain = entries.firstOrNull { it.key == raw } ?: PROGRAMMING
    }
}

data class SkillQuizQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class SkillTreeNode(
    val id: String,
    val domain: SkillDomain,
    val title: String,
    val tier: Int, // 1 = Foundation, 2 = Practitioner, 3 = Mastery
    val prerequisiteIds: List<String>,
    val lessonSummary: String,
    val labPrompt: String,
    val quiz: List<SkillQuizQuestion>,
    val xpReward: Int,
    val estimatedMinutes: Int,
    val linkedSkillName: String,
)

@Serializable
data class SkillNodeProgress(
    val nodeId: String,
    val lessonCompleted: Boolean = false,
    val labSubmission: String = "",
    val quizScorePct: Int = 0,
    val passed: Boolean = false,
    val xpEarned: Int = 0,
    val attempts: Int = 0,
    val completedAt: Long? = null,
)

data class SkillAssessmentOutcome(
    val progress: SkillNodeProgress,
    val domainMasteryPct: Int,
    val passedNow: Boolean,
    val summary: String,
)

// ==================== LIFE RPG & DAILY MISSIONS ====================

@Serializable
data class DailyMission(
    val id: String,
    val dateKey: String,
    val title: String,
    val category: String, // Execution | Mastery | Habits | Wealth | Recovery
    val xpReward: Int,
    val current: Int,
    val target: Int,
    val completed: Boolean,
    val adaptiveReason: String,
) {
    val fraction: Float get() = if (target <= 0) 0f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

@Serializable
data class MissionClaimRecord(
    val id: String,
    val missionId: String,
    val dateKey: String,
    val xpAwarded: Int,
    val claimedAt: Long = System.currentTimeMillis(),
)

data class WeeklyCampaign(
    val id: String,
    val title: String,
    val description: String,
    val xpBonus: Int,
    val stepsDone: Int,
    val stepsTarget: Int,
) {
    val fraction: Float get() = if (stepsTarget <= 0) 0f else (stepsDone.toFloat() / stepsTarget.toFloat()).coerceIn(0f, 1f)
}

data class RpgDomainStat(
    val domain: String,
    val label: String,
    val level: Int,
    val xp: Int,
    val fractionToNext: Float,
)

data class LifeRpgProfile(
    val level: Int,
    val rankTitle: String,
    val totalXp: Int,
    val xpIntoLevel: Int,
    val xpNeededForLevel: Int,
    val domainStats: List<RpgDomainStat>,
    val dailyMissions: List<DailyMission>,
    val weeklyCampaign: WeeklyCampaign,
    val ethicsGuardNote: String,
)

// ==================== IMMERSIVE FOCUS ROOMS ====================

enum class FocusRoomPreset(
    val key: String,
    val title: String,
    val subtitle: String,
    val defaultMinutes: Int,
    val toneHz: Double,
    val soundDescription: String,
) {
    DEEP_WORK(
        key = "deep_work",
        title = "Deep Work Chamber",
        subtitle = "Zero-distraction execution with crisp milestone chimes",
        defaultMinutes = 50,
        toneHz = 432.0,
        soundDescription = "Grounded 432Hz resonant cue",
    ),
    CODING_LAB(
        key = "coding_lab",
        title = "Cyber & Systems Lab",
        subtitle = "Tactical sprint timer tuned for engineering & debugging",
        defaultMinutes = 45,
        toneHz = 528.0,
        soundDescription = "Focused crisp bell pulse",
    ),
    RESEARCH_SANCTUARY(
        key = "research_sanctuary",
        title = "Research Sanctuary",
        subtitle = "Slow synthesis room for reading, mapping & insights",
        defaultMinutes = 35,
        toneHz = 396.0,
        soundDescription = "Warm low harmonic bell",
    ),
    CALM_READING(
        key = "calm_reading",
        title = "Calm Recovery Room",
        subtitle = "Gentle low-stimulation reading & reflection cadence",
        defaultMinutes = 25,
        toneHz = 320.0,
        soundDescription = "Soft acoustic chime",
    );

    companion object {
        fun fromKey(raw: String?): FocusRoomPreset = entries.firstOrNull { it.key == raw } ?: DEEP_WORK
    }
}

@Serializable
data class FocusRoomConfig(
    val roomKey: String = FocusRoomPreset.DEEP_WORK.key,
    val ambientCueEnabled: Boolean = true,
    val breathingPacerEnabled: Boolean = true,
    val sessionGoal: String = "",
) {
    val preset: FocusRoomPreset get() = FocusRoomPreset.fromKey(roomKey)
}

// ==================== DISCOVERY ENGINE & LIFE TIMELINE ====================

data class DiscoveryConnection(
    val id: String,
    val sourceTitle: String,
    val sourceType: String,
    val targetTitle: String,
    val targetType: String,
    val sharedConcepts: List<String>,
    val confidencePct: Int,
    val explanation: String,
    val suggestedActionLabel: String,
    val suggestedActionKind: String, // task | goal | link
)

enum class TimelineHorizon(val key: String, val label: String, val windowDays: Long) {
    DAY("day", "Day", 1L),
    WEEK("week", "Week", 7L),
    MONTH("month", "Month", 30L),
    YEAR("year", "Year", 365L),
}

data class LifeTimelineEvent(
    val id: String,
    val timestampMs: Long,
    val dateKey: String,
    val category: String, // Goal | Task | Learning | Habit | Focus | Decision | Finance | Achievement
    val title: String,
    val detail: String,
    val impactXp: Int,
    val tone: String, // accent | info | warn | neutral
)

// ==================== RESEARCH RADAR ====================

@Serializable
data class ResearchTopic(
    val id: String,
    val topic: String,
    val domain: String,
    val linkedGoalId: String? = null,
    val priority: String = "medium",
    val summaryDigest: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ResearchDiscovery(
    val id: String,
    val topicId: String,
    val title: String,
    val sourceNote: String = "",
    val keyTakeaway: String,
    val appliedToProject: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

// ==================== ENERGY & RECOVERY INTELLIGENCE ====================

data class EnergyRecoveryReport(
    val recoveryReadinessPct: Int,
    val cognitiveLoadScore: Int,
    val sleepAvgHours: Double,
    val stressAvg: Double,
    val energyAvg: Double,
    val burnoutRiskLabel: String, // Low | Moderate | Elevated
    val overworkGuardActive: Boolean,
    val recommendations: List<String>,
)

// ==================== WEALTH BUILDER & DECISION ARENA ====================

@Serializable
data class WealthMissionItem(
    val id: String,
    val title: String,
    val kind: String = "SAVINGS", // SAVINGS | DEBT | RUNWAY | INVEST
    val currentAmount: Double = 0.0,
    val targetAmount: Double = 1000.0,
    val monthlyContribution: Double = 100.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = if (targetAmount <= 0.0) 0f else (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f)

    val monthsToTarget: Int?
        get() {
            val remaining = (targetAmount - currentAmount).coerceAtLeast(0.0)
            if (remaining <= 0.0) return 0
            if (monthlyContribution <= 0.0) return null
            return kotlin.math.ceil(remaining / monthlyContribution).toInt()
        }
}

data class DecisionArenaOutcome(
    val optionId: String,
    val optionTitle: String,
    val weightedScore: Double,
    val bestCase: String,
    val expectedCase: String,
    val worstCase: String,
    val opportunityCost: String,
    val confidencePct: Int,
    val reversibility: String,
)

// ==================== AUTOMATION MARKETPLACE ====================

data class AutomationTemplateItem(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val triggerType: AutomationTriggerType,
    val conditions: List<AutomationCondition>,
    val actions: List<AutomationAction>,
    val requireApproval: Boolean,
    val cooldownMinutes: Int,
    val recommendedReason: String,
)
