package com.example.lifeos.domain.library

import com.example.lifeos.domain.Book
import com.example.lifeos.domain.Chapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object CuratedLibraryCatalog {

    val categories: List<String> = listOf(
        "Personal Development",
        "Productivity & Focus",
        "Psychology & Mindset",
        "Finance & Wealth",
        "Business & Entrepreneurship",
        "Computer Science & Programming",
        "Cybersecurity & Networking",
        "AI & Data Science",
        "Philosophy & Strategy",
        "Health & High Performance",
        "Communication & Leadership",
        "Biography & History",
    )

    private fun curatedBook(
        id: String,
        title: String,
        author: String,
        tagline: String,
        category: String,
        difficulty: String,
        rating: Double,
        year: Int,
        infoUrl: String,
        ideas: List<String>,
        exercise: String,
    ): Book = Book(
        id = id,
        title = title,
        author = author,
        tagline = tagline,
        kind = "notes",
        category = category,
        difficulty = difficulty,
        rating = rating,
        ratingSource = "LIFEOS Curated Rating",
        publishedYear = year,
        infoUrl = infoUrl,
        sourceProvider = "LIFEOS Curated",
        chapters = listOf(
            Chapter(
                id = "${id}_ch1",
                part = category.uppercase(),
                title = "Core Thesis & Mental Models",
                tool = "LIFEOS Action Synthesis",
                body = listOf(tagline, "Core principles from $title ($year) by $author."),
                keyIdeas = ideas,
                exercise = exercise,
                reflection = "Where in your active goals or weekly schedule does this principle solve a current bottleneck?",
            ),
            Chapter(
                id = "${id}_ch2",
                part = "EXECUTION PLAYBOOK",
                title = "Applying $title inside LIFEOS",
                body = listOf(
                    "Turn one insight into a concrete recurring habit or 90-minute Ultradian Focus Block.",
                    "Track measurable evidence in Goals & Insights over the next 14 days.",
                ),
                keyIdeas = listOf(
                    "Link reading takeaways directly to Planner tasks.",
                    "Review highlights during your Weekly Executive Review.",
                ),
                exercise = "Convert one key idea above into a Planner task or Habit check-in right now.",
            ),
        ),
    )

    val curatedClassics: List<Book> = listOf(
        curatedBook(
            id = "curated_atomic_habits",
            title = "Atomic Habits",
            author = "James Clear",
            tagline = "Tiny 1% daily systems compound into extraordinary identity-level results.",
            category = "Personal Development",
            difficulty = "Beginner",
            rating = 4.9,
            year = 2018,
            infoUrl = "https://openlibrary.org/search?q=Atomic+Habits+James+Clear",
            ideas = listOf("Make cues obvious, attractive, easy, and satisfying.", "Focus on systems and identity rather than distant outcomes alone.", "Never miss twice — use a 2-minute minimum recovery habit."),
            exercise = "Define a 2-minute minimum version for your hardest active habit in LIFEOS Habits.",
        ),
        curatedBook(
            id = "curated_deep_work",
            title = "Deep Work",
            author = "Cal Newport",
            tagline = "Rules for focused success in a distracted world through cognitive depth.",
            category = "Productivity & Focus",
            difficulty = "Intermediate",
            rating = 4.8,
            year = 2016,
            infoUrl = "https://openlibrary.org/search?q=Deep+Work+Cal+Newport",
            ideas = listOf("Protect 90-minute distraction-free Ultradian blocks.", "Shutdown ritual cleanly separates work and recovery.", "Shallow work should be batched and capped."),
            exercise = "Schedule one 90-minute Ultradian Focus Block in LIFEOS Calendar for tomorrow morning.",
        ),
        curatedBook(
            id = "curated_thinking_fast_slow",
            title = "Thinking, Fast and Slow",
            author = "Daniel Kahneman",
            tagline = "Understand System 1 intuition vs. System 2 analytical reasoning to defeat cognitive biases.",
            category = "Psychology & Mindset",
            difficulty = "Advanced",
            rating = 4.7,
            year = 2011,
            infoUrl = "https://openlibrary.org/search?q=Thinking+Fast+and+Slow",
            ideas = listOf("Anchor bias and availability heuristic distort high-stakes estimates.", "Pre-mortems expose failure modes before execution starts.", "Base rates outperform gut narrative forecasts."),
            exercise = "Run a Fear Setting or Decision Lab weighted matrix before committing to a major decision.",
        ),
        curatedBook(
            id = "curated_psychology_of_money",
            title = "The Psychology of Money",
            author = "Morgan Housel",
            tagline = "Timeless lessons on wealth, greed, compounding, and financial margin of safety.",
            category = "Finance & Wealth",
            difficulty = "Beginner",
            rating = 4.9,
            year = 2020,
            infoUrl = "https://openlibrary.org/search?q=Psychology+of+Money",
            ideas = listOf("Wealth is what you do not spend; independence is the highest dividend.", "Room for error lets compounding survive tail risks.", "Reasonable beats mathematically optimal if you can stick with it."),
            exercise = "Review your runway and emergency fund milestone in LIFEOS Finance Intelligence.",
        ),
        curatedBook(
            id = "curated_lean_startup",
            title = "The Lean Startup",
            author = "Eric Ries",
            tagline = "Build-Measure-Learn feedback loops to validate assumptions fast with minimal waste.",
            category = "Business & Entrepreneurship",
            difficulty = "Intermediate",
            rating = 4.6,
            year = 2011,
            infoUrl = "https://openlibrary.org/search?q=The+Lean+Startup",
            ideas = listOf("Validated learning beats vanity metrics.", "Launch the smallest testable MVP to verify customer value.", "Pivot or persevere using explicit hypothesis thresholds."),
            exercise = "Write one falsifiable assumption for your active project and schedule a 7-day test.",
        ),
        curatedBook(
            id = "curated_clean_code",
            title = "Clean Code",
            author = "Robert C. Martin",
            tagline = "Handbook of agile software craftsmanship, clear naming, small functions, and tests.",
            category = "Computer Science & Programming",
            difficulty = "Intermediate",
            rating = 4.7,
            year = 2008,
            infoUrl = "https://openlibrary.org/search?q=Clean+Code+Robert+Martin",
            ideas = listOf("Code is read far more often than it is written.", "Single-responsibility functions and meaningful names reduce cognitive load.", "Clean tests keep architecture safe to refactor continuously."),
            exercise = "Pick one module and refactor a long function into clear, unit-tested components.",
        ),
        curatedBook(
            id = "curated_pragmatic_programmer",
            title = "The Pragmatic Programmer",
            author = "David Thomas & Andrew Hunt",
            tagline = "Your journey to mastery: orthogonality, tracer bullets, automation, and ownership.",
            category = "Computer Science & Programming",
            difficulty = "Intermediate",
            rating = 4.9,
            year = 2019,
            infoUrl = "https://openlibrary.org/search?q=The+Pragmatic+Programmer",
            ideas = listOf("DRY knowledge, decoupled components, and reversible architecture decisions.", "Use tracer bullets to ship end-to-end thin slices early.", "Invest regularly in your knowledge portfolio."),
            exercise = "Identify one repetitive manual workflow in your week and automate it.",
        ),
        curatedBook(
            id = "curated_ddia",
            title = "Designing Data-Intensive Applications",
            author = "Martin Kleppmann",
            tagline = "The big ideas behind reliable, scalable, and maintainable distributed data systems.",
            category = "Computer Science & Programming",
            difficulty = "Advanced",
            rating = 4.9,
            year = 2017,
            infoUrl = "https://openlibrary.org/search?q=Designing+Data+Intensive+Applications",
            ideas = listOf("Understand storage engines, replication lag, and consensus trade-offs.", "Design idempotent sync and conflict-resolution strategies explicitly.", "Separating derived views from source-of-truth logs simplifies recovery."),
            exercise = "Document the offline conflict-resolution invariants for your current software project.",
        ),
        curatedBook(
            id = "curated_networking_top_down",
            title = "Computer Networking: A Top-Down Approach",
            author = "James Kurose & Keith Ross",
            tagline = "Practical TCP/IP protocol mastery from application HTTP/DNS down to packet switching.",
            category = "Cybersecurity & Networking",
            difficulty = "Intermediate",
            rating = 4.8,
            year = 2021,
            infoUrl = "https://openlibrary.org/search?q=Computer+Networking+Top+Down+Approach",
            ideas = listOf("Trace HTTP, DNS, TLS, and TCP congestion control end-to-end.", "Understand packet encapsulation, NAT, and zero-trust boundary controls.", "Diagnose latency vs. throughput bottlenecks systematically."),
            exercise = "Complete a Cybersecurity & Networking node in LIFEOS Skill Tree & Mastery Lab.",
        ),
        curatedBook(
            id = "curated_ai_modern_approach",
            title = "Designing Practical AI Agents & Decision Systems",
            author = "LIFEOS Research Synthesis",
            tagline = "Structured tool-calling, memory scoping, uncertainty calibration, and human-in-the-loop safety.",
            category = "AI & Data Science",
            difficulty = "Advanced",
            rating = 4.7,
            year = 2025,
            infoUrl = "https://openlibrary.org/search?q=Artificial+Intelligence+Modern+Approach",
            ideas = listOf("Bound agent autonomy with explicit permissions and audit logs.", "Distinguish measured history from predictive model estimates.", "Pair multi-provider LLM routing with deterministic offline fallbacks."),
            exercise = "Inspect AI Mission Control and verify every autonomous tool policy.",
        ),
        curatedBook(
            id = "curated_art_of_war",
            title = "The Art of War",
            author = "Sun Tzu",
            tagline = "Classical strategy on preparation, positioning, asymmetric leverage, and discipline.",
            category = "Philosophy & Strategy",
            difficulty = "Beginner",
            rating = 4.7,
            year = -500,
            infoUrl = "https://openlibrary.org/search?q=The+Art+of+War+Sun+Tzu",
            ideas = listOf("Win before committing battle through preparation and terrain awareness.", "Concentrate finite energy on decisive leverage points.", "Adapt rapidly when conditions shift rather than forcing rigid plans."),
            exercise = "Identify one overextended commitment to eliminate this week.",
        ),
        curatedBook(
            id = "curated_why_we_sleep",
            title = "Why We Sleep",
            author = "Matthew Walker",
            tagline = "Unlocking the power of sleep and circadian rhythm for memory consolidation and focus.",
            category = "Health & High Performance",
            difficulty = "Beginner",
            rating = 4.8,
            year = 2017,
            infoUrl = "https://openlibrary.org/search?q=Why+We+Sleep+Matthew+Walker",
            ideas = listOf("Consistent wake/sleep timing anchors cognitive alertness.", "REM and deep NREM sleep consolidate procedural and declarative learning.", "Sleep debt degrades emotional regulation and decision quality."),
            exercise = "Track sleep hours in LIFEOS Life Balance for 7 consecutive days.",
        ),
        curatedBook(
            id = "curated_never_split",
            title = "Never Split the Difference",
            author = "Chris Voss",
            tagline = "Tactical empathy, calibrated questions, and active listening in high-stakes communication.",
            category = "Communication & Leadership",
            difficulty = "Intermediate",
            rating = 4.8,
            year = 2016,
            infoUrl = "https://openlibrary.org/search?q=Never+Split+the+Difference",
            ideas = listOf("Label emotions and mirror key phrases to uncover hidden constraints.", "Replace 'why' with calibrated 'How' and 'What' questions.", "Summarize their perspective until you hear 'That's right.'"),
            exercise = "Prepare 3 calibrated questions for your next important call or negotiation.",
        ),
        curatedBook(
            id = "curated_innovators",
            title = "The Innovators",
            author = "Walter Isaacson",
            tagline = "How collaborative teams of engineers and visionaries created the digital revolution.",
            category = "Biography & History",
            difficulty = "Beginner",
            rating = 4.7,
            year = 2014,
            infoUrl = "https://openlibrary.org/search?q=The+Innovators+Walter+Isaacson",
            ideas = listOf("Breakthroughs emerge when deep technical craft meets cross-disciplinary teamwork.", "Pair visionary architecture with relentless operational engineering.", "Preserve institutional curiosity through clear documentation."),
            exercise = "Capture a historical lesson from a builder you admire into Second Brain Notes.",
        ),
    )

    fun inferCategory(book: Book): String {
        if (book.category.isNotBlank() && book.category != "Personal Development") return book.category
        val text = "${book.title} ${book.tagline} ${book.author}".lowercase()
        return when {
            text.contains("money") || text.contains("wealth") || text.contains("finance") -> "Finance & Wealth"
            text.contains("code") || text.contains("program") || text.contains("data-intensive") -> "Computer Science & Programming"
            text.contains("network") || text.contains("cyber") || text.contains("security") -> "Cybersecurity & Networking"
            text.contains("ai") || text.contains("machine") || text.contains("intelligence") -> "AI & Data Science"
            text.contains("focus") || text.contains("deep work") || text.contains("time") -> "Productivity & Focus"
            text.contains("startup") || text.contains("business") || text.contains("company") -> "Business & Entrepreneurship"
            text.contains("sleep") || text.contains("health") || text.contains("energy") -> "Health & High Performance"
            text.contains("stoic") || text.contains("war") || text.contains("philosophy") || text.contains("inner edge") -> "Philosophy & Strategy"
            text.contains("bias") || text.contains("thinking") || text.contains("mind") || text.contains("psych") -> "Psychology & Mindset"
            text.contains("speak") || text.contains("negoti") || text.contains("leader") -> "Communication & Leadership"
            text.contains("history") || text.contains("biography") || text.contains("innovator") -> "Biography & History"
            else -> "Personal Development"
        }
    }

    fun mergedBooks(bundled: List<Book>, customSaved: List<Book>): List<Book> {
        val enrichedBundled = bundled.map { b -> b.copy(category = inferCategory(b)) }
        val existingTitles = enrichedBundled.map { it.title.lowercase().trim() }.toMutableSet()
        val extraCurated = curatedClassics.filter { it.title.lowercase().trim() !in existingTitles }
            .also { list -> list.forEach { existingTitles += it.title.lowercase().trim() } }
        val userAdded = customSaved.filter { it.id !in (enrichedBundled + extraCurated).map { e -> e.id }.toSet() }
        return enrichedBundled + extraCurated + userAdded
    }
}

