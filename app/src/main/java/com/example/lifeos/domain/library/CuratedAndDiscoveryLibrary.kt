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
        "Systems Architecture & Cloud",
        "Economics & Behavioral Science",
        "Mathematics & Logic",
        "Writing & Rhetoric",
        "Design & UX Engineering",
        "Biology & Neuroscience",
        "Law, Ethics & Governance",
        "Management & Operations",
        "Literature & Critical Thinking",
        "Language & Memory Systems",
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
        ratingSource = "LIFEOS Curated Index",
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
        curatedBook(
            id = "curated_sre_google",
            title = "Site Reliability Engineering",
            author = "Betsy Beyer et al.",
            tagline = "How production engineering teams manage SLOs, error budgets, and resilient cloud systems.",
            category = "Systems Architecture & Cloud",
            difficulty = "Advanced",
            rating = 4.8,
            year = 2016,
            infoUrl = "https://openlibrary.org/search?q=Site+Reliability+Engineering",
            ideas = listOf("Error budgets align feature velocity with reliability.", "Eliminate repetitive toil through automated diagnostics.", "Blameless postmortems accelerate systemic learning."),
            exercise = "Define one measurable availability SLO in LIFEOS Dev & IT Ops Center.",
        ),
        curatedBook(
            id = "curated_misbehaving",
            title = "Misbehaving",
            author = "Richard Thaler",
            tagline = "The making of behavioral economics and real-world human decision incentives.",
            category = "Economics & Behavioral Science",
            difficulty = "Intermediate",
            rating = 4.6,
            year = 2015,
            infoUrl = "https://openlibrary.org/search?q=Misbehaving+Richard+Thaler",
            ideas = listOf("Account for mental accounting and loss aversion in budgets.", "Design defaults that guide optimal long-term behavior.", "Test behavioral interventions with controlled experiments."),
            exercise = "Design a 14-day financial or habit experiment in LIFEOS Experiments Lab.",
        ),
        curatedBook(
            id = "curated_how_to_solve_it",
            title = "How to Solve It",
            author = "George Pólya",
            tagline = "Timeless four-step heuristics for rigorous mathematical and algorithmic problem solving.",
            category = "Mathematics & Logic",
            difficulty = "Intermediate",
            rating = 4.9,
            year = 1945,
            infoUrl = "https://openlibrary.org/search?q=How+to+Solve+It+Polya",
            ideas = listOf("Understand the unknown, data, and constraints before computing.", "Solve an easier analog or work backward from the target.", "Verify every proof step and generalize the pattern."),
            exercise = "Apply the 4-step Pólya frame to your hardest open Project blocker.",
        ),
        curatedBook(
            id = "curated_on_writing_well",
            title = "On Writing Well",
            author = "William Zinsser",
            tagline = "Strip every sentence to its cleanest components: clarity, simplicity, and human voice.",
            category = "Writing & Rhetoric",
            difficulty = "Beginner",
            rating = 4.8,
            year = 1976,
            infoUrl = "https://openlibrary.org/search?q=On+Writing+Well+Zinsser",
            ideas = listOf("Clutter is the disease of clear communication.", "Every paragraph should advance one clear idea.", "Rewrite ruthlessly to respect the reader's attention."),
            exercise = "Draft and tighten a technical note in LIFEOS Document Studio.",
        ),
        curatedBook(
            id = "curated_design_everyday_things",
            title = "The Design of Everyday Things",
            author = "Don Norman",
            tagline = "Affordances, signifiers, constraints, and error-tolerant interactive design.",
            category = "Design & UX Engineering",
            difficulty = "Beginner",
            rating = 4.8,
            year = 2013,
            infoUrl = "https://openlibrary.org/search?q=Design+of+Everyday+Things",
            ideas = listOf("Good signifiers eliminate confusion without manuals.", "Design conceptual models that match user expectations.", "Prevent irreversible slips with clear confirmation gates."),
            exercise = "Audit one workflow or product screen for missing signifiers.",
        ),
        curatedBook(
            id = "curated_behave",
            title = "Behave",
            author = "Robert Sapolsky",
            tagline = "The neurobiology and stress physiology behind human focus, impulse, and habit.",
            category = "Biology & Neuroscience",
            difficulty = "Advanced",
            rating = 4.8,
            year = 2017,
            infoUrl = "https://openlibrary.org/search?q=Behave+Robert+Sapolsky",
            ideas = listOf("Chronic stress shifts decision weight from prefrontal cortex to reactive loops.", "Environment and glucose/sleep baseline shape self-control.", "Recovery protects executive function."),
            exercise = "Log sleep and stress trends in Life Balance for 7 consecutive days.",
        ),
        curatedBook(
            id = "curated_justice",
            title = "Justice: What's the Right Thing to Do?",
            author = "Michael Sandel",
            tagline = "Structured ethical frameworks for governance, rights, fairness, and AI boundaries.",
            category = "Law, Ethics & Governance",
            difficulty = "Intermediate",
            rating = 4.7,
            year = 2009,
            infoUrl = "https://openlibrary.org/search?q=Justice+Michael+Sandel",
            ideas = listOf("Compare utilitarian outcomes against universal rights and virtue.", "Make implicit ethical assumptions explicit in policy rules.", "Hold automated decisions accountable to transparent principles."),
            exercise = "Review LIFEOS Autonomy & AI Privacy gates against your ethical standard.",
        ),
        curatedBook(
            id = "curated_high_output_management",
            title = "High Output Management",
            author = "Andrew S. Grove",
            tagline = "Leverage, bottleneck indicators, and operational cadence for effective execution.",
            category = "Management & Operations",
            difficulty = "Intermediate",
            rating = 4.8,
            year = 1983,
            infoUrl = "https://openlibrary.org/search?q=High+Output+Management+Grove",
            ideas = listOf("Identify the limiting step in every workflow pipeline.", "Manage by leading indicators paired with crisp output metrics.", "High-leverage reviews multiply team and personal clarity."),
            exercise = "Identify your weekly bottleneck indicator in LIFEOS Insights.",
        ),
        curatedBook(
            id = "curated_how_to_read_a_book",
            title = "How to Read a Book",
            author = "Mortimer J. Adler & Charles Van Doren",
            tagline = "Inspectional, analytical, and syntopical reading methods for deep synthesis.",
            category = "Literature & Critical Thinking",
            difficulty = "Intermediate",
            rating = 4.7,
            year = 1972,
            infoUrl = "https://openlibrary.org/search?q=How+to+Read+a+Book+Adler",
            ideas = listOf("Map the structure of a work during inspectional skimming first.", "Interrogate the author's core propositions before agreeing or disagreeing.", "Syntopical reading connects arguments across multiple books."),
            exercise = "Write 3 structural questions before reading your next book chapter.",
        ),
        curatedBook(
            id = "curated_make_it_stick",
            title = "Make It Stick",
            author = "Peter C. Brown et al.",
            tagline = "Cognitive science of retrieval practice, spaced repetition, and durable mastery.",
            category = "Language & Memory Systems",
            difficulty = "Beginner",
            rating = 4.8,
            year = 2014,
            infoUrl = "https://openlibrary.org/search?q=Make+It+Stick+Brown",
            ideas = listOf("Active recall outperforms passive re-reading by wide margins.", "Spaced intervals and interleaving cement long-term memory.", "Desirable difficulty builds durable retrieval pathways."),
            exercise = "Generate SM-2 flashcards from any book chapter and complete today's due reviews.",
        ),
    )

    fun inferCategory(book: Book): String {
        if (book.category.isNotBlank() && book.category != "Personal Development") return book.category
        val text = "${book.title} ${book.tagline} ${book.author}".lowercase()
        return when {
            text.contains("cloud") || text.contains("reliability") || text.contains("kubernetes") -> "Systems Architecture & Cloud"
            text.contains("econom") || text.contains("incentive") || text.contains("behavioral") -> "Economics & Behavioral Science"
            text.contains("math") || text.contains("logic") || text.contains("proof") -> "Mathematics & Logic"
            text.contains("writing") || text.contains("rhetoric") || text.contains("prose") -> "Writing & Rhetoric"
            text.contains("design") || text.contains("ux") || text.contains("usability") -> "Design & UX Engineering"
            text.contains("neuro") || text.contains("biology") || text.contains("brain") -> "Biology & Neuroscience"
            text.contains("ethic") || text.contains("law") || text.contains("justice") || text.contains("governance") -> "Law, Ethics & Governance"
            text.contains("management") || text.contains("operations") || text.contains("output") -> "Management & Operations"
            text.contains("literature") || text.contains("read a book") || text.contains("critical") -> "Literature & Critical Thinking"
            text.contains("spaced") || text.contains("memory") || text.contains("language") || text.contains("stick") -> "Language & Memory Systems"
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
