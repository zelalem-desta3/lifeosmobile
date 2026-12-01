package com.example.lifeos.domain.lifex

import com.example.lifeos.data.db.AchievementRecordEntity
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.DiscoveryConnection
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.LifeTimelineEvent
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.ResearchDiscovery
import com.example.lifeos.domain.ResearchTopic
import com.example.lifeos.domain.SkillNodeProgress
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.TimelineHorizon
import com.example.lifeos.domain.dateKeyFromMillis
import kotlin.math.roundToInt

/**
 * Discovery Engine + Chronological Life Timeline & Replay synthesizer.
 * Operates strictly on real persisted Room entities & curated assets.
 */
object DiscoveryAndTimelineEngine {

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "your", "about",
        "have", "will", "plan", "goal", "task", "note", "week", "daily", "work",
        "build", "make", "improve", "complete", "review", "create", "study",
    )

    private data class CorpusItem(
        val id: String,
        val title: String,
        val type: String,
        val tokens: Set<String>,
        val contextHint: String,
    )

    fun discoverRelationships(
        goals: List<Goal>,
        tasks: List<TaskItem>,
        notes: List<FeatureRecord>,
        decisions: List<DecisionRecord>,
        researchTopics: List<ResearchTopic>,
        researchDiscoveries: List<ResearchDiscovery>,
        books: List<Book>,
        existingEdges: List<KnowledgeEdgeEntity>,
        maxResults: Int = 12,
    ): List<DiscoveryConnection> {
        val corpus = buildList {
            goals.forEach { g ->
                add(CorpusItem(g.id, g.title, "Goal", tokenize("${g.title} ${g.description.orEmpty()} ${g.category}"), "Goal (${g.category})"))
            }
            notes.forEach { n ->
                val title = n.fields["title"] ?: "Note"
                val text = "${n.fields["title"].orEmpty()} ${n.fields["tags"].orEmpty()} ${n.fields["summary"].orEmpty()} ${n.fields["body"].orEmpty()}"
                add(CorpusItem(n.id, title, "Note", tokenize(text), "Second Brain"))
            }
            tasks.take(40).forEach { t ->
                add(CorpusItem(t.id, t.title, "Task", tokenize(t.title), "Planner (${t.status})"))
            }
            decisions.forEach { d ->
                val chosenName = d.options.firstOrNull { it.id == d.chosenOptionId }?.name.orEmpty()
                add(CorpusItem(d.id, d.title, "Decision", tokenize("${d.title} ${d.context} $chosenName"), "Decision Arena"))
            }
            researchTopics.forEach { r ->
                add(CorpusItem(r.id, r.topic, "Research", tokenize("${r.topic} ${r.domain} ${r.summaryDigest}"), "Research Radar"))
            }
            researchDiscoveries.forEach { rd ->
                add(CorpusItem(rd.id, rd.title, "Discovery", tokenize("${rd.title} ${rd.keyTakeaway} ${rd.sourceNote}"), "Research Finding"))
            }
            books.take(15).forEach { b ->
                add(CorpusItem(b.id, b.title, "Book", tokenize("${b.title} ${b.author} ${b.tagline} ${b.note}"), "Library (${b.kind})"))
            }
        }.filter { it.tokens.isNotEmpty() }

        val results = mutableListOf<DiscoveryConnection>()
        val seenPairs = mutableSetOf<String>()

        for (i in corpus.indices) {
            for (j in i + 1 until corpus.size) {
                val a = corpus[i]
                val b = corpus[j]
                if (a.type == b.type && a.id == b.id) continue
                val shared = a.tokens.intersect(b.tokens)
                if (shared.isEmpty()) continue
                // Require either >=2 meaningful overlapping terms or 1 long domain concept + different types
                val strongSingle = shared.any { it.length >= 6 } && a.type != b.type
                if (shared.size < 2 && !strongSingle) continue

                val pairKey = listOf(a.id, b.id).sorted().joinToString("::")
                if (!seenPairs.add(pairKey)) continue

                val jaccard = shared.size.toDouble() / (a.tokens.size + b.tokens.size - shared.size).coerceAtLeast(1)
                val confidence = ((jaccard * 140.0) + (shared.size * 18.0)).roundToInt().coerceIn(52, 98)
                val sharedList = shared.sorted().take(4)

                results += DiscoveryConnection(
                    id = "disc_${pairKey}",
                    sourceTitle = a.title,
                    sourceType = a.type,
                    targetTitle = b.title,
                    targetType = b.type,
                    sharedConcepts = sharedList,
                    confidencePct = confidence,
                    explanation = "${a.type} \"${a.title}\" shares core concepts (${sharedList.joinToString(", ")}) with ${b.type} \"${b.title}\". Connecting them prevents forgotten insights and reinforces execution.",
                    suggestedActionLabel = when {
                        a.type == "Book" || b.type == "Book" || a.type == "Note" || b.type == "Note" -> "Create Action Task"
                        else -> "Create Strategic Link"
                    },
                    suggestedActionKind = if (a.type == "Note" || b.type == "Note" || a.type == "Research") "task" else "goal",
                )
            }
        }

        // Also surface explicit knowledge edges that user has linked
        existingEdges.filter { it.deletedAt == null }.take(5).forEach { edge ->
            val src = corpus.firstOrNull { it.id == edge.fromId }
            val dst = corpus.firstOrNull { it.id == edge.toId }
            if (src != null && dst != null) {
                val pairKey = listOf(src.id, dst.id).sorted().joinToString("::")
                if (seenPairs.add(pairKey)) {
                    results += DiscoveryConnection(
                        id = "edge_${edge.id}",
                        sourceTitle = src.title,
                        sourceType = src.type,
                        targetTitle = dst.title,
                        targetType = dst.type,
                        sharedConcepts = listOf(edge.relationType.replace('_', ' ')),
                        confidencePct = (edge.strength * 100).roundToInt().coerceIn(60, 100),
                        explanation = "Linked in your Knowledge Graph via '${edge.relationType.replace('_', ' ')}'${if (edge.notes.isNotBlank()) ": ${edge.notes}" else "."}",
                        suggestedActionLabel = "Turn Into Task",
                        suggestedActionKind = "task",
                    )
                }
            }
        }

        return results.sortedByDescending { it.confidencePct }.take(maxResults)
    }

    fun buildTimeline(
        horizon: TimelineHorizon,
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        habits: List<Habit>,
        habitLogs: List<HabitLog>,
        focusSessions: List<FeatureRecord>,
        financeEntries: List<FeatureRecord>,
        decisions: List<DecisionRecord>,
        skillProgress: List<SkillNodeProgress>,
        achievements: List<AchievementRecordEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<LifeTimelineEvent> {
        val cutoff = nowMillis - horizon.windowDays * 86_400_000L
        val events = mutableListOf<LifeTimelineEvent>()

        goals.filter { it.completedAt != null && it.completedAt >= cutoff }.forEach { g ->
            val ts = g.completedAt!!
            events += LifeTimelineEvent(
                id = "tl_goal_${g.id}",
                timestampMs = ts,
                dateKey = dateKeyFromMillis(ts),
                category = "Goal",
                title = "Goal Completed: ${g.title}",
                detail = g.category.replaceFirstChar { it.uppercase() },
                impactXp = 150,
                tone = "accent",
            )
        }

        milestones.filter { it.completed && (it.completedAt ?: it.createdAt) >= cutoff }.forEach { m ->
            val ts = m.completedAt ?: m.createdAt
            events += LifeTimelineEvent(
                id = "tl_ms_${m.id}",
                timestampMs = ts,
                dateKey = dateKeyFromMillis(ts),
                category = "Goal",
                title = "Milestone Reached: ${m.title}",
                detail = "Goal milestone verified",
                impactXp = 60,
                tone = "accent",
            )
        }

        tasks.filter { it.status == "completed" && (it.completedAt ?: it.createdAt) >= cutoff }.forEach { t ->
            val ts = t.completedAt ?: t.createdAt
            events += LifeTimelineEvent(
                id = "tl_task_${t.id}",
                timestampMs = ts,
                dateKey = dateKeyFromMillis(ts),
                category = "Task",
                title = t.title,
                detail = "${t.priority} priority${t.estimatedMinutes?.let { " · ${it}m" } ?: ""}",
                impactXp = 25,
                tone = "info",
            )
        }

        val habitTitles = habits.associate { it.id to it.title }
        habitLogs.filter { it.createdAt >= cutoff }.forEach { log ->
            events += LifeTimelineEvent(
                id = "tl_hab_${log.id}",
                timestampMs = log.createdAt,
                dateKey = log.dateKey,
                category = "Habit",
                title = "Habit Checked In: ${habitTitles[log.habitId] ?: "Habit"}",
                detail = log.timingStatus.replaceFirstChar { it.uppercase() },
                impactXp = 15,
                tone = "accent",
            )
        }

        focusSessions.filter { it.createdAt >= cutoff }.forEach { fs ->
            val mins = fs.fields["minutes"]?.toIntOrNull() ?: 25
            events += LifeTimelineEvent(
                id = "tl_focus_${fs.id}",
                timestampMs = fs.createdAt,
                dateKey = fs.fields["date"] ?: dateKeyFromMillis(fs.createdAt),
                category = "Focus",
                title = fs.fields["title"]?.takeIf { it.isNotBlank() } ?: "Deep Focus Session",
                detail = "${mins}m focus completed",
                impactXp = (mins / 5).coerceAtLeast(10),
                tone = "info",
            )
        }

        skillProgress.filter { it.passed && (it.completedAt ?: 0L) >= cutoff }.forEach { sp ->
            val ts = sp.completedAt ?: nowMillis
            val node = SkillTreeEngine.catalog.firstOrNull { it.id == sp.nodeId }
            events += LifeTimelineEvent(
                id = "tl_skill_${sp.nodeId}",
                timestampMs = ts,
                dateKey = dateKeyFromMillis(ts),
                category = "Learning",
                title = "Mastered Skill Node: ${node?.title ?: sp.nodeId}",
                detail = "${sp.quizScorePct}% quiz · Lab verified",
                impactXp = sp.xpEarned,
                tone = "accent",
            )
        }

        decisions.filter { it.createdAt >= cutoff }.forEach { d ->
            val chosenName = d.options.firstOrNull { it.id == d.chosenOptionId }?.name
            events += LifeTimelineEvent(
                id = "tl_dec_${d.id}",
                timestampMs = d.createdAt,
                dateKey = dateKeyFromMillis(d.createdAt),
                category = "Decision",
                title = d.title,
                detail = chosenName?.let { "Chosen: $it" } ?: d.status,
                impactXp = 35,
                tone = "warn",
            )
        }

        financeEntries.filter { it.createdAt >= cutoff }.forEach { f ->
            val amt = f.fields["amount"] ?: "0"
            val type = f.fields["type"] ?: f.status
            events += LifeTimelineEvent(
                id = "tl_fin_${f.id}",
                timestampMs = f.createdAt,
                dateKey = dateKeyFromMillis(f.createdAt),
                category = "Finance",
                title = f.fields["title"] ?: "Financial Entry",
                detail = "$type · $amt",
                impactXp = 10,
                tone = if (type.equals("income", true)) "accent" else "neutral",
            )
        }

        achievements.filter { it.unlockedAt >= cutoff }.forEach { a ->
            events += LifeTimelineEvent(
                id = "tl_ach_${a.id}",
                timestampMs = a.unlockedAt,
                dateKey = dateKeyFromMillis(a.unlockedAt),
                category = "Achievement",
                title = "Unlocked: ${a.title}",
                detail = a.evidenceSummary.ifBlank { a.category },
                impactXp = a.xpAwarded,
                tone = "accent",
            )
        }

        return events.sortedByDescending { it.timestampMs }
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 4 && it !in stopWords }
            .toSet()
}
