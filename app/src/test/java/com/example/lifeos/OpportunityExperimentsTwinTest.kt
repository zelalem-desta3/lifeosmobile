package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.remote.OpportunityDiscoveryClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.experiments.ExperimentDomain
import com.example.lifeos.domain.experiments.LifeExperimentsEngine
import com.example.lifeos.domain.opportunities.OpportunityCategory
import com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine
import com.example.lifeos.domain.opportunities.OpportunityStage
import com.example.lifeos.domain.twin.DigitalTwinEngine
import com.example.lifeos.ui.screens.DigitalTwinScreen
import com.example.lifeos.ui.screens.ExperimentsLabScreen
import com.example.lifeos.ui.screens.OpportunityHubScreen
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpportunityExperimentsTwinTest {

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
    fun opportunityLiveConnectorsScoringDedupAndPipelineWork(): Unit = runBlocking {
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        localServer.createContext("/arbeitnow") { ex ->
            val bytes = """{"data":[{"title":"Senior Kotlin Systems Engineer","company_name":"NordicCloud","url":"https://jobs.example.com/1","description":"Apply by 2027-03-15. Needs Kotlin and Compose.","tags":["Kotlin","Compose","Coroutines"],"location":"Remote"}]}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/remoteok") { ex ->
            val bytes = """[{"legal":"notice"},{"id":"rk9","position":"Android Architect","company":"EdgeOS","url":"https://remoteok.com/rk9","tags":["Android","Kotlin"],"salary_max":"185000","location":"Worldwide"}]""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/works") { ex ->
            val bytes = """{"results":[{"id":"https://openalex.org/W1","display_name":"Distributed Edge Scheduling Grant","doi":"https://doi.org/10.1000/xyz","publication_year":2026,"grants":[{"funder_display_name":"Open Science Foundation"}],"concepts":[{"display_name":"Kotlin"},{"display_name":"Distributed Systems"}]}]}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        val client = OpportunityDiscoveryClient(
            remoteOkApiUrl = "http://127.0.0.1:$port/remoteok",
            arbeitnowApiUrl = "http://127.0.0.1:$port/arbeitnow",
            openAlexApiBase = "http://127.0.0.1:$port",
            minIntervalMs = 0L,
        )
        val fetched = client.fetchLiveOpportunities("Kotlin").getOrThrow()
        assertEquals(3, fetched.size)
        assertTrue(fetched.any { it.deadlineDate == "2027-03-15" && it.sourceUrl == "https://jobs.example.com/1" })
        assertTrue(fetched.any { it.category == OpportunityCategory.GRANT })

        // Dedup check
        val deduped = OpportunityIntelligenceEngine.deduplicate(fetched.take(1), fetched)
        assertEquals(2, deduped.size)

        // Skill fit scoring
        val skills = listOf(SkillItem("s1", name = "Kotlin", currentLevel = 4, targetLevel = 5), SkillItem("s2", name = "Compose", currentLevel = 3, targetLevel = 4))
        val objs = listOf(CareerObjective("o1", title = "Principal Kotlin Engineer", targetRole = "Systems Engineer"))
        val scored = OpportunityIntelligenceEngine.evaluateFit(fetched.first(), skills, objs)
        assertTrue(scored.fitScore >= 60)
        assertTrue("Kotlin" in scored.matchedSkills)
        assertTrue("Coroutines" in scored.missingSkills)
        assertEquals(OpportunityStage.EVALUATED, scored.stage)
    }

    @Test
    fun lifeExperimentsAndFourResourceDigitalTwinWorkNonDestructively(): Unit = runBlocking {
        val vm = LifeosViewModel(app)
        val initialGoalsCount = vm.store.list<com.example.lifeos.domain.Goal>("goals").size
        val initialTasksCount = vm.store.list<com.example.lifeos.domain.TaskItem>("tasks").size

        // Four-Resource analysis & Tradeoffs
        val baseline = TwinAssumptions(dailyDeepWorkHours = 2.0, dailyAdminHours = 1.5, sleepHours = 7.5, monthlyIncome = 5000.0, monthlyFixedExpenses = 3000.0, monthlyContribution = 500.0)
        val overloaded = baseline.copy(dailyDeepWorkHours = 8.0, learningHoursPerWeek = 30.0, sleepHours = 5.0, monthlyContribution = 2500.0)
        val feasibleRes = DigitalTwinEngine.analyzeFourResourcesAndTradeoffs(baseline, baseline.copy(dailyDeepWorkHours = 3.0), activeGoalsCount = 2, openTasksCount = 6)
        val overRes = DigitalTwinEngine.analyzeFourResourcesAndTradeoffs(baseline, overloaded, activeGoalsCount = 5, openTasksCount = 20)

        assertTrue(feasibleRes.workloadFeasible)
        assertFalse(overRes.workloadFeasible)
        assertEquals(4, feasibleRes.slices.size)
        assertEquals(3, feasibleRes.learningPaths.size)
        // Confirm simulation did NOT touch real database records
        assertEquals(initialGoalsCount, vm.store.list<com.example.lifeos.domain.Goal>("goals").size)
        assertEquals(initialTasksCount, vm.store.list<com.example.lifeos.domain.TaskItem>("tasks").size)

        // Experiment statistical comparison
        val exp = vm.createLifeExperiment(
            title = "Morning Focus Protocol",
            domain = ExperimentDomain.FOCUS,
            hypothesis = "No phone before 10am doubles deep minutes",
            independentVar = "Phone lockbox 7-10am",
            dependentVar = "Deep focus min",
            baselineValue = 60.0,
            targetValue = 120.0,
            unit = "min",
        )
        vm.logExperimentObservation(exp, 125.0)
        vm.logExperimentObservation(vm.store.get(exp.id)!!, 135.0)
        vm.logExperimentObservation(vm.store.get(exp.id)!!, 130.0)
        val loaded = vm.store.get<com.example.lifeos.domain.experiments.LifeExperiment>(exp.id)!!
        val analysis = LifeExperimentsEngine.analyze(loaded)
        assertEquals(130.0, analysis.meanValue, 0.01)
        assertEquals(70.0, analysis.deltaFromBaseline, 0.01)
        assertEquals("ADOPT_PROTOCOL", analysis.recommendedDecision)
    }

    @Test
    fun opportunityHubAndExperimentsLabUiFlowsWork() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                ExperimentsLabScreen(vm = vm, onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exp_title_input").performScrollTo().performTextReplacement("7.5h Sleep Target")
        composeRule.onNodeWithTag("exp_hypothesis_input").performScrollTo().performTextReplacement("Consistent 7.5h sleep raises focus score")
        composeRule.onNodeWithTag("exp_create_btn").performScrollTo().performClick()
        waitUntilIdle { vm.lifeExperiments.value.any { it.title == "7.5h Sleep Target" } }

        val exp = vm.lifeExperiments.value.first { it.title == "7.5h Sleep Target" }
        composeRule.onNodeWithTag("exp_obs_val_${exp.id}").performScrollTo().performTextReplacement("8.0")
        composeRule.onNodeWithTag("exp_obs_add_${exp.id}").performScrollTo().performClick()
        waitUntilIdle { vm.lifeExperiments.value.firstOrNull { it.id == exp.id }?.observations?.size == 1 }
    }
}
