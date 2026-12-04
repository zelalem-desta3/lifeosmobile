package com.example.lifeos.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.BookHighlight
import com.example.lifeos.domain.BookProgress
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.condensedPercent
import com.example.lifeos.domain.library.CuratedLibraryCatalog
import com.example.lifeos.domain.library.SpacedRepetitionEngine
import com.example.lifeos.domain.readMinutesOf
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.NewsreaderFontFamily
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun LibraryListScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val customBooks by vm.customBooks.collectAsStateWithLifecycle()
    val books = remember(vm.books, customBooks) { CuratedLibraryCatalog.mergedBooks(vm.books, customBooks) }
    val progressList by vm.bookProgressList.collectAsStateWithLifecycle()
    val flashcards by vm.sm2Flashcards.collectAsStateWithLifecycle()

    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var statusTab by remember { mutableStateOf("All") } // All | Reading | Want to Read | Completed | SM-2 Review | Discover Online
    var onlineQuery by remember { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<Book>>(emptyList()) }
    var onlineSearching by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }

    val todayKey = remember { todayDateKey() }
    val analytics = remember(books, progressList, flashcards, todayKey) {
        SpacedRepetitionEngine.summarizeAnalytics(books, progressList, flashcards, todayKey)
    }
    val dueCards = remember(flashcards, todayKey) {
        flashcards.filter { SpacedRepetitionEngine.isDue(it, todayKey) }
    }
    var revealBack by remember { mutableStateOf(false) }

    val filtered = remember(books, progressList, search, selectedCategory, statusTab) {
        books.filter { book ->
            val catOk = selectedCategory == "All" || book.category.equals(selectedCategory, ignoreCase = true)
            val bp = progressList.firstOrNull { it.id == book.id }
            val statusOk = when (statusTab) {
                "Reading" -> bp?.status == "reading"
                "Want to Read" -> bp?.status == "want_to_read"
                "Completed" -> bp?.status == "completed" || (bp != null && book.chapters.isNotEmpty() && bp.readChapters.size >= book.chapters.size)
                else -> true
            }
            val textOk = search.isBlank() ||
                book.title.contains(search, true) ||
                book.author.contains(search, true) ||
                book.tagline.contains(search, true) ||
                book.category.contains(search, true)
            catOk && statusOk && textOk
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "LIFEOS Library",
                subtitle = "${books.size} playbooks · ${CuratedLibraryCatalog.categories.size} categories · SM-2 Deck",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 860.dp) {
            LifeosCard(accentBorder = c.accentDim, elevated = true) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(icon = Icons.Outlined.MenuBook)
                    Column(Modifier.weight(1f)) {
                        Eyebrow("KNOWLEDGE LIBRARY & SM-2 SPACED REPETITION")
                        MutedText("${CuratedLibraryCatalog.categories.size} curated disciplines, Google Books & Open Library, SM-2 flashcards & goal links.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Books", "${books.size}", icon = Icons.Outlined.MenuBook, accentColor = c.accent, modifier = Modifier.weight(1f))
                    MetricTile("Done", "${analytics.booksCompleted}", icon = Icons.Outlined.CheckCircle, accentColor = c.info, modifier = Modifier.weight(1f))
                    MetricTile("Due Cards", "${analytics.dueFlashcards}", icon = Icons.Outlined.Timer, accentColor = c.warn, modifier = Modifier.weight(1f))
                    MetricTile("Today", "${analytics.minutesReadToday}m", icon = Icons.Outlined.StarOutline, accentColor = c.accent, modifier = Modifier.weight(1f))
                }
                val challengeTarget = progressList.firstOrNull()?.challengeTargetBooks ?: 12
                MutedText("Annual Reading Challenge: ${analytics.booksCompleted}/$challengeTarget completed · ${analytics.totalHighlights} highlights · ${analytics.reviewedFlashcards} total SM-2 reviews")
                ProgressBar(fraction = (analytics.booksCompleted.toFloat() / challengeTarget.coerceAtLeast(1)).coerceIn(0f, 1f))
                LifeosSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search books, authors, categories…",
                    testTag = "lib_search_input",
                )
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Reading", "Want to Read", "Completed", "SM-2 Review (${dueCards.size})", "Discover Online").forEach { tab ->
                    val normalized = if (tab.startsWith("SM-2 Review")) "SM-2 Review" else tab
                    FilterChipPill(tab, statusTab == normalized, { statusTab = normalized }, testTag = "lib_status_${normalized.lowercase().replace(" ", "_")}")
                }
            }

            if (statusTab == "SM-2 Review") {
                LifeosCard(accentBorder = c.accent, stripeColor = c.accent, testTag = "lib_sm2_review_card") {
                    Eyebrow("SUPERMEMO-2 SPACED REPETITION QUEUE")
                    val current = dueCards.firstOrNull()
                    if (current == null) {
                        MutedText("All ${flashcards.size} flashcard(s) are up to date! Open any book in the Reader and tap 'Generate SM-2 Cards' to build your study deck.")
                    } else {
                        MutedText("${current.bookTitle} · EF ${current.easeFactor} · Interval ${current.intervalDays}d · Rep #${current.repetitions}")
                        Text(current.front, style = MaterialTheme.typography.titleMedium, color = c.text)
                        if (revealBack) {
                            LifeosCard(backgroundColor = c.surface2) {
                                Text(current.back, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SecondaryBtn("Again (1)", onClick = { scope.launch { vm.gradeFlashcard(current, 1); revealBack = false } }, testTag = "sm2_grade_again")
                                SecondaryBtn("Hard (3)", onClick = { scope.launch { vm.gradeFlashcard(current, 3); revealBack = false } }, testTag = "sm2_grade_hard")
                                PrimaryBtn("Good (4)", onClick = { scope.launch { vm.gradeFlashcard(current, 4); revealBack = false } }, testTag = "sm2_grade_good")
                                SecondaryBtn("Easy (5)", onClick = { scope.launch { vm.gradeFlashcard(current, 5); revealBack = false } }, testTag = "sm2_grade_easy")
                            }
                        } else {
                            PrimaryBtn("Reveal Answer", onClick = { revealBack = true }, testTag = "sm2_reveal_btn")
                        }
                    }
                }
            } else if (statusTab == "Discover Online") {
                LifeosCard(stripeColor = c.info) {
                    Eyebrow("GOOGLE BOOKS & OPEN LIBRARY DISCOVERY")
                    MutedText("Search legal open catalogs & metadata. Add books directly into your personal LIFEOS Library with full Reader notes, highlights & external previews.")
                    LifeosTextField(
                        value = onlineQuery,
                        onValueChange = { onlineQuery = it },
                        label = "Search title, author, or ISBN",
                        placeholder = "Designing Data-Intensive Applications",
                        testTag = "lib_online_query_input",
                    )
                    PrimaryBtn(
                        label = if (onlineSearching) "Searching…" else "Search Google Books & Open Library",
                        icon = Icons.Outlined.Search,
                        enabled = !onlineSearching && onlineQuery.trim().length >= 2,
                        onClick = {
                            scope.launch {
                                onlineSearching = true
                                onlineError = null
                                vm.searchBooksOnline(onlineQuery)
                                    .onSuccess { onlineResults = it }
                                    .onFailure { onlineError = it.message ?: "Online discovery unavailable." }
                                onlineSearching = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lib_online_search_btn",
                    )
                    onlineError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = c.warn)
                    }
                }

                onlineResults.forEach { book ->
                    val alreadySaved = books.any { it.id == book.id }
                    LifeosCard(stripeColor = c.info) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(book.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText("${book.author}${book.publishedYear?.let { " · $it" } ?: ""} · ${book.sourceProvider}")
                            }
                            book.rating?.let { r ->
                                StatusPill("★ $r", "warn")
                            }
                        }
                        MutedText(book.tagline)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryBtn(
                                label = if (alreadySaved) "Open in Reader" else "Save to Library",
                                icon = if (alreadySaved) Icons.Outlined.MenuBook else Icons.Outlined.LibraryAdd,
                                onClick = {
                                    scope.launch {
                                        if (!alreadySaved) vm.saveDiscoveredBook(book)
                                        onNavigate(Route.BookReader(book.id))
                                    }
                                },
                            )
                            (book.previewUrl ?: book.infoUrl)?.let { link ->
                                SecondaryBtn(
                                    label = "Legal Preview",
                                    icon = Icons.Outlined.OpenInBrowser,
                                    onClick = {
                                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChipPill("All", selectedCategory == "All", { selectedCategory = "All" }, testTag = "lib_cat_all")
                    CuratedLibraryCatalog.categories.forEach { cat ->
                        FilterChipPill(cat, selectedCategory == cat, { selectedCategory = cat })
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyState("No matching books", "Clear filters or try Discover Online to search Google Books & Open Library.", Icons.Outlined.MenuBook)
                }
                filtered.forEach { book ->
                    val bp = progressList.firstOrNull { it.id == book.id }
                    val readCount = bp?.readChapters?.size ?: 0
                    val totalChapters = book.chapters.size.coerceAtLeast(1)
                    val pct = (readCount.toFloat() / totalChapters).coerceIn(0f, 1f)
                    val mins = remember(book.id) { readMinutesOf(book.chapters) }
                    val condPct = remember(book.id) { condensedPercent(book) }

                    LifeosCard(
                        onClick = { onNavigate(Route.BookReader(book.id)) },
                        stripeColor = when {
                            bp?.status == "completed" || readCount >= totalChapters -> c.accent
                            readCount > 0 -> c.info
                            else -> null
                        },
                        testTag = "book_card_${book.id}",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(book.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                MutedText("${book.author} · $mins min · ${book.category}")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                book.rating?.let { r -> StatusPill("★ $r${book.ratingSource?.let { " ($it)" } ?: ""}", "warn") }
                                StatusPill(
                                    label = if (book.kind == "condensed") "Condensed${condPct?.let { " $it%" } ?: ""}" else book.difficulty,
                                    tone = if (readCount == totalChapters) "accent" else "info",
                                )
                            }
                        }
                        MutedText(book.tagline)
                        ProgressBar(fraction = pct)
                        MutedText("$readCount/$totalChapters chapters read · Status: ${bp?.status?.replace('_', ' ') ?: "Not started"}")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun BookReaderScreen(
    vm: LifeosViewModel,
    bookId: String,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val customBooks by vm.customBooks.collectAsStateWithLifecycle()
    val books = remember(vm.books, customBooks) { CuratedLibraryCatalog.mergedBooks(vm.books, customBooks) }
    val book = remember(bookId, books) {
        books.firstOrNull { it.id == bookId }
            ?: CuratedLibraryCatalog.curatedClassics.firstOrNull { it.id == bookId }
    }
    val progressList by vm.bookProgressList.collectAsStateWithLifecycle()

    if (book == null || book.chapters.isEmpty()) {
        Scaffold(containerColor = c.bg, topBar = { LifeosTopBar(title = "Book Reader", onBack = onBack) }) { p ->
            LifeosScrollScreen(Modifier.padding(p)) {
                EmptyState("Book unavailable", "Pick a book from the Library.", Icons.Outlined.MenuBook)
            }
        }
        return
    }

    val saved = progressList.firstOrNull { it.id == book.id } ?: BookProgress(id = book.id)
    val activeChapterId = saved.chapterId?.takeIf { id -> book.chapters.any { it.id == id } } ?: book.chapters.first().id
    val chapterIdx = book.chapters.indexOfFirst { it.id == activeChapterId }.coerceAtLeast(0)
    val chapter = book.chapters[chapterIdx]
    val isRead = chapter.id in saved.readChapters
    val isBookmarked = chapter.id in saved.bookmarks

    val scaleLabels = listOf("A", "A+", "A++", "A+++")
    val bodySizes = listOf(16.sp, 18.sp, 20.sp, 23.sp)
    val lineSpacingMultipliers = listOf(1.35f, 1.55f, 1.8f)
    val sizeLevel = saved.fontSizeLevel.coerceIn(0, 3)
    val spacingLevel = saved.lineSpacingLevel.coerceIn(0, 2)

    val (paperBg, paperText, paperSub) = when (saved.readerSurface) {
        "midnight" -> Triple(Color(0xFF060B16), Color(0xFFE5EDF8), Color(0xFF9FB0C7))
        "sepia" -> Triple(Color(0xFFF3E9D2), Color(0xFF2B2118), Color(0xFF5D4C3A))
        "paper" -> Triple(Color(0xFFFAF9F5), Color(0xFF1A1D24), Color(0xFF4B5563))
        else -> Triple(c.surface, c.text, c.sub)
    }

    var noteDraft by remember(book.id, saved.notes) { mutableStateOf(saved.notes ?: "") }
    var chapterQuery by remember(book.id) { mutableStateOf("") }
    var highlightExcerpt by remember(book.id, chapter.id) { mutableStateOf("") }
    var highlightNote by remember(book.id, chapter.id) { mutableStateOf("") }
    val todayKey = remember { todayDateKey() }
    val minutesToday = if (saved.lastReadDateKey == todayKey) saved.minutesReadToday else 0

    fun saveBp(next: BookProgress) {
        scope.launch { vm.saveBookProgress(next) }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = book.title,
                subtitle = "${chapterIdx + 1}/${book.chapters.size} · ${book.author}",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 860.dp) {
            LifeosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Font & Spacing", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        scaleLabels.forEachIndexed { idx, lbl ->
                            FilterChipPill(
                                label = lbl,
                                selected = sizeLevel == idx,
                                onClick = { saveBp(saved.copy(fontSizeLevel = idx)) },
                                testTag = "reader_font_$idx",
                            )
                        }
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Compact", "Balanced", "Relaxed").forEachIndexed { idx, lbl ->
                        FilterChipPill("Line: $lbl", spacingLevel == idx, { saveBp(saved.copy(lineSpacingLevel = idx)) })
                    }
                    listOf("theme" to "Theme", "midnight" to "Midnight", "sepia" to "Sepia", "paper" to "Paper").forEach { (key, lbl) ->
                        FilterChipPill(lbl, saved.readerSurface == key, { saveBp(saved.copy(readerSurface = key)) }, testTag = "reader_surface_$key")
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("want_to_read" to "Want to Read", "reading" to "Reading", "completed" to "Completed").forEach { (st, lbl) ->
                        FilterChipPill(lbl, saved.status == st, { saveBp(saved.copy(status = st)) })
                    }
                    FilterChipPill(
                        label = if (isBookmarked) "Bookmarked ✓" else "Bookmark Ch.",
                        selected = isBookmarked,
                        onClick = {
                            val next = if (isBookmarked) saved.bookmarks - chapter.id else (saved.bookmarks + chapter.id).distinct()
                            saveBp(saved.copy(bookmarks = next))
                        },
                        testTag = "reader_bookmark_btn",
                    )
                    FilterChipPill(
                        label = "+10m Read ($minutesToday/${saved.dailyGoalMinutes}m)",
                        selected = minutesToday >= saved.dailyGoalMinutes,
                        onClick = {
                            saveBp(saved.copy(minutesReadToday = minutesToday + 10, lastReadDateKey = todayKey))
                            vm.showMessage("Logged +10m reading today.")
                        },
                    )
                }
                LifeosSearchBar(
                    query = chapterQuery,
                    onQueryChange = { chapterQuery = it },
                    placeholder = "Search inside this chapter…",
                    testTag = "reader_chapter_search",
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    book.chapters.forEachIndexed { idx, ch ->
                        val chRead = ch.id in saved.readChapters
                        val bm = if (ch.id in saved.bookmarks) " ★" else ""
                        FilterChipPill(
                            label = "${idx + 1}. ${ch.title.take(18)}${if (chRead) " ✓" else ""}$bm",
                            selected = ch.id == chapter.id,
                            onClick = { saveBp(saved.copy(chapterId = ch.id)) },
                            testTag = "reader_ch_$idx",
                        )
                    }
                }
            }

            LifeosCard(accentBorder = c.accentDim, backgroundColor = paperBg) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (!chapter.part.isNullOrBlank()) Eyebrow(chapter.part)
                        Text(
                            text = chapter.title,
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            color = paperText,
                        )
                    }
                    androidx.compose.material3.Icon(
                        imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Chapter bookmark status",
                        tint = if (isBookmarked) c.warn else paperSub,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!chapter.tool.isNullOrBlank()) StatusPill(label = "Tool: ${chapter.tool}", tone = "accent")
                    StatusPill(label = book.sourceProvider, tone = "info")
                    (book.previewUrl ?: book.infoUrl)?.let { url ->
                        QuietBtn("Open Preview", icon = Icons.Outlined.OpenInBrowser, onClick = {
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        })
                    }
                }

                Spacer(Modifier.height(4.dp))
                val matchingParas = remember(chapter, chapterQuery) {
                    if (chapterQuery.isBlank()) chapter.body
                    else chapter.body.filter { it.contains(chapterQuery, ignoreCase = true) }
                }
                if (matchingParas.isEmpty()) {
                    Text("No paragraphs in this chapter match \"$chapterQuery\".", style = MaterialTheme.typography.bodySmall, color = paperSub)
                } else {
                    matchingParas.forEach { para ->
                        Text(
                            text = para,
                            fontFamily = NewsreaderFontFamily,
                            fontSize = bodySizes[sizeLevel],
                            lineHeight = (bodySizes[sizeLevel].value * lineSpacingMultipliers[spacingLevel]).sp,
                            color = paperText,
                        )
                    }
                }

                if (chapter.keyIdeas.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Eyebrow("KEY IDEAS")
                    chapter.keyIdeas.forEach { idea ->
                        Text("• $idea", style = MaterialTheme.typography.bodyMedium, color = paperSub)
                    }
                }

                if (!chapter.exercise.isNullOrBlank()) {
                    LifeosCard(backgroundColor = c.surface2) {
                        Eyebrow("PRACTICE EXERCISE")
                        Text(chapter.exercise, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                }
                if (!chapter.reflection.isNullOrBlank()) {
                    LifeosCard(backgroundColor = c.surface2) {
                        Eyebrow("REFLECTION")
                        Text(chapter.reflection, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                    }
                }
                if (!chapter.example.isNullOrBlank()) {
                    LifeosCard(backgroundColor = c.surface2) {
                        Eyebrow("EXAMPLE")
                        Text(chapter.example, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = if (isRead) "Marked read ✓" else "Mark chapter read",
                        icon = Icons.Outlined.CheckCircle,
                        onClick = {
                            val nextRead = if (isRead) saved.readChapters - chapter.id else (saved.readChapters + chapter.id).distinct()
                            val nextStatus = if (nextRead.size >= book.chapters.size) "completed" else "reading"
                            saveBp(saved.copy(readChapters = nextRead, chapterId = chapter.id, status = nextStatus))
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "reader_mark_read",
                    )
                    if (chapterIdx < book.chapters.lastIndex) {
                        SecondaryBtn(
                            label = "Next →",
                            onClick = {
                                val nextCh = book.chapters[chapterIdx + 1]
                                val nextRead = (saved.readChapters + chapter.id).distinct()
                                saveBp(saved.copy(chapterId = nextCh.id, readChapters = nextRead))
                            },
                            testTag = "reader_next_ch",
                        )
                    }
                }
            }

            LifeosCard {
                Eyebrow("HIGHLIGHTS & ANNOTATIONS (${saved.highlights.size})")
                LifeosTextField(highlightExcerpt, { highlightExcerpt = it }, "Highlight quote or insight", testTag = "reader_highlight_input")
                LifeosTextField(highlightNote, { highlightNote = it }, "Personal annotation (optional)")
                SecondaryBtn(
                    label = "Save Highlight",
                    icon = Icons.Outlined.Add,
                    enabled = highlightExcerpt.trim().isNotEmpty(),
                    onClick = {
                        val hl = BookHighlight(
                            id = UUID.randomUUID().toString(),
                            chapterId = chapter.id,
                            excerpt = highlightExcerpt.trim(),
                            note = highlightNote.trim(),
                            createdAt = System.currentTimeMillis(),
                        )
                        saveBp(saved.copy(highlights = saved.highlights + hl))
                        highlightExcerpt = ""
                        highlightNote = ""
                        vm.showMessage("Highlight saved.")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "reader_highlight_add",
                )
                saved.highlights.reversed().forEach { hl ->
                    LifeosCard(backgroundColor = c.surface2, stripeColor = c.warn) {
                        Text("“${hl.excerpt}”", style = MaterialTheme.typography.bodyMedium, color = c.text)
                        if (hl.note.isNotBlank()) MutedText("Note: ${hl.note}")
                    }
                }
            }

            LifeosCard {
                Eyebrow("YOUR BOOK NOTES & ACTIONS")
                LifeosTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = "Margin notes",
                    placeholder = "Capture key takeaways to turn into goals or habits…",
                    singleLine = false,
                    minLines = 3,
                    testTag = "reader_notes_input",
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "Save notes",
                        onClick = {
                            saveBp(saved.copy(notes = noteDraft))
                            vm.showMessage("Book notes saved.")
                        },
                        testTag = "reader_notes_save",
                    )
                    SecondaryBtn(
                        label = "→ Add Task",
                        enabled = noteDraft.trim().isNotEmpty(),
                        onClick = {
                            scope.launch {
                                val title = noteDraft.trim().lines().firstOrNull { it.isNotBlank() }?.take(110) ?: "${book.title} takeaway"
                                vm.addTask(title = title, dueAt = todayKey)
                                vm.showMessage("Turned note into Planner task.")
                            }
                        },
                        testTag = "reader_notes_to_task",
                    )
                    SecondaryBtn(
                        label = "→ Second Brain",
                        enabled = noteDraft.trim().isNotEmpty(),
                        onClick = {
                            scope.launch {
                                vm.saveFeatureRecord(
                                    "knowledge_notes",
                                    FeatureRecord(
                                        id = UUID.randomUUID().toString(),
                                        fields = mapOf(
                                            "title" to "Book Notes: ${book.title}",
                                            "body" to noteDraft.trim(),
                                            "tags" to "book,${book.category.lowercase()}",
                                        ),
                                        status = "Captured",
                                    ),
                                )
                                vm.showMessage("Saved takeaway to Second Brain Notes.")
                            }
                        },
                        testTag = "reader_notes_to_brain",
                    )
                    QuietBtn(
                        label = "Review Reminder",
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = {
                            scope.launch {
                                vm.addReminder("Review highlights: ${book.title}", null, 20, 0, "none", "book", book.id)
                                vm.showMessage("Scheduled evening review reminder for ${book.title}.")
                            }
                        },
                        testTag = "reader_review_reminder_btn",
                    )
                }
            }
            LifeosCard {
                Eyebrow("SPACED REPETITION & GOAL/SKILL LINKS")
                val goals by vm.goals.collectAsStateWithLifecycle()
                val skills by vm.skillsInventory.collectAsStateWithLifecycle()
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = "Generate SM-2 Flashcards",
                        onClick = { scope.launch { vm.generateSm2CardsForBook(book, saved) } },
                        testTag = "reader_generate_sm2_btn",
                    )
                    goals.firstOrNull { it.status == "active" }?.let { g ->
                        SecondaryBtn(
                            label = if (saved.linkedGoalId == g.id) "Linked: ${g.title.take(16)} ✓" else "Link Goal: ${g.title.take(16)}",
                            onClick = { saveBp(saved.copy(linkedGoalId = g.id)) },
                        )
                    }
                    skills.firstOrNull()?.let { s ->
                        SecondaryBtn(
                            label = if (saved.linkedSkillId == s.id) "Linked Skill: ${s.name.take(14)} ✓" else "Link Skill: ${s.name.take(14)}",
                            onClick = { saveBp(saved.copy(linkedSkillId = s.id)) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
