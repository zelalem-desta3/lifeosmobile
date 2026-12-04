package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.remote.ExternalIntegrationsClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.device.HealthConnectAvailability
import com.example.lifeos.device.HealthIntegrationClient
import com.example.lifeos.domain.BookProgress
import com.example.lifeos.domain.integrations.ConnectedAccountRecord
import com.example.lifeos.domain.integrations.IntegrationProvider
import com.example.lifeos.domain.library.CuratedLibraryCatalog
import com.example.lifeos.domain.library.Sm2Flashcard
import com.example.lifeos.domain.library.SpacedRepetitionEngine
import com.example.lifeos.domain.meetings.MeetingIntelligenceEngine
import com.example.lifeos.ui.screens.LibraryListScreen
import com.example.lifeos.ui.screens.MeetingIntelligenceScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarLibraryHealthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: LifeosDatabase
    private lateinit var repo: LifeosRepository
    private var server: HttpServer? = null

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        repo = LifeosRepository(app, db)
    }

    @After
    fun teardown() {
        server?.stop(0)
        repo.secureStorage.wipeAllSecrets()
        db.close()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 8000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition not met within $timeoutMillis ms")
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            runBlocking { kotlinx.coroutines.delay(25L) }
        }
    }

    @Test
    fun calendarWriteBackConfirmationGateAndTimezoneConversionWork(): Unit = runBlocking {
        val hitCount = AtomicInteger(0)
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/gcal/calendars/primary/events") { ex ->
            hitCount.incrementAndGet()
            val body = """{"id":"evt_gcal_99"}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        localServer.createContext("/graph/me/events") { ex ->
            hitCount.incrementAndGet()
            val body = """{"id":"evt_ms_77"}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        val client = ExternalIntegrationsClient(
            secureStorage = repo.secureStorage,
            googleCalendarApiBase = "http://127.0.0.1:$port/gcal",
            microsoftGraphBase = "http://127.0.0.1:$port/graph",
        )
        val gAcc = ConnectedAccountRecord(id = "g1", provider = IntegrationProvider.GOOGLE_CALENDAR, email = "me@gmail.com")
        val mAcc = ConnectedAccountRecord(id = "m1", provider = IntegrationProvider.MICROSOFT_CALENDAR, email = "me@outlook.com")
        repo.secureStorage.saveIntegrationTokens("g1", "token-google-123456")
        repo.secureStorage.saveIntegrationTokens("m1", "token-ms-123456")

        // Unconfirmed write must be rejected locally without hitting the network
        val blocked = client.createExternalCalendarEventConfirmed(
            account = gAcc,
            title = "Blocked Write",
            startMillis = 1_780_000_000_000L,
            endMillis = 1_780_003_600_000L,
            timeZoneId = "UTC",
            explicitUserConfirmation = false,
        )
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull() is SecurityException)
        assertEquals(0, hitCount.get())

        // Confirmed Google & Microsoft writes succeed
        val gCreated = client.createExternalCalendarEventConfirmed(
            account = gAcc,
            title = "Architecture Review",
            startMillis = 1_780_000_000_000L,
            endMillis = 1_780_003_600_000L,
            timeZoneId = "America/New_York",
            explicitUserConfirmation = true,
        ).getOrThrow()
        assertEquals("evt_gcal_99", gCreated.externalEventId)

        val gUpdated = client.updateExternalCalendarEventConfirmed(
            account = gAcc,
            externalEventId = "evt_gcal_99",
            title = "Architecture Review v2",
            startMillis = 1_780_000_000_000L,
            endMillis = 1_780_003_600_000L,
            timeZoneId = "UTC",
            explicitUserConfirmation = true,
        ).getOrThrow()
        assertEquals("Architecture Review v2", gUpdated.title)

        val mCreated = client.createExternalCalendarEventConfirmed(
            account = mAcc,
            title = "Exec Sync",
            startMillis = 1_780_000_000_000L,
            endMillis = 1_780_003_600_000L,
            timeZoneId = "Africa/Addis_Ababa",
            explicitUserConfirmation = true,
        ).getOrThrow()
        assertEquals("evt_ms_77", mCreated.externalEventId)
        assertEquals(3, hitCount.get())

        // Timezone formatting & extraction
        val utcFmt = MeetingIntelligenceEngine.formatInstantInZone(1_700_000_000_000L, "UTC")
        val tokyoFmt = MeetingIntelligenceEngine.formatInstantInZone(1_700_000_000_000L, "Asia/Tokyo")
        assertTrue(utcFmt.contains("(UTC)"))
        assertTrue(tokyoFmt.contains("(Tokyo)"))
        assertTrue(utcFmt != tokyoFmt)
    }

    @Test
    fun meetingIntelligenceUiExtractsActionsConsentAndConvertsToTask() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                MeetingIntelligenceScreen(vm = vm, onBack = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("meeting_title_input").performScrollTo().performTextReplacement("Q4 Roadmap Review")
        composeRule.onNodeWithTag("meeting_agenda_input").performScrollTo().performTextReplacement("Milestones, Cloud Sync")
        composeRule.onNodeWithTag("meeting_create_btn").performScrollTo().performClick()
        waitUntilIdle { vm.meetings.value.any { it.title == "Q4 Roadmap Review" } }

        // Consent switch must gate live mic button
        composeRule.onNodeWithTag("meeting_mic_btn").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("meeting_consent_switch").performScrollTo().performClick()
        waitUntilIdle { vm.meetings.value.first().transcriptConsentGranted }
        composeRule.onNodeWithTag("meeting_mic_btn").performScrollTo().assertIsEnabled()

        // Extract actions & decisions and convert action to Planner task
        composeRule.onNodeWithTag("meeting_notes_input").performScrollTo().performTextReplacement(
            "DECISION: Adopt Kotlin 2.0 toolchain\nACTION: Finalize Sync Matrix tests by 2026-12-10",
        )
        composeRule.onNodeWithTag("meeting_extract_btn").performScrollTo().performClick()
        waitUntilIdle { vm.meetings.value.first().actionItems.isNotEmpty() && vm.meetings.value.first().decisions.isNotEmpty() }

        val action = vm.meetings.value.first().actionItems.first()
        assertEquals("2026-12-10", action.dueDate)
        composeRule.onNodeWithTag("meeting_convert_action_${action.id}").performScrollTo().performClick()
        waitUntilIdle {
            runBlocking { vm.store.list<com.example.lifeos.domain.TaskItem>("tasks") }
                .any { it.title.contains("Finalize Sync Matrix tests") }
        }
    }

    @Test
    fun libraryTwentyTwoCategoriesAndSm2SpacedRepetitionWork() {
        assertEquals(22, CuratedLibraryCatalog.categories.size)
        assertTrue(CuratedLibraryCatalog.curatedClassics.all { it.ratingSource == "LIFEOS Curated Index" && it.rating != null })

        val today = LocalDate.of(2026, 12, 4)
        var card = Sm2Flashcard(
            id = "c1",
            bookId = "b1",
            bookTitle = "Atomic Habits",
            front = "Four Laws of Behavior Change",
            back = "Cue, Craving, Response, Reward",
            nextReviewDateKey = today.toString(),
        )
        // Rep 1 with Good (4) -> 1 day
        card = SpacedRepetitionEngine.reviewCard(card, quality = 4, today = today)
        assertEquals(1, card.repetitions)
        assertEquals(1, card.intervalDays)
        assertEquals("2026-12-05", card.nextReviewDateKey)

        // Rep 2 with Good (4) -> 6 days
        card = SpacedRepetitionEngine.reviewCard(card, quality = 4, today = today.plusDays(1))
        assertEquals(2, card.repetitions)
        assertEquals(6, card.intervalDays)

        // Rep 3 with Good (4) -> round(6 * EF)
        val expectedThird = (6 * card.easeFactor).roundToInt()
        card = SpacedRepetitionEngine.reviewCard(card, quality = 4, today = today.plusDays(7))
        assertEquals(3, card.repetitions)
        assertEquals(expectedThird, card.intervalDays)

        // Lapsed with Again (1) -> resets reps to 0, interval to 1
        card = SpacedRepetitionEngine.reviewCard(card, quality = 1, today = today.plusDays(20))
        assertEquals(0, card.repetitions)
        assertEquals(1, card.intervalDays)

        // Verify ViewModel + UI SM-2 deck generation and review
        val vm = LifeosViewModel(app)
        runBlocking {
            val book = CuratedLibraryCatalog.curatedClassics.first()
            val generated = vm.generateSm2CardsForBook(book, BookProgress(id = book.id))
            assertTrue(generated > 0)
            // Generating again does not duplicate
            assertEquals(0, vm.generateSm2CardsForBook(book, BookProgress(id = book.id)))
        }
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                LibraryListScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lib_status_sm-2_review").performScrollTo().performClick()
        composeRule.onNodeWithTag("sm2_reveal_btn").performScrollTo().performClick()
        val firstId = vm.sm2Flashcards.value.first().id
        composeRule.onNodeWithTag("sm2_grade_good").performScrollTo().performClick()
        waitUntilIdle { vm.sm2Flashcards.value.first { it.id == firstId }.totalReviews == 1 }
    }

    @Test
    fun healthIntegrationRespectsUnavailableFallbackAndPrivacyOptIn(): Unit = runBlocking {
        val client = HealthIntegrationClient(app)
        val status = client.inspectStatus(privacyAiOptIn = false)
        assertEquals(HealthConnectAvailability.UNAVAILABLE_ON_DEVICE, status.availability)
        assertFalse(status.availableOnDevice)
        assertFalse(status.permissionGranted)
        assertFalse(status.privacyAiOptIn)

        val vm = LifeosViewModel(app)
        assertFalse(vm.healthConnectStatus.value.privacyAiOptIn)
        vm.logLocalHealthCheckin(sleepHours = 7.5, activityMinutes = 45, exerciseNote = "Zone 2 Run")
        waitUntilIdle {
            runBlocking { vm.store.list<com.example.lifeos.domain.FeatureRecord>("wellbeing_checkins") }
                .any { it.fields["source"] == "health_checkin" }
        }
        val entry = vm.store.list<com.example.lifeos.domain.FeatureRecord>("wellbeing_checkins")
            .first { it.fields["source"] == "health_checkin" }
        assertEquals("7.5", entry.fields["sleep"])
        assertEquals("45", entry.fields["activityMinutes"])

        vm.setHealthAiOptIn(true)
        assertTrue(vm.healthConnectStatus.value.privacyAiOptIn)
    }

    @Test
    fun globalSearchIndexesUniversalHubsAndExcludesConfidentialDocs() {
        val publicDoc = com.example.lifeos.domain.docs.DocumentRecord(
            id = "doc_pub",
            title = "Public Architecture Brief",
            format = com.example.lifeos.domain.docs.DocumentFormat.MARKDOWN,
            content = "Kotlin Multiplatform architecture roadmap",
            isConfidential = false,
        )
        val secretDoc = com.example.lifeos.domain.docs.DocumentRecord(
            id = "doc_sec",
            title = "Private Credential Audit",
            format = com.example.lifeos.domain.docs.DocumentFormat.TEXT,
            content = "Top secret credential",
            isConfidential = true,
        )
        val meeting = com.example.lifeos.domain.meetings.MeetingRecord(
            id = "mtg_1",
            title = "Architecture Sync",
            dateKey = "2026-12-04",
            agendaItems = listOf("Kotlin Architecture"),
        )
        val opp = com.example.lifeos.domain.opportunities.OpportunityRecord(
            id = "opp_1",
            title = "Kotlin Research Grant",
            organization = "Open Foundation",
            fitScore = 88,
        )
        val results = com.example.lifeos.domain.SecondBrainEngine.searchAll(
            query = "",
            documents = listOf(publicDoc, secretDoc),
            meetings = listOf(meeting),
            opportunities = listOf(opp),
        )
        assertTrue(results.any { it.id == "doc_pub" && it.sourceType == "document" })
        assertFalse(results.any { it.id == "doc_sec" })
        assertTrue(results.any { it.id == "mtg_1" && it.sourceType == "meeting" })
        assertTrue(results.any { it.id == "opp_1" && it.sourceType == "opportunity" })
    }
}
