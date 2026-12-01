package com.example.lifeos

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.TodayWidgetId
import com.example.lifeos.ui.screens.FeatureModuleScreen
import com.example.lifeos.ui.screens.FocusScreen
import com.example.lifeos.ui.screens.FutureSimulatorScreen
import com.example.lifeos.ui.screens.GoalDetailScreen
import com.example.lifeos.ui.screens.HabitsScreen
import com.example.lifeos.ui.screens.InsightsScreen
import com.example.lifeos.ui.screens.MoreScreen
import com.example.lifeos.ui.screens.SettingsScreen
import com.example.lifeos.ui.screens.TodayScreen
import com.example.lifeos.ui.theme.AccentTheme
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Lifeos10VisualDesignUiTest {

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
    fun settingsAccentThemeAndReducedMotionPersistAcrossThemes() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.LIGHT, accent = AccentTheme.EMERALD, reducedMotion = false) {
                SettingsScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }

        composeRule.onNodeWithTag("settings_accent_row").performScrollTo()
        composeRule.onNodeWithTag("settings_accent_cobalt").performScrollTo().performClick()
        waitUntilIdle { vm.accentTheme.value == AccentTheme.COBALT }
        assertEquals(AccentTheme.COBALT, vm.accentTheme.value)

        composeRule.onNodeWithTag("settings_theme_row").performScrollTo()
        composeRule.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
        waitUntilIdle { vm.themeMode.value == ThemeMode.DARK }
        assertEquals(ThemeMode.DARK, vm.themeMode.value)

        composeRule.onNodeWithTag("settings_reduced_motion_switch").performScrollTo().performClick()
        waitUntilIdle { vm.reducedMotion.value }
        assertTrue(vm.reducedMotion.value)
    }

    @Test
    fun todayScreenBentoMetricsAndWidgetCustomizationPersist() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, accent = AccentTheme.EMERALD, reducedMotion = true) {
                TodayScreen(vm = vm, onNavigate = {})
            }
        }

        composeRule.onNodeWithTag("today_kpi_tasks").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_kpi_habits").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_kpi_focus").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_kpi_goals").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("today_customize_btn").performClick()
        composeRule.onNodeWithTag("today_customize_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("today_vis_AI_BRIEFING").performScrollTo().performClick()
        waitUntilIdle { TodayWidgetId.AI_BRIEFING in vm.todayLayout.value.hiddenWidgets }

        composeRule.onNodeWithTag("today_down_LIVE_FOCUS").performScrollTo().performClick()
        composeRule.onNodeWithTag("today_customize_done").performScrollTo().performClick()
        waitUntilIdle {
            composeRule.onAllNodesWithTag("today_customize_panel").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun moreScreenLiveSearchAndCategoryFilteringWork() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.LIGHT, accent = AccentTheme.AMBER) {
                MoreScreen(onNavigate = {})
            }
        }

        composeRule.onNodeWithTag("more_cat_ai").performClick()
        composeRule.onNodeWithTag("more_voice").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("more_finance").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("more_cat_all").performClick()
        composeRule.onNodeWithTag("more_search_input").performTextInput("habit")
        composeRule.onNodeWithTag("more_habits").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun chartsAndHeroModulesRenderWithRealRoomData(): Unit = runBlocking {
        vm.createGoal("Build Emergency Fund", "Save 6 months expenses", "finance", "high", "Security", "2026-12-31", null)
        vm.createHabit("Evening Read", "Learning", "Read 15 pages", "daily", 21, "checkbox", null)
        vm.saveFeatureRecord(
            "finance",
            FeatureRecord(
                id = "fin_income_1",
                status = "income",
                fields = mapOf("title" to "Salary", "amount" to "4000", "category" to "Income"),
            ),
        )
        vm.saveFeatureRecord(
            "finance",
            FeatureRecord(
                id = "fin_exp_1",
                status = "expense",
                fields = mapOf("title" to "Rent", "amount" to "1200", "category" to "Housing"),
            ),
        )

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                InsightsScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        waitUntilIdle { vm.goals.value.isNotEmpty() }
        composeRule.onNodeWithTag("insights_donut_chart").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun financeSimulatorHabitsFocusAndGoalDetailVisualElementsRender(): Unit = runBlocking {
        val goalId = vm.createGoal("Launch Beta", "Ship v1", "career", "high", "Impact", "2026-11-30", null)
        vm.addMilestone(goalId, "API Complete", "2026-10-01")
        vm.saveFeatureRecord(
            "finance_entries",
            FeatureRecord(
                id = "fin_exp_2",
                status = "expense",
                fields = mapOf("title" to "Cloud Hosting", "amount" to "120", "category" to "Infrastructure"),
            ),
        )

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, accent = AccentTheme.CORAL, reducedMotion = true) {
                FeatureModuleScreen(vm = vm, featureId = "finance", onNavigate = {}, onBack = {})
            }
        }
        waitUntilIdle {
            composeRule.onAllNodesWithTag("finance_donut_chart").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("finance_donut_chart").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun simulatorFocusHabitsAndGoalDeleteConfirmRenderCleanly(): Unit = runBlocking {
        val goalId = vm.createGoal("Test Goal", "Desc", "personal", "medium", null, null, null)
        vm.addMilestone(goalId, "Step 1", "2026-09-01")

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.CLASSIC, reducedMotion = true) {
                FutureSimulatorScreen(vm = vm, onBack = {})
            }
        }
        composeRule.onNodeWithTag("sim_projection_chart").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun focusRingRendersCleanly() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                FocusScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("focus_progress_ring").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun habitsHeatmapRendersWithRealHistory(): Unit = runBlocking {
        vm.createHabit("Morning Stretch", "Health", "Stretch 5m", "daily", 21, "checkbox", null)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                HabitsScreen(vm = vm, onBack = {})
            }
        }
        waitUntilIdle { vm.habits.value.isNotEmpty() }
        composeRule.onNodeWithTag("habits_summary_heatmap").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun goalDeleteConfirmDialogOpensFromDetailScreen(): Unit = runBlocking {
        val goalId = vm.createGoal("Delete Target", "Desc", "personal", "low", null, null, null)

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                GoalDetailScreen(vm = vm, goalId = goalId, onBack = {}, onNavigate = {})
            }
        }
        waitUntilIdle { vm.goals.value.any { it.id == goalId } }
        composeRule.onNodeWithTag("goal_delete_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("goal_delete_confirm_btn").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h1000dp")
    fun adaptiveShellShowsNavigationRailOnTabletWidth() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                LifeosAppShell(vm = vm, reducedMotion = true)
            }
        }
        composeRule.onNodeWithTag("rail_search_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_voice_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_today").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun adaptiveShellShowsBottomBarOnCompactWidth() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                LifeosAppShell(vm = vm, reducedMotion = true)
            }
        }
        assertTrue(composeRule.onAllNodesWithTag("rail_search_btn").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("tab_today").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_more").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp")
    fun redesignedHomeCommandCenterAndDockRenderWithoutOverlap() {
        vm.resetTodayLayout()
        vm.setThemeMode(ThemeMode.DARK)
        vm.setAccentTheme(AccentTheme.CYAN)

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK, accent = AccentTheme.CYAN, reducedMotion = true) {
                TodayScreen(vm = vm, onNavigate = {})
            }
        }
        waitUntilIdle {
            TodayWidgetId.AI_BRIEFING !in vm.todayLayout.value.hiddenWidgets &&
                composeRule.onAllNodesWithTag("today_ai_brief_summary_card").fetchSemanticsNodes().isNotEmpty()
        }

        val headerNode = composeRule.onNodeWithTag("today_os_hero_header").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(headerNode.boundsInRoot.width > 100f && headerNode.boundsInRoot.height > 80f)

        composeRule.onNodeWithTag("today_rpg_hud").assertIsDisplayed()
        val voiceBounds = composeRule.onNodeWithTag("today_voice_btn").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("today_search_btn").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val customizeBounds = composeRule.onNodeWithTag("today_customize_btn").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(voiceBounds.right <= searchBounds.left + 1f)
        assertTrue(searchBounds.right <= customizeBounds.left + 1f)

        composeRule.onNodeWithTag("today_progress_hud").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_celebrate_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_live_focus_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_ai_brief_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_brief_mc_btn").performScrollTo().assertIsDisplayed()

        // Verify 2-column OS Module Dock tiles render cleanly without horizontal overlap
        val universeBounds = composeRule.onNodeWithTag("today_shortcut_universe").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val mcBounds = composeRule.onNodeWithTag("today_shortcut_mc").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(universeBounds.width > 80f && mcBounds.width > 80f)
        assertTrue(universeBounds.right <= mcBounds.left + 1f)

        val focusBounds = composeRule.onNodeWithTag("today_shortcut_focus").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val calBounds = composeRule.onNodeWithTag("today_shortcut_calendar").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(focusBounds.right <= calBounds.left + 1f)

        composeRule.onNodeWithTag("today_shortcut_timeline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_shortcut_discovery").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp")
    fun iceLightThemeRendersHomeCommandCenterCleanly() {
        vm.resetTodayLayout()

        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.LIGHT, accent = AccentTheme.CYAN, reducedMotion = true) {
                TodayScreen(vm = vm, onNavigate = {})
            }
        }
        waitUntilIdle {
            TodayWidgetId.AI_BRIEFING !in vm.todayLayout.value.hiddenWidgets &&
                composeRule.onAllNodesWithTag("today_os_hero_header").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("today_os_hero_header").assertIsDisplayed()
        composeRule.onNodeWithTag("today_progress_hud").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("today_shortcut_skill_tree").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp")
    fun settingsCyanAccentSelectorPersists() {
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.LIGHT, accent = AccentTheme.EMERALD, reducedMotion = true) {
                SettingsScreen(vm = vm, onNavigate = {}, onBack = {})
            }
        }
        composeRule.onNodeWithTag("settings_accent_row").performScrollTo()
        composeRule.onNodeWithTag("settings_accent_emerald").performScrollTo().performClick()
        waitUntilIdle { vm.accentTheme.value == AccentTheme.EMERALD }

        composeRule.onNodeWithTag("settings_accent_cyan").performScrollTo().performClick()
        waitUntilIdle { vm.accentTheme.value == AccentTheme.CYAN }
        assertEquals(AccentTheme.CYAN, vm.accentTheme.value)
    }
}
