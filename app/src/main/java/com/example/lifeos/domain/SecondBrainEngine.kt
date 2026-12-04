package com.example.lifeos.domain

import kotlin.math.sqrt

data class SearchResultItem(
    val id: String,
    val sourceType: String, // note | task | goal | milestone | habit | decision | reflection | book
    val title: String,
    val snippet: String,
    val tags: List<String> = emptyList(),
    val score: Double = 0.0,
)

object SecondBrainEngine {
    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "your", "have", "will", "into",
        "are", "was", "were", "not", "but", "can", "all", "one", "out", "about", "how", "what",
    )

    fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .toSet()

    fun cosineSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val overlap = a.count { it in b }.toDouble()
        if (overlap == 0.0) return 0.0
        return overlap / (sqrt(a.size.toDouble()) * sqrt(b.size.toDouble()))
    }

    fun searchAll(
        query: String,
        selectedTag: String? = null,
        privacy: IntelligencePrivacyConfig = IntelligencePrivacyConfig(),
        notes: List<FeatureRecord> = emptyList(),
        goals: List<Goal> = emptyList(),
        milestones: List<Milestone> = emptyList(),
        tasks: List<TaskItem> = emptyList(),
        habits: List<Habit> = emptyList(),
        decisions: List<DecisionRecord> = emptyList(),
        reflections: List<DailyReflection> = emptyList(),
        books: List<Book> = emptyList(),
        emails: List<com.example.lifeos.domain.integrations.EmailMessageRecord> = emptyList(),
        bookProgressList: List<BookProgress> = emptyList(),
        documents: List<com.example.lifeos.domain.docs.DocumentRecord> = emptyList(),
        opportunities: List<com.example.lifeos.domain.opportunities.OpportunityRecord> = emptyList(),
        experiments: List<com.example.lifeos.domain.experiments.LifeExperiment> = emptyList(),
        meetings: List<com.example.lifeos.domain.meetings.MeetingRecord> = emptyList(),
        githubRepos: List<com.example.lifeos.domain.devops.GitHubRepoRecord> = emptyList(),
        apiRequests: List<com.example.lifeos.domain.devops.ApiRequestItem> = emptyList(),
    ): List<SearchResultItem> {
        val qLower = query.trim().lowercase()
        val qTokens = tokenize(query)
        val tagFilter = selectedTag?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

        val corpus = mutableListOf<SearchResultItem>()

        if (privacy.allowSecondBrain) {
            notes.forEach { n ->
                val t = n.fields["title"].orEmpty()
                val body = n.fields["body"].orEmpty()
                val tags = n.fields["tags"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                corpus.add(SearchResultItem(n.id, "note", t.ifBlank { "Untitled Note" }, body.take(180), tags))
            }
            // Confidential documents are strictly excluded from Global Search
            documents.filter { !it.isConfidential }.forEach { doc ->
                corpus.add(
                    SearchResultItem(
                        doc.id,
                        "document",
                        doc.title,
                        "${doc.format.label} · ${doc.summary.ifBlank { doc.content }.take(160)}",
                        doc.tags + listOf("document", doc.format.label.lowercase()),
                    ),
                )
            }
        }
        if (privacy.allowGoals) {
            goals.forEach { g ->
                corpus.add(
                    SearchResultItem(
                        g.id, "goal", g.title,
                        listOfNotNull(g.description, g.motivation, g.targetDate?.let { "Target $it" }).joinToString(" · ").take(180),
                        listOf(g.category, g.priority),
                    ),
                )
            }
            milestones.forEach { m ->
                corpus.add(SearchResultItem(m.id, "milestone", m.title, "Milestone · ${if (m.completed) "Done" else "Active"}", emptyList()))
            }
        }
        if (privacy.allowTasks) {
            tasks.forEach { t ->
                corpus.add(
                    SearchResultItem(
                        t.id, "task", t.title,
                        "Task (${t.priority}) · ${t.status}" + (t.dueAt?.let { " · Due ${it.take(10)}" } ?: ""),
                        listOf(t.priority, t.status),
                    ),
                )
            }
            meetings.forEach { m ->
                corpus.add(
                    SearchResultItem(
                        m.id,
                        "meeting",
                        m.title,
                        "${m.dateKey} ${m.startTimeLabel} · ${(m.agendaItems + m.decisions).joinToString(" · ").ifBlank { m.notes }.take(150)}",
                        listOf("meeting", m.timeZoneId),
                    ),
                )
            }
        }
        if (privacy.allowHabits) {
            habits.forEach { h ->
                corpus.add(SearchResultItem(h.id, "habit", h.title, h.why ?: h.minimumAction ?: h.cadence, listOf(h.cadence)))
            }
        }
        if (privacy.allowWisdomReflections) {
            decisions.forEach { d ->
                corpus.add(SearchResultItem(d.id, "decision", d.title, d.context.take(160), listOf(d.status)))
            }
            reflections.forEach { r ->
                corpus.add(SearchResultItem(r.id, "reflection", "Reflection ${r.dateKey}", "${r.winsSummary} ${r.gratitude}".trim().take(160), listOf(r.period)))
            }
        }
        books.forEach { b ->
            corpus.add(SearchResultItem(b.id, "book", b.title, "${b.author} — ${b.tagline}".take(160), listOf("library", b.category)))
        }
        bookProgressList.forEach { bp ->
            val bookTitle = books.firstOrNull { it.id == bp.id }?.title ?: "Library Book"
            bp.highlights.forEach { hl ->
                corpus.add(SearchResultItem(hl.id, "highlight", "$bookTitle Highlight", "${hl.excerpt} ${hl.note}".trim().take(180), listOf("highlight")))
            }
        }
        emails.filter { !it.archived }.forEach { em ->
            corpus.add(SearchResultItem(em.id, "email", em.subject, em.aiSummary.ifBlank { em.snippet }.take(180), listOf(em.category, em.senderEmail)))
        }
        opportunities.forEach { opp ->
            corpus.add(
                SearchResultItem(
                    opp.id,
                    "opportunity",
                    opp.title,
                    "${opp.organization} · ${opp.category.label} · Fit ${opp.fitScore}%",
                    listOf("opportunity", opp.stage.label) + opp.requiredSkills.take(2),
                ),
            )
        }
        experiments.forEach { exp ->
            corpus.add(
                SearchResultItem(
                    exp.id,
                    "experiment",
                    exp.title,
                    "${exp.domain.label} · ${exp.hypothesis.take(140)}",
                    listOf("experiment", exp.status),
                ),
            )
        }
        githubRepos.forEach { repo ->
            corpus.add(
                SearchResultItem(
                    repo.id,
                    "devops",
                    repo.fullName,
                    "GitHub · ${repo.defaultBranch} · CI ${repo.ciStatus} · Health ${repo.healthScore}",
                    listOf("devops", "github"),
                ),
            )
        }
        apiRequests.forEach { req ->
            corpus.add(
                SearchResultItem(
                    req.id,
                    "devops",
                    "${req.method} ${req.name}",
                    req.url.take(150),
                    listOf("devops", "api"),
                ),
            )
        }

        return corpus.mapNotNull { item ->
            if (tagFilter != null && item.tags.none { it.lowercase() == tagFilter }) return@mapNotNull null
            if (qLower.isEmpty()) {
                item.copy(score = 1.0)
            } else {
                val hay = "${item.title} ${item.snippet} ${item.tags.joinToString(" ")}".lowercase()
                val exactBonus = if (item.title.lowercase().contains(qLower)) 2.0 else if (hay.contains(qLower)) 1.2 else 0.0
                val sim = cosineSimilarity(qTokens, tokenize(hay))
                val total = exactBonus + sim
                if (total > 0.05) item.copy(score = total) else null
            }
        }.sortedByDescending { it.score }
    }

    fun findRelated(
        seed: SearchResultItem,
        allItems: List<SearchResultItem>,
        limit: Int = 4,
    ): List<SearchResultItem> {
        val seedTokens = tokenize("${seed.title} ${seed.snippet} ${seed.tags.joinToString(" ")}")
        return allItems.asSequence()
            .filter { it.id != seed.id }
            .map { cand ->
                val candTokens = tokenize("${cand.title} ${cand.snippet} ${cand.tags.joinToString(" ")}")
                val tagOverlap = seed.tags.count { st -> cand.tags.any { it.equals(st, ignoreCase = true) } } * 0.25
                cand.copy(score = cosineSimilarity(seedTokens, candTokens) + tagOverlap)
            }
            .filter { it.score > 0.1 }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }

    fun allTags(notes: List<FeatureRecord>): List<String> =
        notes.flatMap { it.fields["tags"].orEmpty().split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()

    fun offlineSummarizeNote(title: String, body: String, nextAction: String?): String {
        val sentences = body.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        val keyPoints = sentences.take(3).joinToString(" ")
        return buildString {
            append("Summary of \"$title\": ")
            append(if (keyPoints.isNotBlank()) keyPoints else body.take(240))
            if (!nextAction.isNullOrBlank()) {
                append("\nActionable next step: $nextAction")
            }
        }
    }
}
