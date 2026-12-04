package com.example.lifeos.domain.opportunities

import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.SkillItem
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
enum class OpportunityCategory(val label: String) {
    JOB("Job / Role"),
    SCHOLARSHIP("Scholarship"),
    GRANT("Grant"),
    FELLOWSHIP("Fellowship"),
    COMPETITION("Competition"),
    HACKATHON("Hackathon"),
    BUSINESS_PROJECT("Business / Contract"),
}

@Serializable
enum class OpportunityStage(val label: String) {
    DISCOVERED("Discovered"),
    EVALUATED("Evaluated"),
    SHORTLISTED("Shortlisted"),
    PREPARED("Prepared"),
    APPLIED("Applied"),
    FOLLOW_UP("Follow-up"),
    OUTCOME("Outcome"),
}

@Serializable
data class OpportunityRecord(
    val id: String,
    val title: String,
    val organization: String = "",
    val category: OpportunityCategory = OpportunityCategory.JOB,
    val stage: OpportunityStage = OpportunityStage.DISCOVERED,
    val sourceName: String = "Manual",
    val sourceUrl: String = "",
    val fetchedAt: Long = System.currentTimeMillis(),
    val deadlineDate: String? = null,
    val compensationOrAward: String = "",
    val requiredSkills: List<String> = emptyList(),
    val matchedSkills: List<String> = emptyList(),
    val missingSkills: List<String> = emptyList(),
    val fitScore: Int = 50,
    val eligibilityNotes: String = "",
    val prepChecklist: List<String> = emptyList(),
    val outcomeResult: String = "Pending", // Pending | Accepted | Rejected | Withdrawn
    val linkedGoalId: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class OpportunityAnalytics(
    val totalCount: Int,
    val byStage: Map<OpportunityStage, Int>,
    val avgFitScore: Int,
    val acceptedCount: Int,
    val decidedCount: Int,
    val conversionRatePct: Int,
    val urgentWithin14Days: List<OpportunityRecord>,
)

object OpportunityIntelligenceEngine {

    fun evaluateFit(
        opp: OpportunityRecord,
        skills: List<SkillItem>,
        objectives: List<CareerObjective>,
        today: LocalDate = LocalDate.now(),
    ): OpportunityRecord {
        val userSkillMap = skills.associateBy { it.name.trim().lowercase() }
        val objectiveTokens = objectives.flatMap {
            (it.requiredSkills + it.targetRole.split(" ") + it.title.split(" "))
        }.map { it.trim().lowercase() }.filter { it.length >= 3 }.toSet()

        val reqs = opp.requiredSkills.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val matched = mutableListOf<String>()
        val missing = mutableListOf<String>()

        if (reqs.isNotEmpty()) {
            reqs.forEach { req ->
                val lower = req.lowercase()
                val direct = userSkillMap.entries.firstOrNull { (k, _) -> k == lower || k.contains(lower) || lower.contains(k) }
                if (direct != null && direct.value.currentLevel >= 2) {
                    matched.add(req)
                } else {
                    missing.add(req)
                }
            }
        }

        val hay = "${opp.title} ${opp.organization} ${opp.eligibilityNotes} ${opp.notes}".lowercase()
        val objHits = objectiveTokens.count { hay.contains(it) }

        val skillRatio = if (reqs.isNotEmpty()) (matched.size.toDouble() / reqs.size) else 0.55
        val deadlineOkBonus = opp.deadlineDate?.let { d ->
            runCatching {
                val days = ChronoUnit.DAYS.between(today, LocalDate.parse(d))
                if (days < 0) -25 else if (days <= 14) 8 else 5
            }.getOrDefault(0)
        } ?: 0

        val rawScore = (skillRatio * 70.0 + (objHits.coerceAtMost(5) * 6.0) + deadlineOkBonus).roundToInt().coerceIn(5, 100)
        val defaultPrep = opp.prepChecklist.ifEmpty {
            buildList {
                add("Verify eligibility criteria (${opp.sourceName})")
                if (missing.isNotEmpty()) add("Address skill gap: ${missing.take(2).joinToString(", ")}")
                add("Prepare tailored CV / cover narrative for ${opp.organization.ifBlank { opp.title }}")
            }
        }
        return opp.copy(
            matchedSkills = matched,
            missingSkills = missing,
            fitScore = rawScore,
            prepChecklist = defaultPrep,
            stage = if (opp.stage == OpportunityStage.DISCOVERED) OpportunityStage.EVALUATED else opp.stage,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun deduplicate(existing: List<OpportunityRecord>, incoming: List<OpportunityRecord>): List<OpportunityRecord> {
        val seenKeys = existing.map { dedupKey(it) }.toMutableSet()
        val out = mutableListOf<OpportunityRecord>()
        incoming.forEach { item ->
            val key = dedupKey(item)
            if (seenKeys.add(key)) out.add(item)
        }
        return out
    }

    private fun dedupKey(item: OpportunityRecord): String {
        val url = item.sourceUrl.trim().lowercase()
        if (url.isNotBlank()) return "url:$url"
        return "${item.title.trim().lowercase()}|${item.organization.trim().lowercase()}"
    }

    fun extractDeadline(rawText: String): String? {
        Regex("""\b(\d{4}-\d{2}-\d{2})\b""").find(rawText)?.let { m ->
            runCatching { LocalDate.parse(m.groupValues[1]) }.getOrNull()?.let { return it.toString() }
        }
        val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        val monRegex = Regex("""\b(${months.joinToString("|")})\s+(\d{1,2}),?\s+(\d{4})\b""", RegexOption.IGNORE_CASE)
        monRegex.find(rawText)?.let { m ->
            val raw = "${m.groupValues[1].lowercase().replaceFirstChar { it.uppercase() }} ${m.groupValues[2]}, ${m.groupValues[3]}"
            runCatching { LocalDate.parse(raw, DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)) }.getOrNull()?.let { return it.toString() }
        }
        return null
    }

    fun computeAnalytics(opps: List<OpportunityRecord>, today: LocalDate = LocalDate.now()): OpportunityAnalytics {
        val byStage = OpportunityStage.entries.associateWith { st -> opps.count { it.stage == st } }
        val avgFit = if (opps.isEmpty()) 0 else opps.map { it.fitScore }.average().roundToInt()
        val decided = opps.filter { it.outcomeResult in setOf("Accepted", "Rejected") }
        val accepted = decided.count { it.outcomeResult == "Accepted" }
        val rate = if (decided.isEmpty()) 0 else ((accepted.toDouble() / decided.size) * 100.0).roundToInt()
        val urgent = opps.filter { o ->
            o.deadlineDate?.let { d ->
                runCatching {
                    val days = ChronoUnit.DAYS.between(today, LocalDate.parse(d))
                    days in 0..14
                }.getOrDefault(false)
            } == true && o.stage != OpportunityStage.OUTCOME
        }.sortedBy { it.deadlineDate }

        return OpportunityAnalytics(
            totalCount = opps.size,
            byStage = byStage,
            avgFitScore = avgFit,
            acceptedCount = accepted,
            decidedCount = decided.size,
            conversionRatePct = rate,
            urgentWithin14Days = urgent,
        )
    }
}
