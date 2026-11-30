package com.example.lifeos.domain.knowledge

import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.DuplicateCandidate
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.KnowledgeEdgeView
import com.example.lifeos.domain.KnowledgeNode
import com.example.lifeos.domain.KnowledgeNodeType
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.QuestionnaireRun
import com.example.lifeos.domain.SecondBrainEngine
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.Template

object KnowledgeGraphEngine {

    fun buildAllNodes(
        goals: List<Goal>,
        milestones: List<Milestone>,
        tasks: List<TaskItem>,
        projects: List<FeatureRecord>,
        habits: List<Habit>,
        books: List<Book>,
        notes: List<FeatureRecord>,
        decisions: List<DecisionRecord>,
        questionnaireRuns: List<QuestionnaireRun>,
        templates: List<Template>,
        skills: List<SkillItem>,
        roadmaps: List<LearningRoadmap>,
        careerObjectives: List<CareerObjective>,
        privacy: IntelligencePrivacyConfig = IntelligencePrivacyConfig(),
    ): List<KnowledgeNode> {
        val out = mutableListOf<KnowledgeNode>()
        if (privacy.allowGoals) {
            goals.forEach { g ->
                out += KnowledgeNode(g.id, KnowledgeNodeType.GOAL, g.title, g.description ?: g.status, listOf(g.category, g.priority))
            }
            milestones.forEach { m ->
                out += KnowledgeNode(m.id, KnowledgeNodeType.MILESTONE, m.title, if (m.completed) "Completed" else "Open milestone", listOfNotNull(m.targetDate))
            }
        }
        if (privacy.allowTasks) {
            tasks.forEach { t ->
                out += KnowledgeNode(t.id, KnowledgeNodeType.TASK, t.title, "${t.priority} · ${t.status}", listOf(t.priority, t.status))
            }
        }
        projects.forEach { p ->
            out += KnowledgeNode(p.id, KnowledgeNodeType.PROJECT, p.fields["title"].orEmpty().ifBlank { "Project" }, p.fields["outcome"] ?: p.status, listOf(p.status))
        }
        if (privacy.allowHabits) {
            habits.forEach { h ->
                out += KnowledgeNode(h.id, KnowledgeNodeType.HABIT, h.title, h.minimumAction ?: h.cadence, listOf(h.cadence))
            }
        }
        books.forEach { b ->
            out += KnowledgeNode(b.id, KnowledgeNodeType.BOOK, b.title, "${b.author} — ${b.tagline}", listOf("library", b.kind))
        }
        if (privacy.allowSecondBrain) {
            notes.forEach { n ->
                val tags = n.fields["tags"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                out += KnowledgeNode(n.id, KnowledgeNodeType.NOTE, n.fields["title"].orEmpty().ifBlank { "Note" }, n.fields["body"].orEmpty().take(160), tags)
            }
        }
        if (privacy.allowWisdomReflections) {
            decisions.forEach { d ->
                out += KnowledgeNode(d.id, KnowledgeNodeType.DECISION, d.title, d.context.take(160), listOf(d.status))
            }
        }
        if (privacy.allowQuestionnaires) {
            questionnaireRuns.forEach { r ->
                val name = templates.firstOrNull { it.familyId == r.familyId }?.name ?: r.familyId
                out += KnowledgeNode(r.id, KnowledgeNodeType.QUESTIONNAIRE, name, "Assessment (${r.status})", listOf(r.status))
            }
        }
        skills.forEach { s ->
            out += KnowledgeNode(s.id, KnowledgeNodeType.LEARNING, "${s.name} (L${s.currentLevel}->L${s.targetLevel})", "${s.category} · ${s.practiceHoursLogged}h", listOf(s.category))
        }
        roadmaps.forEach { rm ->
            out += KnowledgeNode(rm.id, KnowledgeNodeType.LEARNING, rm.title, "${rm.completedHours}/${rm.estimatedTotalHours}h roadmap", listOf("roadmap"))
        }
        careerObjectives.forEach { co ->
            out += KnowledgeNode(co.id, KnowledgeNodeType.CAREER, co.title, "${co.targetRole} · ${co.status}", co.requiredSkills)
        }
        return out
    }

    fun resolveEdges(
        edges: List<KnowledgeEdgeEntity>,
        nodes: List<KnowledgeNode>,
    ): List<KnowledgeEdgeView> {
        val byId = nodes.associateBy { it.id }
        return edges.mapNotNull { e ->
            val from = byId[e.fromId] ?: return@mapNotNull null
            val to = byId[e.toId] ?: return@mapNotNull null
            val rel = KnowledgeRelationType.entries.firstOrNull { it.key == e.relationType } ?: KnowledgeRelationType.SUPPORTS
            KnowledgeEdgeView(
                id = e.id,
                from = from,
                to = to,
                relationType = rel,
                label = e.label.ifBlank { rel.label },
                strength = e.strength,
                notes = e.notes,
            )
        }
    }

    fun searchNodes(
        query: String,
        typeFilter: KnowledgeNodeType?,
        nodes: List<KnowledgeNode>,
    ): List<KnowledgeNode> {
        val qLower = query.trim().lowercase()
        val qTokens = SecondBrainEngine.tokenize(query)
        return nodes.asSequence()
            .filter { typeFilter == null || it.type == typeFilter }
            .mapNotNull { node ->
                if (qLower.isEmpty()) return@mapNotNull node to 1.0
                val hay = "${node.title} ${node.snippet} ${node.tags.joinToString(" ")}".lowercase()
                val exact = if (node.title.lowercase().contains(qLower)) 2.0 else if (hay.contains(qLower)) 1.2 else 0.0
                val sim = SecondBrainEngine.cosineSimilarity(qTokens, SecondBrainEngine.tokenize(hay))
                val score = exact + sim
                if (score > 0.05) node to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .toList()
    }

    fun discoverRelated(
        seed: KnowledgeNode,
        allNodes: List<KnowledgeNode>,
        explicitEdges: List<KnowledgeEdgeView>,
        limit: Int = 6,
    ): List<KnowledgeNode> {
        val directIds = explicitEdges.flatMap { e ->
            when {
                e.from.id == seed.id -> listOf(e.to.id)
                e.to.id == seed.id -> listOf(e.from.id)
                else -> emptyList()
            }
        }.toSet()
        val seedTokens = SecondBrainEngine.tokenize("${seed.title} ${seed.snippet} ${seed.tags.joinToString(" ")}")
        return allNodes.asSequence()
            .filter { it.id != seed.id }
            .map { cand ->
                val explicitBonus = if (cand.id in directIds) 2.5 else 0.0
                val candTokens = SecondBrainEngine.tokenize("${cand.title} ${cand.snippet} ${cand.tags.joinToString(" ")}")
                val sim = SecondBrainEngine.cosineSimilarity(seedTokens, candTokens)
                val tagBonus = seed.tags.count { t -> cand.tags.any { it.equals(t, ignoreCase = true) } } * 0.3
                cand to (explicitBonus + sim + tagBonus)
            }
            .filter { it.second > 0.1 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
            .toList()
    }

    fun buildOfflineSubgraphSummary(
        seed: KnowledgeNode,
        edges: List<KnowledgeEdgeView>,
        related: List<KnowledgeNode>,
    ): String {
        val connected = edges.filter { it.from.id == seed.id || it.to.id == seed.id }
        return buildString {
            appendLine("${seed.type.label}: \"${seed.title}\"")
            if (seed.snippet.isNotBlank()) appendLine("Context: ${seed.snippet}")
            if (connected.isNotEmpty()) {
                appendLine("Explicit links (${connected.size}):")
                connected.take(5).forEach { e ->
                    val other = if (e.from.id == seed.id) e.to else e.from
                    appendLine("- ${e.relationType.label} -> [${other.type.label}] ${other.title}")
                }
            }
            if (related.isNotEmpty()) {
                appendLine("Related nodes: ${related.take(4).joinToString { "${it.title} (${it.type.label})" }}")
            }
        }.trim()
    }

    fun detectDuplicates(nodes: List<KnowledgeNode>, minSimilarity: Double = 0.72): List<DuplicateCandidate> {
        val byType = nodes.groupBy { it.type }
        val dupes = mutableListOf<DuplicateCandidate>()
        for ((type, group) in byType) {
            if (group.size < 2) continue
            for (i in 0 until group.size) {
                val a = group[i]
                val aNorm = a.title.trim().lowercase()
                val aTok = SecondBrainEngine.tokenize(aNorm)
                for (j in (i + 1) until group.size) {
                    val b = group[j]
                    val bNorm = b.title.trim().lowercase()
                    val sim = if (aNorm == bNorm && aNorm.isNotEmpty()) {
                        1.0
                    } else {
                        SecondBrainEngine.cosineSimilarity(aTok, SecondBrainEngine.tokenize(bNorm))
                    }
                    if (sim >= minSimilarity) {
                        dupes += DuplicateCandidate(
                            collection = type.label,
                            idA = a.id,
                            idB = b.id,
                            titleA = a.title,
                            titleB = b.title,
                            similarityScore = sim,
                        )
                    }
                }
            }
        }
        return dupes.sortedByDescending { it.similarityScore }.take(15)
    }
}
