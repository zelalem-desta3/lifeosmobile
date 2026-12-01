package com.example.lifeos

import android.app.Application
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.VaultIndexItem
import com.example.lifeos.domain.VaultSecret
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.screens.CareerLearningScreen
import com.example.lifeos.ui.screens.GoalDetailScreen
import com.example.lifeos.ui.screens.LocalCalendarScreen
import com.example.lifeos.ui.screens.VaultScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Lifeos10FinalUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var vm: LifeosViewModel

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        vm = LifeosViewModel(app)
    }

    @After
    fun teardown() {
        vm.secureStorage.wipeAllSecrets()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 5000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition not met within $timeoutMillis ms")
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            Thread.sleep(20L)
        }
    }

    @Test
    fun careerLearningSupportsObjectiveEditSkillPracticeRoadmapTasksAndJobAdvance(): Unit = runBlocking {
        vm.saveCareerObjective(CareerObjective(id = "co_ui_1", title = "Senior Engineer", targetRole = "Staff", requiredSkills = listOf("Kotlin")))
        vm.saveSkillItem(SkillItem(id = "sk_ui_1", name = "Kotlin", currentLevel = 3, targetLevel = 5, practiceHoursLogged = 4.0))
        vm.saveLearningRoadmap(LearningRoadmap(id = "rm_ui_1", title = "Compose Architecture", phases = listOf("Basics", "State"), estimatedTotalHours = 20, completedHours = 2))
        vm.saveJobApplication(JobApplication(id = "job_ui_1", company = "Acme Labs", role = "Android Lead", stage = "Applied"))

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                CareerLearningScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        waitUntilIdle {
            vm.careerObjectives.value.any { it.id == "co_ui_1" } &&
                vm.jobApplications.value.any { it.id == "job_ui_1" }
        }

        // Tab 0: Edit existing objective
        composeRule.onNodeWithTag("career_edit_obj_co_ui_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("career_dialog_f1").performTextReplacement("Principal Engineer")
        composeRule.onNodeWithTag("career_dialog_save").performClick()
        waitUntilIdle { vm.careerObjectives.value.any { it.id == "co_ui_1" && it.title == "Principal Engineer" } }

        // Tab 1: Practice +1h, Level +1, Roadmap +2h, + Study Task
        composeRule.onNodeWithTag("career_tab_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("career_skill_practice_sk_ui_1").performScrollTo().performClick()
        waitUntilIdle { vm.skillsInventory.value.first { it.id == "sk_ui_1" }.practiceHoursLogged == 5.0 }

        composeRule.onNodeWithTag("career_skill_levelup_sk_ui_1").performScrollTo().performClick()
        waitUntilIdle { vm.skillsInventory.value.first { it.id == "sk_ui_1" }.currentLevel == 4 }

        composeRule.onNodeWithTag("career_rm_progress_rm_ui_1").performScrollTo().performClick()
        waitUntilIdle { vm.learningRoadmaps.value.first { it.id == "rm_ui_1" }.completedHours == 4 }

        composeRule.onNodeWithTag("career_rm_task_rm_ui_1").performScrollTo().performClick()
        waitUntilIdle {
            runBlocking { vm.store.list<TaskItem>("tasks").any { it.title == "Study: Compose Architecture" } }
        }

        // Tab 3: Scroll back into tab bar vertical viewport, select Tab 3, and advance job stage Applied -> Interview
        composeRule.onNodeWithTag("career_autolink_btn").performScrollTo()
        composeRule.onNodeWithTag("career_tab_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("career_add_job_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("career_job_stage_job_ui_1").performScrollTo().performClick()
        waitUntilIdle { vm.jobApplications.value.first { it.id == "job_ui_1" }.stage == "Interview" }
    }

    @Test
    fun localCalendarQuickAddRescheduleAndHabitCheckinWork(): Unit = runBlocking {
        val today = todayDateKey()
        val tomorrow = LocalDate.parse(today).plusDays(1).toString()
        val habitId = vm.createHabit("Morning Walk", "Health", "10 min walk", "daily", 21, "checkbox", null)

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                LocalCalendarScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        waitUntilIdle { vm.habits.value.any { it.id == habitId } }

        // Quick schedule task for today
        composeRule.onNodeWithTag("cal_quick_task_input").performScrollTo().performTextInput("Calendar Sprint")
        composeRule.onNodeWithTag("cal_quick_task_add_btn").performScrollTo().performClick()
        waitUntilIdle { vm.tasks.value.any { it.title == "Calendar Sprint" && it.dueAt == today } }
        val taskId = vm.tasks.value.first { it.title == "Calendar Sprint" }.id

        // Move +1d
        composeRule.onNodeWithTag("cal_reschedule_$taskId").performScrollTo().performClick()
        waitUntilIdle { vm.tasks.value.first { it.id == taskId }.dueAt == tomorrow }

        // Check in today's habit directly from Calendar
        composeRule.onNodeWithTag("cal_habit_toggle_$habitId").performScrollTo().performClick()
        waitUntilIdle { vm.habitLogs.value.any { it.habitId == habitId && it.dateKey == today } }
    }

    @Test
    fun goalDetailCreateAndEditMilestoneWithDate(): Unit = runBlocking {
        val gId = vm.createGoal("Publish Monograph", "Write 5 chapters", "career", "high", "Mastery", "2026-12-31", null)

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                GoalDetailScreen(vm = vm, goalId = gId, onBack = {}, onNavigate = {})
            }
        }
        waitUntilIdle { vm.goals.value.any { it.id == gId } }

        composeRule.onNodeWithTag("goal_add_milestone_input").performScrollTo().performTextInput("Draft Outline")
        composeRule.onNodeWithTag("goal_add_milestone_date").performScrollTo().performTextInput("2026-08-01")
        composeRule.onNodeWithTag("goal_add_milestone_btn").performScrollTo().performClick()
        waitUntilIdle { vm.milestones.value.any { it.goalId == gId && it.title == "Draft Outline" } }
        val msId = vm.milestones.value.first { it.goalId == gId }.id

        composeRule.onNodeWithTag("goal_edit_milestone_$msId").performScrollTo().performClick()
        composeRule.onNodeWithTag("milestone_edit_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("milestone_edit_title").performTextReplacement("Complete Chapter 1")
        composeRule.onNodeWithTag("milestone_edit_date").performTextReplacement("2026-08-15")
        composeRule.onNodeWithTag("milestone_edit_save").performClick()

        waitUntilIdle {
            vm.milestones.value.any { it.id == msId && it.title == "Complete Chapter 1" && it.targetDate == "2026-08-15" }
        }
    }

    @Test
    fun vaultRevealEditAndCopySecretWork(): Unit = runBlocking {
        vm.createVaultItem("Prod Deploy Key", "API Key", VaultSecret("Deploy", "ops", "secret-val-123", "initial"))
        val itemId = vm.store.list<VaultIndexItem>("vault").first().id
        lateinit var capturedClipboard: ClipboardManager

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                capturedClipboard = LocalClipboardManager.current
                VaultScreen(vm = vm, onBack = {})
            }
        }
        waitUntilIdle { vm.vaultIndex.value.any { it.id == itemId } }

        composeRule.onNodeWithTag("vault_security_status").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_reveal_$itemId").performScrollTo().performClick()
        composeRule.onNodeWithText("secret-val-123").performScrollTo().assertIsDisplayed()

        // Edit entry -> updates version & secret
        composeRule.onNodeWithTag("vault_edit_$itemId").performScrollTo().performClick()
        composeRule.onNodeWithTag("vault_title_input").performScrollTo().performTextReplacement("Prod Key Rotated")
        composeRule.onNodeWithTag("vault_secret_input").performScrollTo().performTextReplacement("secret-val-456")
        composeRule.onNodeWithTag("vault_save_btn").performScrollTo().performClick()

        waitUntilIdle {
            vm.vaultIndex.value.any { it.id == itemId && it.title == "Prod Key Rotated" && it.version == 2 }
        }

        // Copy rotated secret to clipboard
        composeRule.onNodeWithTag("vault_copy_$itemId").performScrollTo().performClick()
        waitUntilIdle {
            capturedClipboard.getText()?.text == "secret-val-456"
        }
        assertEquals("secret-val-456", capturedClipboard.getText()?.text)
    }
}
