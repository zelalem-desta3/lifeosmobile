package com.example.lifeos.domain.ai

import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.domain.AiMemoryPrivacyConfig
import com.example.lifeos.domain.MemoryTier
import com.example.lifeos.domain.SecondBrainEngine
import java.util.UUID
import kotlin.math.min

data class MemoryConsolidationResult(
    val mergedCount: Int,
    val removedIds: List<String>,
    val createdOrUpdated: List<AiMemoryEntity>,
)

object AiMemoryEngine {

    fun isActiveMemory(m: AiMemoryEntity, nowMillis: Long = System.currentTimeMillis()): Boolean =
        m.deletedAt == null && (m.expiresAt == null || m.expiresAt > nowMillis)

    fun recallRelevantMemories(
        query: String,
        memories: List<AiMemoryEntity>,
        privacy: AiMemoryPrivacyConfig,
        isRemoteProvider: Boolean,
        limit: Int = 5,
        nowMillis: Long = System.currentTimeMillis(),
        preferredTiers: Set<MemoryTier>? = null,
    ): List<AiMemoryEntity> {
        if (!privacy.enableMemoryRecall) return emptyList()
        val active = memories.filter { m ->
            isActiveMemory(m, nowMillis) &&
                m.category !in privacy.excludedCategories &&
                (preferredTiers == null || MemoryTier.entries.any { it.name == m.memoryTier && it in preferredTiers }) &&
                (!isRemoteProvider || (privacy.sendMemoriesToRemoteProviders && !m.privacySensitive))
        }
        if (active.isEmpty()) return emptyList()
        val qTokens = SecondBrainEngine.tokenize(query)
        return active.map { mem ->
            val mTokens = SecondBrainEngine.tokenize("${mem.content} ${mem.tags} ${mem.category}")
            val sim = if (qTokens.isEmpty()) 0.25 else SecondBrainEngine.cosineSimilarity(qTokens, mTokens)
            val impBoost = mem.importance.coerceIn(1, 5) * 0.12
            val confBoost = mem.confidence.coerceIn(0.1, 1.0) * 0.15
            val tierBoost = when (mem.memoryTier) {
                MemoryTier.PREFERENCE.name, MemoryTier.SEMANTIC.name -> 0.08
                MemoryTier.LONG_TERM.name -> 0.06
                else -> 0.02
            }
            val exactBonus = if (query.isNotBlank() && mem.content.contains(query.trim(), ignoreCase = true)) 0.8 else 0.0
            mem to (sim + impBoost + confBoost + tierBoost + exactBonus)
        }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    fun pruneExpiredIds(memories: List<AiMemoryEntity>, nowMillis: Long = System.currentTimeMillis()): List<String> =
        memories.filter { it.deletedAt == null && it.expiresAt != null && it.expiresAt <= nowMillis }.map { it.id }

    fun consolidateMemories(
        memories: List<AiMemoryEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): MemoryConsolidationResult {
        val active = memories.filter { isActiveMemory(it, nowMillis) }
        if (active.size < 2) return MemoryConsolidationResult(0, emptyList(), emptyList())

        val consumed = mutableSetOf<String>()
        val removed = mutableListOf<String>()
        val createdOrUpdated = mutableListOf<AiMemoryEntity>()
        var mergedGroups = 0

        for (i in active.indices) {
            val anchor = active[i]
            if (anchor.id in consumed) continue
            val anchorTokens = SecondBrainEngine.tokenize(anchor.content)
            val matches = mutableListOf<AiMemoryEntity>()
            for (j in (i + 1) until active.size) {
                val cand = active[j]
                if (cand.id in consumed) continue
                val sim = if (anchor.content.equals(cand.content, ignoreCase = true)) {
                    1.0
                } else {
                    SecondBrainEngine.cosineSimilarity(anchorTokens, SecondBrainEngine.tokenize(cand.content))
                }
                if (sim >= 0.72) {
                    matches += cand
                }
            }
            if (matches.isNotEmpty()) {
                mergedGroups++
                val allGroup = listOf(anchor) + matches
                allGroup.forEach { consumed += it.id }
                matches.forEach { removed += it.id }
                val best = allGroup.maxBy { it.importance * 10 + it.content.length }
                val maxImportance = allGroup.maxOf { it.importance }.coerceIn(1, 5)
                val mergedTags = allGroup.flatMap { it.tags.split(",") }
                    .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")
                val priorMergedIds = allGroup.flatMap {
                    it.consolidatedFromIds.split(",").filter { s -> s.isNotBlank() } + it.id
                }.distinct().filter { it != best.id }.joinToString(",")
                val newConfidence = min(0.99, best.confidence + 0.08 * matches.size)
                val nextTier = if (best.memoryTier == MemoryTier.SHORT_TERM.name || best.memoryTier == MemoryTier.EPISODIC.name) {
                    MemoryTier.LONG_TERM.name
                } else {
                    best.memoryTier
                }
                createdOrUpdated += best.copy(
                    importance = maxImportance,
                    tags = mergedTags,
                    memoryTier = nextTier,
                    confidence = newConfidence,
                    expiresAt = null,
                    consolidatedFromIds = priorMergedIds,
                    updatedAt = nowMillis,
                )
            }
        }
        return MemoryConsolidationResult(mergedGroups, removed, createdOrUpdated)
    }

    fun correctMemory(
        existing: AiMemoryEntity,
        newContent: String,
        newTier: MemoryTier? = null,
        newImportance: Int? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): AiMemoryEntity = existing.copy(
        content = newContent.trim().take(400).ifBlank { existing.content },
        memoryTier = newTier?.name ?: existing.memoryTier,
        importance = newImportance?.coerceIn(1, 5) ?: existing.importance,
        confidence = 0.98,
        sourceType = "manual_correction",
        updatedAt = nowMillis,
    )

    fun formatMemoryBlock(recalled: List<AiMemoryEntity>): String {
        if (recalled.isEmpty()) return ""
        return buildString {
            appendLine("PERSONAL AI MEMORY (User-approved persistent facts & preferences):")
            recalled.forEach { m ->
                val confPct = (m.confidence.coerceIn(0.0, 1.0) * 100).toInt()
                appendLine("- [${m.memoryTier}/${m.category}, imp ${m.importance}/5, conf ${confPct}%] ${m.content}")
            }
        }.trim()
    }

    /**
     * Extracts explicit user statements about preferences, schedules, or constraints
     * without inventing or guessing unstated claims.
     */
    fun extractCandidateFact(prompt: String): Pair<String, String>? {
        val clean = prompt.trim()
        if (clean.length < 12) return null
        val lower = clean.lowercase()
        val markers = listOf(
            "remember that " to "fact",
            "remember i " to "fact",
            "my preference is " to "preference",
            "i prefer " to "preference",
            "my constraint is " to "constraint",
            "i work best " to "preference",
            "never schedule " to "constraint",
        )
        for ((prefix, cat) in markers) {
            val idx = lower.indexOf(prefix)
            if (idx >= 0) {
                val slice = clean.substring(idx).take(220).trim()
                if (slice.length >= 12) return slice to cat
            }
        }
        return null
    }

    fun buildMemoryEntity(
        content: String,
        category: String = "preference",
        tags: String = "",
        sourceType: String = "manual",
        importance: Int = 3,
        privacySensitive: Boolean = false,
        memoryTier: MemoryTier = defaultTierForCategory(category),
        confidence: Double = 0.85,
        sourceRef: String = "",
        expiresAt: Long? = if (memoryTier == MemoryTier.SHORT_TERM) System.currentTimeMillis() + 7L * 86_400_000L else null,
        nowMillis: Long = System.currentTimeMillis(),
    ): AiMemoryEntity = AiMemoryEntity(
        id = UUID.randomUUID().toString(),
        content = content.trim().take(400),
        category = category.trim().lowercase().ifBlank { "preference" },
        tags = tags.trim(),
        sourceType = sourceType,
        importance = min(5, importance.coerceAtLeast(1)),
        privacySensitive = privacySensitive,
        createdAt = nowMillis,
        updatedAt = nowMillis,
        memoryTier = memoryTier.name,
        confidence = confidence.coerceIn(0.1, 1.0),
        sourceRef = sourceRef,
        expiresAt = expiresAt,
    )

    private fun defaultTierForCategory(category: String): MemoryTier = when (category.trim().lowercase()) {
        "fact" -> MemoryTier.SEMANTIC
        "goal_context" -> MemoryTier.EPISODIC
        "constraint", "preference" -> MemoryTier.PREFERENCE
        else -> MemoryTier.LONG_TERM
    }
}

