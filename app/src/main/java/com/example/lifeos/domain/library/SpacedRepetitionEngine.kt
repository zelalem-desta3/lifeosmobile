package com.example.lifeos.domain.library

import com.example.lifeos.domain.Book
import com.example.lifeos.domain.BookProgress
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
data class Sm2Flashcard(
    val id: String,
    val bookId: String,
    val bookTitle: String,
    val front: String,
    val back: String,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewDateKey: String,
    val lastReviewedAt: Long = 0L,
    val totalReviews: Int = 0,
)

data class ReadingAnalyticsSummary(
    val booksStarted: Int,
    val booksCompleted: Int,
    val totalHighlights: Int,
    val minutesReadToday: Int,
    val totalFlashcards: Int,
    val dueFlashcards: Int,
    val reviewedFlashcards: Int,
)

object SpacedRepetitionEngine {

    /**
     * SuperMemo-2 (SM-2) interval and ease factor update for recall quality in 0..5.
     * quality < 3 resets repetitions to 0 and interval to 1 day; quality >= 3 advances schedule.
     */
    fun reviewCard(
        card: Sm2Flashcard,
        quality: Int,
        today: LocalDate = LocalDate.now(),
        nowMillis: Long = System.currentTimeMillis(),
    ): Sm2Flashcard {
        val q = quality.coerceIn(0, 5)
        val nextReps: Int
        val nextInterval: Int
        if (q < 3) {
            nextReps = 0
            nextInterval = 1
        } else {
            nextReps = card.repetitions + 1
            nextInterval = when (nextReps) {
                1 -> 1
                2 -> 6
                else -> (card.intervalDays.coerceAtLeast(1) * card.easeFactor).roundToInt().coerceAtLeast(1)
            }
        }
        val efDelta = 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)
        val nextEf = ((max(1.3, card.easeFactor + efDelta)) * 100.0).roundToInt() / 100.0
        val nextDue = today.plusDays(nextInterval.toLong()).toString()
        return card.copy(
            easeFactor = nextEf,
            intervalDays = nextInterval,
            repetitions = nextReps,
            nextReviewDateKey = nextDue,
            lastReviewedAt = nowMillis,
            totalReviews = card.totalReviews + 1,
        )
    }

    fun buildCardsFromBook(
        book: Book,
        progress: BookProgress?,
        existingCards: List<Sm2Flashcard>,
        todayKey: String,
    ): List<Sm2Flashcard> {
        val existingFronts = existingCards.filter { it.bookId == book.id }.map { it.front.lowercase().trim() }.toSet()
        val created = mutableListOf<Sm2Flashcard>()
        book.chapters.forEach { ch ->
            ch.keyIdeas.forEachIndexed { idx, idea ->
                val front = "${book.title} — ${ch.title} (#${idx + 1})"
                if (front.lowercase().trim() !in existingFronts) {
                    created += Sm2Flashcard(
                        id = UUID.randomUUID().toString(),
                        bookId = book.id,
                        bookTitle = book.title,
                        front = front,
                        back = idea,
                        nextReviewDateKey = todayKey,
                    )
                }
            }
        }
        progress?.highlights.orEmpty().forEach { hl ->
            val front = "${book.title} Highlight: ${hl.excerpt.take(55)}"
            if (front.lowercase().trim() !in existingFronts) {
                created += Sm2Flashcard(
                    id = UUID.randomUUID().toString(),
                    bookId = book.id,
                    bookTitle = book.title,
                    front = front,
                    back = buildString {
                        append(hl.excerpt)
                        if (hl.note.isNotBlank()) append("\nNote: ${hl.note}")
                    },
                    nextReviewDateKey = todayKey,
                )
            }
        }
        return created
    }

    fun isDue(card: Sm2Flashcard, todayKey: String): Boolean = card.nextReviewDateKey <= todayKey

    fun summarizeAnalytics(
        books: List<Book>,
        progressList: List<BookProgress>,
        cards: List<Sm2Flashcard>,
        todayKey: String,
    ): ReadingAnalyticsSummary {
        val completed = books.count { b ->
            val bp = progressList.firstOrNull { it.id == b.id }
            bp?.status == "completed" || (bp != null && b.chapters.isNotEmpty() && bp.readChapters.size >= b.chapters.size)
        }
        return ReadingAnalyticsSummary(
            booksStarted = progressList.count { it.readChapters.isNotEmpty() || it.status == "reading" },
            booksCompleted = completed,
            totalHighlights = progressList.sumOf { it.highlights.size },
            minutesReadToday = progressList.filter { it.lastReadDateKey == todayKey }.sumOf { it.minutesReadToday },
            totalFlashcards = cards.size,
            dueFlashcards = cards.count { isDue(it, todayKey) },
            reviewedFlashcards = cards.sumOf { it.totalReviews },
        )
    }
}
