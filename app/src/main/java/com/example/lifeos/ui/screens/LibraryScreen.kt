package com.example.lifeos.ui.screens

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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MenuBook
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.BookProgress
import com.example.lifeos.domain.condensedPercent
import com.example.lifeos.domain.readMinutesOf
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosSearchBar
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.ProgressBar
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.NewsreaderFontFamily
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun LibraryListScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val books = vm.books
    val progressList by vm.bookProgressList.collectAsStateWithLifecycle()

    var search by remember { mutableStateOf("") }
    val filtered = remember(books, search) {
        books.filter {
            search.isBlank() || it.title.contains(search, true) || it.author.contains(search, true) || it.tagline.contains(search, true)
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Book Library",
                subtitle = "${books.size} condensed playbooks & syntheses",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(icon = Icons.Outlined.MenuBook)
                    Column(Modifier.weight(1f)) {
                        Eyebrow("OFFLINE READING & SYNTHESES")
                        MutedText("Full condensed playbooks with persistent chapter tracking & notes.")
                    }
                }
                LifeosSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search books, authors, topics…",
                    testTag = "lib_search_input",
                )
            }
            if (filtered.isEmpty()) {
                EmptyState("No matching books", "Clear your search filter to browse all ${books.size} books.", Icons.Outlined.MenuBook)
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
                        readCount >= totalChapters -> c.accent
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
                            MutedText("${book.author} · $mins min read")
                        }
                        StatusPill(
                            label = if (book.kind == "condensed") "Condensed${condPct?.let { " $it%" } ?: ""}" else "Notes",
                            tone = if (readCount == totalChapters) "accent" else "info",
                        )
                    }
                    MutedText(book.tagline)
                    ProgressBar(fraction = pct)
                    MutedText("$readCount/$totalChapters chapters marked read")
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
    val scope = rememberCoroutineScope()
    val book = remember(bookId) { vm.books.firstOrNull { it.id == bookId } }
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

    val scaleLabels = listOf("A", "A+", "A++", "A+++")
    val bodySizes = listOf(16.sp, 18.sp, 20.sp, 23.sp)
    val lineHeights = listOf(25.sp, 28.sp, 31.sp, 35.sp)
    val sizeLevel = saved.fontSizeLevel.coerceIn(0, 3)

    var noteDraft by remember(book.id, saved.notes) { mutableStateOf(saved.notes ?: "") }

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
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Font size", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    book.chapters.forEachIndexed { idx, ch ->
                        val chRead = ch.id in saved.readChapters
                        FilterChipPill(
                            label = "${idx + 1}. ${ch.title.take(20)}${if (chRead) " ✓" else ""}",
                            selected = ch.id == chapter.id,
                            onClick = { saveBp(saved.copy(chapterId = ch.id)) },
                            testTag = "reader_ch_$idx",
                        )
                    }
                }
            }

            LifeosCard(accentBorder = c.accentDim) {
                if (!chapter.part.isNullOrBlank()) Eyebrow(chapter.part)
                Text(
                    text = chapter.title,
                    fontFamily = NewsreaderFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    color = c.text,
                )
                if (!chapter.tool.isNullOrBlank()) StatusPill(label = "Tool: ${chapter.tool}", tone = "accent")

                Spacer(Modifier.height(4.dp))
                chapter.body.forEach { para ->
                    Text(
                        text = para,
                        fontFamily = NewsreaderFontFamily,
                        fontSize = bodySizes[sizeLevel],
                        lineHeight = lineHeights[sizeLevel],
                        color = c.text,
                    )
                }

                if (chapter.keyIdeas.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Eyebrow("KEY IDEAS")
                    chapter.keyIdeas.forEach { idea ->
                        Text("• $idea", style = MaterialTheme.typography.bodyMedium, color = c.sub)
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
                            saveBp(saved.copy(readChapters = nextRead, chapterId = chapter.id))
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
                Eyebrow("YOUR BOOK NOTES")
                LifeosTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = "Margin notes",
                    placeholder = "Capture key takeaways to turn into goals or habits…",
                    singleLine = false,
                    minLines = 3,
                    testTag = "reader_notes_input",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "Save notes",
                        onClick = {
                            saveBp(saved.copy(notes = noteDraft))
                            vm.showMessage("Book notes saved.")
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "reader_notes_save",
                    )
                    SecondaryBtn(
                        label = "→ Add Task",
                        enabled = noteDraft.trim().isNotEmpty(),
                        onClick = {
                            scope.launch {
                                val title = noteDraft.trim().lines().firstOrNull { it.isNotBlank() }?.take(110) ?: "${book.title} takeaway"
                                vm.addTask(title = title, dueAt = com.example.lifeos.domain.todayDateKey())
                                vm.showMessage("Turned note into Planner task.")
                            }
                        },
                        testTag = "reader_notes_to_task",
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
