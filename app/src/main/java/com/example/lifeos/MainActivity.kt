package com.example.lifeos

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.lifeos.notifications.ReminderReceiver
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.components.AppLockGate
import com.example.lifeos.ui.components.CelebrationOverlay
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.screens.AccountScreen
import com.example.lifeos.ui.screens.AchievementsScreen
import com.example.lifeos.ui.screens.AiMissionControlScreen
import com.example.lifeos.ui.screens.AgentOrchestratorScreen
import com.example.lifeos.ui.screens.AutomationStudioScreen
import com.example.lifeos.ui.screens.BookReaderScreen
import com.example.lifeos.ui.screens.CareerLearningScreen
import com.example.lifeos.ui.screens.CoachScreen
import com.example.lifeos.ui.screens.CommandCenterScreen
import com.example.lifeos.ui.screens.DecisionLabScreen
import com.example.lifeos.ui.screens.DevOpsCenterScreen
import com.example.lifeos.ui.screens.DeviceIntegrationsScreen
import com.example.lifeos.ui.screens.DigitalTwinScreen
import com.example.lifeos.ui.screens.DiscoveryEngineScreen
import com.example.lifeos.ui.screens.DocumentStudioScreen
import com.example.lifeos.ui.screens.ExperimentsLabScreen
import com.example.lifeos.ui.screens.FeatureModuleScreen
import com.example.lifeos.ui.screens.FocusScreen
import com.example.lifeos.ui.screens.FutureSimulatorScreen
import com.example.lifeos.ui.screens.GoalDetailScreen
import com.example.lifeos.ui.screens.GoalFormScreen
import com.example.lifeos.ui.screens.GoalsScreen
import com.example.lifeos.ui.screens.HabitsScreen
import com.example.lifeos.ui.screens.InsightsScreen
import com.example.lifeos.ui.screens.IntegrationsCenterScreen
import com.example.lifeos.ui.screens.KnowledgeGraphScreen
import com.example.lifeos.ui.screens.LibraryListScreen
import com.example.lifeos.ui.screens.LifeTimelineScreen
import com.example.lifeos.ui.screens.LocalCalendarScreen
import com.example.lifeos.ui.screens.MeetingIntelligenceScreen
import com.example.lifeos.ui.screens.MoreScreen
import com.example.lifeos.ui.screens.NotificationCenterScreen
import com.example.lifeos.ui.screens.OpportunityHubScreen
import com.example.lifeos.ui.screens.PersonalUniverseScreen
import com.example.lifeos.ui.screens.PlannerScreen
import com.example.lifeos.ui.screens.PredictiveScreen
import com.example.lifeos.ui.screens.QuestionnaireWizardScreen
import com.example.lifeos.ui.screens.QuestionnairesListScreen
import com.example.lifeos.ui.screens.ResearchRadarScreen
import com.example.lifeos.ui.screens.SecondBrainSearchScreen
import com.example.lifeos.ui.screens.ServerEndpointScreen
import com.example.lifeos.ui.screens.SettingsScreen
import com.example.lifeos.ui.screens.SkillTreeScreen
import com.example.lifeos.ui.screens.SystemHealthScreen
import com.example.lifeos.ui.screens.TodayScreen
import com.example.lifeos.ui.screens.VaultScreen
import com.example.lifeos.ui.screens.VoiceAssistantScreen
import com.example.lifeos.ui.screens.WisdomScreen
import com.example.lifeos.ui.screens.WorkspaceDetailScreen
import com.example.lifeos.ui.screens.WorkspacesListScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private data class TopTabItem(
    val route: Route,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

class MainActivity : FragmentActivity() {
    private val vm: LifeosViewModel by viewModels()
    private val pendingNavTarget = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(this)
        FocusTimerManager.syncFromDisk(this)
        handleIncomingIntent(intent)

        setContent {
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val accentTheme by vm.accentTheme.collectAsStateWithLifecycle()
            val reducedMotion by vm.reducedMotion.collectAsStateWithLifecycle()
            val isLocked by vm.isLocked.collectAsStateWithLifecycle()
            val navTarget by pendingNavTarget.collectAsStateWithLifecycle()

            LifeosTheme(
                mode = themeMode,
                accent = accentTheme,
                reducedMotion = reducedMotion,
            ) {
                AppLockGate(
                    locked = isLocked,
                    activity = this,
                    onUnlocked = { vm.unlockApp() },
                ) {
                    LifeosAppShell(
                        vm = vm,
                        reducedMotion = reducedMotion,
                        pendingNavTarget = navTarget,
                        onClearNavTarget = { pendingNavTarget.value = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        vm.onAppBackground()
    }

    override fun onStart() {
        super.onStart()
        vm.onAppForeground()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val navTarget = intent?.getStringExtra(ReminderReceiver.EXTRA_NAV_TARGET)
        when (navTarget) {
            "night_celebration" -> vm.triggerCelebration(
                title = "Evening Celebration & Debrief",
                subtitle = "Log today's wins, gratitude, and tomorrow's top priority on the Today tab.",
            )
            "morning_brief" -> vm.showMessage("Good morning! Review your Today focus plan and habits.")
            "universe", "mission_control", "focus_room", "voice", "skill_tree", "today" -> {
                pendingNavTarget.value = navTarget
            }
        }

        val data = intent?.data ?: return
        if (data.scheme == "lifeos" && data.host == "oauth") {
            val code = data.getQueryParameter("code")
            val err = data.getQueryParameter("error")
            if (!err.isNullOrBlank()) {
                vm.showMessage("OAuth sign-in declined: $err")
                return
            }
            if (!code.isNullOrBlank()) {
                lifecycleScope.launch {
                    if (data.path?.contains("integration") == true) {
                        val state = data.getQueryParameter("state")
                        vm.completeIntegrationPkce(code, state)
                    } else {
                        vm.exchangeOauthCode(code)
                            .onSuccess { auth ->
                                val syncMsg = vm.lastSyncSummary.value?.message
                                vm.showMessage(
                                    if (!syncMsg.isNullOrBlank()) "Signed in via OAuth (${auth.email}). $syncMsg"
                                    else "Signed in via OAuth (${auth.email}).",
                                )
                            }
                            .onFailure { vm.showMessage(it.message ?: "OAuth sign-in failed.") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LifeosAppShell(
    vm: LifeosViewModel,
    reducedMotion: Boolean,
    pendingNavTarget: String? = null,
    onClearNavTarget: () -> Unit = {},
) {
    val c = LocalLifeosColors.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val celebrationEvent by vm.celebrationEvent.collectAsStateWithLifecycle()

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    CelebrationOverlay(
        event = celebrationEvent,
        onDismiss = { vm.dismissCelebration() },
    )

    val topTabs = remember {
        listOf(
            TopTabItem(Route.Today, "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "tab_today"),
            TopTabItem(Route.Goals, "Goals", Icons.Filled.Flag, Icons.Outlined.Flag, "tab_goals"),
            TopTabItem(Route.Planner, "Missions", Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle, "tab_planner"),
            TopTabItem(Route.Coach, "AI Core", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "tab_coach"),
            TopTabItem(Route.More, "OS Hub", Icons.Filled.Hub, Icons.Outlined.Hub, "tab_more"),
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isTopTab = currentDestination == null || topTabs.any { tab ->
        currentDestination.hasRoute(tab.route::class)
    }

    fun navigateTo(route: Route) {
        val matchingTab = topTabs.firstOrNull { it.route == route }
        if (matchingTab != null) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    LaunchedEffect(pendingNavTarget) {
        when (pendingNavTarget) {
            "universe" -> navigateTo(Route.PersonalUniverse)
            "mission_control" -> navigateTo(Route.AiMissionControl)
            "focus_room" -> navigateTo(Route.FocusTimer)
            "voice" -> navigateTo(Route.VoiceAssistant)
            "skill_tree" -> navigateTo(Route.SkillTree)
            "today" -> navigateTo(Route.Today)
        }
        if (pendingNavTarget != null) onClearNavTarget()
    }

    fun navigateByVoiceKey(key: String) {
        navigateTo(resolveVoiceRoute(key))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = c.bg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopTab && !useRail) {
                    Column(modifier = Modifier.background(c.surface)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(c.lineSubtle, c.accent.copy(alpha = 0.55f), c.lineSubtle),
                                    ),
                                ),
                        )
                        NavigationBar(
                            containerColor = c.glassSurface,
                            tonalElevation = 0.dp,
                            windowInsets = NavigationBarDefaults.windowInsets,
                        ) {
                            topTabs.forEach { tab ->
                                val selected = currentDestination?.hasRoute(tab.route::class) == true ||
                                    (currentDestination == null && tab.route == Route.Today)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = c.accent,
                                        selectedTextColor = c.accent,
                                        indicatorColor = c.accentSoft,
                                        unselectedIconColor = c.muted,
                                        unselectedTextColor = c.muted,
                                    ),
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopTab && useRail) {
                    NavigationRail(
                        containerColor = c.surface,
                        header = {
                            Column(
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(c.accentSoft, c.secondarySoft),
                                            ),
                                        )
                                        .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                                    contentAlignment = androidx.compose.ui.Alignment.Center,
                                ) {
                                    Text(
                                        text = "LX",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = c.accent,
                                    )
                                }
                                IconButton(
                                    onClick = { navigateTo(Route.SecondBrainSearch) },
                                    modifier = Modifier.size(48.dp).testTag("rail_search_btn"),
                                ) {
                                    Icon(Icons.Outlined.Search, contentDescription = "Global Search", tint = c.sub)
                                }
                                IconButton(
                                    onClick = { navigateTo(Route.VoiceAssistant) },
                                    modifier = Modifier.size(48.dp).testTag("rail_voice_btn"),
                                ) {
                                    Icon(Icons.Outlined.Mic, contentDescription = "Voice Intelligence", tint = c.accent)
                                }
                            }
                        },
                    ) {
                        Spacer(Modifier.height(4.dp))
                        topTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true ||
                                (currentDestination == null && tab.route == Route.Today)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = c.accent,
                                    selectedTextColor = c.accent,
                                    indicatorColor = c.accentSoft,
                                    unselectedIconColor = c.muted,
                                    unselectedTextColor = c.muted,
                                ),
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.verticalGradient(
                                    listOf(c.lineSubtle, c.accent.copy(alpha = 0.35f), c.lineSubtle),
                                ),
                            ),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Route.Today,
                        enterTransition = { if (reducedMotion) EnterTransition.None else fadeIn(tween(180)) },
                        exitTransition = { if (reducedMotion) ExitTransition.None else fadeOut(tween(140)) },
                        popEnterTransition = { if (reducedMotion) EnterTransition.None else fadeIn(tween(180)) },
                        popExitTransition = { if (reducedMotion) ExitTransition.None else fadeOut(tween(140)) },
                    ) {
                        composable<Route.Today> { TodayScreen(vm = vm, onNavigate = ::navigateTo) }
                        composable<Route.Goals> { GoalsScreen(vm = vm, onNavigate = ::navigateTo) }
                        composable<Route.Planner> { PlannerScreen(vm = vm) }
                        composable<Route.Coach> { CoachScreen(vm = vm, onNavigate = ::navigateTo) }
                        composable<Route.More> { MoreScreen(onNavigate = ::navigateTo, vm = vm) }

                        composable<Route.NewGoal> {
                            GoalFormScreen(
                                vm = vm,
                                goalId = null,
                                onBack = { navController.popBackStack() },
                                onSaved = { newId ->
                                    navController.popBackStack()
                                    navController.navigate(Route.GoalDetail(newId))
                                },
                            )
                        }
                        composable<Route.GoalDetail> { entry ->
                            val args = entry.toRoute<Route.GoalDetail>()
                            GoalDetailScreen(
                                vm = vm,
                                goalId = args.id,
                                onNavigate = ::navigateTo,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Route.EditGoal> { entry ->
                            val args = entry.toRoute<Route.EditGoal>()
                            GoalFormScreen(
                                vm = vm,
                                goalId = args.id,
                                onBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() },
                            )
                        }

                        composable<Route.CommandCenter> {
                            CommandCenterScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.FeatureModule> { entry ->
                            val args = entry.toRoute<Route.FeatureModule>()
                            FeatureModuleScreen(vm = vm, featureId = args.featureId, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.FocusTimer> {
                            FocusScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.FutureSimulator> {
                            FutureSimulatorScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Vault> {
                            VaultScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Habits> {
                            HabitsScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Insights> {
                            InsightsScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Settings> {
                            SettingsScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.NotificationCenter> {
                            NotificationCenterScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.SecondBrainSearch> {
                            SecondBrainSearchScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }

                        composable<Route.QuestionnairesList> {
                            QuestionnairesListScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.QuestionnaireWizard> { entry ->
                            val args = entry.toRoute<Route.QuestionnaireWizard>()
                            QuestionnaireWizardScreen(
                                vm = vm,
                                familyId = args.familyId,
                                goalId = args.goalId,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Route.LibraryList> {
                            LibraryListScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.BookReader> { entry ->
                            val args = entry.toRoute<Route.BookReader>()
                            BookReaderScreen(vm = vm, bookId = args.id, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Wisdom> {
                            WisdomScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.WorkspacesList> {
                            WorkspacesListScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.WorkspaceDetail> { entry ->
                            val args = entry.toRoute<Route.WorkspaceDetail>()
                            WorkspaceDetailScreen(vm = vm, slug = args.slug, onBack = { navController.popBackStack() })
                        }

                        composable<Route.Decisions> {
                            DecisionLabScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Calendar> {
                            LocalCalendarScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }

                        // LIFEOS 9.0 Routes
                        composable<Route.VoiceAssistant> {
                            VoiceAssistantScreen(vm = vm, onNavigateKey = ::navigateByVoiceKey, onBack = { navController.popBackStack() })
                        }
                        composable<Route.AgentOrchestrator> {
                            AgentOrchestratorScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Predictions> {
                            PredictiveScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.KnowledgeGraph> {
                            KnowledgeGraphScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.AutomationStudio> {
                            AutomationStudioScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.DigitalTwin> {
                            DigitalTwinScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.CareerLearning> {
                            CareerLearningScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.DeviceIntegrations> {
                            DeviceIntegrationsScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.IntegrationsCenter> {
                            IntegrationsCenterScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.Achievements> {
                            AchievementsScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.SystemHealth> {
                            SystemHealthScreen(vm = vm, onBack = { navController.popBackStack() })
                        }

                        // LIFEOS X Experience & Engagement Routes
                        composable<Route.PersonalUniverse> {
                            PersonalUniverseScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.AiMissionControl> {
                            AiMissionControlScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.SkillTree> {
                            SkillTreeScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.DiscoveryEngine> {
                            DiscoveryEngineScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.LifeTimeline> {
                            LifeTimelineScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.ResearchRadar> {
                            ResearchRadarScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.DevOpsCenter> {
                            DevOpsCenterScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.DocumentStudio> {
                            DocumentStudioScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.OpportunityHub> {
                            OpportunityHubScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.ExperimentsLab> {
                            ExperimentsLabScreen(vm = vm, onBack = { navController.popBackStack() })
                        }
                        composable<Route.MeetingIntelligence> {
                            MeetingIntelligenceScreen(vm = vm, onBack = { navController.popBackStack() })
                        }

                        composable<Route.Account> {
                            AccountScreen(vm = vm, onNavigate = ::navigateTo, onBack = { navController.popBackStack() })
                        }
                        composable<Route.CloudGoals> {
                            ServerEndpointScreen(
                                vm = vm,
                                title = "Cloud Goals",
                                eyebrow = "SERVER PORTFOLIO",
                                endpointPath = "/goals",
                                emptyHint = "View and create goals synced to your companion server.",
                                onNavigate = ::navigateTo,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Route.CloudCoach> {
                            ServerEndpointScreen(
                                vm = vm,
                                title = "Cloud AI Coach",
                                eyebrow = "SERVER COACH HISTORY",
                                endpointPath = "/coach/history",
                                emptyHint = "Access server-hosted coaching threads stored on your LIFEOS backend.",
                                onNavigate = ::navigateTo,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Route.ServerPlanner> {
                            ServerEndpointScreen(
                                vm = vm,
                                title = "Cloud Planner",
                                eyebrow = "SERVER TASKS",
                                endpointPath = "/planner/tasks",
                                emptyHint = "Inspect and create cloud-scheduled tasks on your LIFEOS backend.",
                                onNavigate = ::navigateTo,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Route.Analytics> {
                            ServerEndpointScreen(
                                vm = vm,
                                title = "Outcome Analytics",
                                eyebrow = "SERVER ANALYTICS",
                                endpointPath = "/analytics/summary",
                                emptyHint = "Pull portfolio outcome analytics computed by your LIFEOS backend.",
                                onNavigate = ::navigateTo,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable<Route.ServerQuestionnaires> {
                            ServerEndpointScreen(
                                vm = vm,
                                title = "Server Questionnaires",
                                eyebrow = "SERVER SUBMISSIONS",
                                endpointPath = "/questionnaires/submissions",
                                emptyHint = "View questionnaire submissions synchronized with your LIFEOS backend.",
                                onNavigate = ::navigateTo,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun resolveVoiceRoute(key: String): Route = when (key) {
    "today" -> Route.Today
    "goals" -> Route.Goals
    "planner" -> Route.Planner
    "coach" -> Route.Coach
    "more" -> Route.More
    "focus" -> Route.FocusTimer
    "habits" -> Route.Habits
    "insights" -> Route.Insights
    "command_center" -> Route.CommandCenter
    "search" -> Route.SecondBrainSearch
    "settings" -> Route.Settings
    "vault" -> Route.Vault
    "library" -> Route.LibraryList
    "wisdom" -> Route.Wisdom
    "calendar" -> Route.Calendar
    "decisions" -> Route.Decisions
    "voice" -> Route.VoiceAssistant
    "agents" -> Route.AgentOrchestrator
    "predictions" -> Route.Predictions
    "knowledge_graph" -> Route.KnowledgeGraph
    "automation", "automation_studio" -> Route.AutomationStudio
    "digital_twin" -> Route.DigitalTwin
    "career", "career_learning" -> Route.CareerLearning
    "devices", "device_integrations" -> Route.DeviceIntegrations
    "integrations_center", "integrations", "email" -> Route.IntegrationsCenter
    "achievements" -> Route.Achievements
    "system_health" -> Route.SystemHealth
    "universe", "personal_universe" -> Route.PersonalUniverse
    "mission_control", "ai_mission_control" -> Route.AiMissionControl
    "skill_tree", "mastery" -> Route.SkillTree
    "discovery", "discovery_engine" -> Route.DiscoveryEngine
    "timeline", "life_timeline" -> Route.LifeTimeline
    "research", "research_radar" -> Route.ResearchRadar
    "devops", "it_ops", "github", "api_lab" -> Route.DevOpsCenter
    "docs", "documents", "document_studio", "writing_studio" -> Route.DocumentStudio
    "opportunities", "opportunity_hub", "grants", "scholarships" -> Route.OpportunityHub
    "experiments", "experiments_lab" -> Route.ExperimentsLab
    "meeting", "meetings", "meeting_intelligence" -> Route.MeetingIntelligence
    "life_rpg", "rpg" -> Route.Achievements
    else -> Route.Today
}

