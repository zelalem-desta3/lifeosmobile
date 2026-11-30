package com.example.lifeos.domain.ai

import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.domain.AiMemoryPrivacyConfig
import com.example.lifeos.domain.SecondBrainEngine
import java.util.UUID
import kotlin.math.min

object AiMemoryEngine {

    fun recallRelevantMemories(
        query: String,
        memories: List<AiMemoryEntity>,
        privacy: AiMemoryPrivacyConfig,
        isRemoteProvider: Boolean,
        limit: Int = 5,
    ): List<AiMemoryEntity> {
        if (!privacy.enableMemoryRecall) return emptyList()
        val active = memories.filter { m ->
            m.deletedAt == null &&
                m.category !in privacy.excludedCategories &&
                (!isRemoteProvider || (privacy.sendMemoriesToRemoteProviders && !m.privacySensitive))
        }
        if (active.isEmpty()) return emptyList()
        val qTokens = SecondBrainEngine.tokenize(query)
        return active.map { mem ->
            val mTokens = SecondBrainEngine.tokenize("${mem.content} ${mem.tags} ${mem.category}")
            val sim = if (qTokens.isEmpty()) 0.25 else SecondBrainEngine.cosineSimilarity(qTokens, mTokens)
            val impBoost = mem.importance.coerceIn(1, 5) * 0.12
            val exactBonus = if (query.isNotBlank() && mem.content.contains(query.trim(), ignoreCase = true)) 0.8 else 0.0
            mem to (sim + impBoost + exactBonus)
        }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    fun formatMemoryBlock(recalled: List<AiMemoryEntity>): String {
        if (recalled.isEmpty()) return ""
        return buildString {
            appendLine("PERSONAL AI MEMORY (User-approved persistent facts & preferences):")
            recalled.forEach { m ->
                appendLine("- [${m.category}, importance ${m.importance}/5] ${m.content}")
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
    )
}