class BookDiscoveryClient(
    private val googleBooksApiBase: String = "https://www.googleapis.com/books/v1",
    private val openLibraryApiBase: String = "https://openlibrary.org",
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun searchOnline(query: String): Result<List<Book>> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext Result.success(emptyList())
        val google = searchGoogleBooks(q).getOrDefault(emptyList())
        val openLib = searchOpenLibrary(q).getOrDefault(emptyList())
        val combined = (google + openLib).distinctBy { "${it.title.lowercase()}_${it.author.lowercase()}" }
        if (combined.isEmpty()) {
            Result.failure(IllegalStateException("No online books matched \"$q\" or network unavailable."))
        } else {
            Result.success(combined)
        }
    }

    suspend fun searchGoogleBooks(query: String): Result<List<Book>> = withContext(Dispatchers.IO) {
        val url = "$googleBooksApiBase/volumes?q=${URLEncoder.encode(query.trim(), "UTF-8")}&maxResults=10"
        val req = Request.Builder().url(url).get().build()
        runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IllegalStateException("Google Books HTTP ${res.code}")
                val root = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val items = root["items"]?.jsonArray ?: JsonArray(emptyList())
                items.mapNotNull { el ->
                    val obj = el.jsonObject
                    val vid = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val info = obj["volumeInfo"]?.jsonObject ?: return@mapNotNull null
                    val title = info["title"]?.jsonPrimitive?.content?.trim() ?: return@mapNotNull null
                    val authors = info["authors"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content }?.joinToString(", ") ?: "Unknown Author"
                    val desc = info["description"]?.jsonPrimitive?.content?.trim() ?: "Metadata fetched from Google Books."
                    val cat = info["categories"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.content ?: "Personal Development"
                    val rating = info["averageRating"]?.jsonPrimitive?.content?.toDoubleOrNull()
                    val pubYear = info["publishedDate"]?.jsonPrimitive?.content?.take(4)?.toIntOrNull()
                    val previewUrl = info["previewLink"]?.jsonPrimitive?.content
                    val infoUrl = info["infoLink"]?.jsonPrimitive?.content
                    val bookId = "gbook_$vid"
                    Book(
                        id = bookId,
                        title = title,
                        author = authors,
                        tagline = desc.take(160),
                        kind = "notes",
                        category = CuratedLibraryCatalog.inferCategory(Book(bookId, title, authors, desc, category = cat)),
                        difficulty = "Intermediate",
                        rating = rating,
                        ratingSource = if (rating != null) "Google Books" else null,
                        publishedYear = pubYear,
                        previewUrl = previewUrl,
                        infoUrl = infoUrl,
                        sourceProvider = "Google Books",
                        chapters = listOf(
                            Chapter(
                                id = "${bookId}_overview",
                                part = "ONLINE DISCOVERY",
                                title = "Overview & Study Notes",
                                body = desc.chunked(380).ifEmpty { listOf(desc) },
                                keyIdeas = listOf(
                                    "Source: Google Books catalog (${pubYear ?: "N/A"})",
                                    "Add reading goals, margin highlights & action tasks while studying.",
                                ),
                                reflection = "Which chapter or concept from $title applies most directly to your current goal?",
                            ),
                        ),
                    )
                }
            }
        }
    }

    suspend fun searchOpenLibrary(query: String): Result<List<Book>> = withContext(Dispatchers.IO) {
        val url = "$openLibraryApiBase/search.json?q=${URLEncoder.encode(query.trim(), "UTF-8")}&limit=10"
        val req = Request.Builder().url(url).get().build()
        runCatching {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IllegalStateException("Open Library HTTP ${res.code}")
                val root = json.parseToJsonElement(res.body?.string().orEmpty()).jsonObject
                val docs = root["docs"]?.jsonArray ?: JsonArray(emptyList())
                docs.mapNotNull { el ->
                    val doc = el.jsonObject
                    val key = doc["key"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = doc["title"]?.jsonPrimitive?.content?.trim() ?: return@mapNotNull null
                    val author = doc["author_name"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.content ?: "Unknown Author"
                    val year = doc["first_publish_year"]?.jsonPrimitive?.content?.toIntOrNull()
                    val rating = doc["ratings_average"]?.jsonPrimitive?.content?.toDoubleOrNull()
                    val olUrl = "https://openlibrary.org$key"
                    val bookId = "ol_${key.replace("/", "_").trim('_')}"
                    Book(
                        id = bookId,
                        title = title,
                        author = author,
                        tagline = "Open Library catalog record${year?.let { " ($it)" } ?: ""}. Tap Preview in browser or capture study notes.",
                        kind = "notes",
                        category = CuratedLibraryCatalog.inferCategory(Book(bookId, title, author, "")),
                        difficulty = "Intermediate",
                        rating = rating?.let { kotlin.math.round(it * 10.0) / 10.0 },
                        ratingSource = if (rating != null) "Open Library" else null,
                        publishedYear = year,
                        previewUrl = olUrl,
                        infoUrl = olUrl,
                        sourceProvider = "Open Library",
                        chapters = listOf(
                            Chapter(
                                id = "${bookId}_overview",
                                part = "OPEN LIBRARY",
                                title = "Reading Guide & Companion Notes",
                                body = listOf(
                                    "$title by $author${year?.let { " (First published $it)" } ?: ""}.",
                                    "Use the legal Preview / Open Library link to read available editions online while capturing bookmarks, highlights, and action items here.",
                                ),
                                keyIdeas = listOf("Use Highlights below to record important quotes and page numbers."),
                                exercise = "Add one key takeaway and link it to a Planner task.",
                            ),
                        ),
                    )
                }
            }
        }
    }
}
