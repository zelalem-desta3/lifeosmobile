package com.example.lifeos.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lifeos.audio.NotificationAudioPrefs
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.data.assets.AssetRepository
import com.example.lifeos.data.db.AchievementRecordEntity
import com.example.lifeos.data.db.AgentAuditEntity
import com.example.lifeos.data.db.AuditLogEntity
import com.example.lifeos.data.db.AutoBackupSnapshot
import com.example.lifeos.data.db.AutomationExecutionEntity
import com.example.lifeos.data.db.AutomationWorkflowEntity
import com.example.lifeos.data.db.BackupValidationReport
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.DatabaseIntegrityReport
import com.example.lifeos.data.db.DigitalTwinScenarioEntity
import com.example.lifeos.data.db.KnowledgeEdgeEntity
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.data.db.SystemDiagnosticEntity
import com.example.lifeos.data.db.VoiceHistoryEntity
import com.example.lifeos.data.db.AiMemoryEntity
import com.example.lifeos.data.db.AiUsageLogEntity
import com.example.lifeos.data.db.UniversalToolExecutionEntity
import com.example.lifeos.data.remote.AiPlatformService
import com.example.lifeos.data.remote.CoachContextBuilder
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.remote.OAuthProviderInfo
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.data.security.BackupCrypto
import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.device.DeviceIntegrationService
import com.example.lifeos.domain.AchievementDashboardState
import com.example.lifeos.domain.AgentPermissionConfig
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.AutomationAction
import com.example.lifeos.domain.AutomationCondition
import com.example.lifeos.domain.AutomationTriggerEvent
import com.example.lifeos.domain.AutomationTriggerType
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.BookProgress
import com.example.lifeos.domain.CareerLearningAnalytics
import com.example.lifeos.domain.CareerObjective
import com.example.lifeos.domain.CelebrationCategory
import com.example.lifeos.domain.CelebrationEngine
import com.example.lifeos.domain.CelebrationPrefs
import com.example.lifeos.domain.CertificationItem
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.CoachMessage
import com.example.lifeos.domain.ConsolidatedAgentPlan
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.DecisionRecord
import com.example.lifeos.domain.DeviceIntegrationSnapshot
import com.example.lifeos.domain.Evidence
import com.example.lifeos.domain.FearSettingWorksheet
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.FocusPresetItem
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.Habit
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.IntelligenceEngine
import com.example.lifeos.domain.IntelligencePrivacyConfig
import com.example.lifeos.domain.IntelligenceReport
import com.example.lifeos.domain.InterviewPrepItem
import com.example.lifeos.domain.JobApplication
import com.example.lifeos.domain.KnowledgeEdgeView
import com.example.lifeos.domain.KnowledgeNode
import com.example.lifeos.domain.KnowledgeRelationType
import com.example.lifeos.domain.LearningResource
import com.example.lifeos.domain.LearningRoadmap
import com.example.lifeos.domain.LocationReminderRule
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.Outcome
import com.example.lifeos.domain.ParsedVoiceIntent
import com.example.lifeos.domain.PortfolioProject
import com.example.lifeos.domain.PredictiveReport
import com.example.lifeos.domain.QuestionnaireRun
import com.example.lifeos.domain.Reminder
import com.example.lifeos.domain.RescheduleChange
import com.example.lifeos.domain.SchedulePreferences
import com.example.lifeos.domain.SkillGapItem
import com.example.lifeos.domain.SkillItem
import com.example.lifeos.domain.SmartSchedulePlan
import com.example.lifeos.domain.SmartScheduler
import com.example.lifeos.domain.SystemHealthDashboard
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.Template
import com.example.lifeos.domain.TwinAssumptions
import com.example.lifeos.domain.TwinScenarioDomain
import com.example.lifeos.domain.TwinSimulationResult
import com.example.lifeos.domain.VaultIndexItem
import com.example.lifeos.domain.VaultSecret
import com.example.lifeos.domain.VoiceExecutionResult
import com.example.lifeos.domain.VoiceSettings
import com.example.lifeos.domain.WisdomData
import com.example.lifeos.domain.WorkspaceDef
import com.example.lifeos.domain.WorkspaceRecord
import com.example.lifeos.domain.achievement.AchievementEngine
import com.example.lifeos.domain.buildProgressCsv
import com.example.lifeos.domain.career.CareerLearningEngine
import com.example.lifeos.domain.computeDailyVictoryScore
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.detectHabitTimingStatus
import com.example.lifeos.domain.diagnostics.CrashDiagnosticsRecorder
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.knowledge.KnowledgeGraphEngine
import com.example.lifeos.domain.outcomePercent
import com.example.lifeos.domain.predictive.PredictiveEngine
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.domain.AiPlatformPrefs
import com.example.lifeos.domain.AiPlatformResponse
import com.example.lifeos.domain.AiProviderConfig
import com.example.lifeos.domain.AiProviderTestResult
import com.example.lifeos.domain.AutomationDryRunResult
import com.example.lifeos.domain.CommandCenterLayoutConfig
import com.example.lifeos.domain.CommandCenterWidgetId
import com.example.lifeos.domain.DuplicateCandidate
import com.example.lifeos.domain.PersonalPerformanceReport
import com.example.lifeos.domain.UniversalToolOutcome
import com.example.lifeos.domain.UniversalToolRequest
import com.example.lifeos.domain.TodayLayoutConfig
import com.example.lifeos.domain.TodayWidgetId
import com.example.lifeos.domain.tools.UniversalToolRegistry
import com.example.lifeos.domain.twin.DigitalTwinEngine
import com.example.lifeos.domain.usecase.AutomationEngineUseCase
import com.example.lifeos.domain.usecase.SystemDiagnosticsUseCase
import com.example.lifeos.domain.usecase.VoiceCommandUseCase
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.sync.AutoBackupWorker
import com.example.lifeos.sync.AutomationWorker
import com.example.lifeos.sync.SyncCycleSummary
import com.example.lifeos.sync.SyncEngine
import com.example.lifeos.sync.SyncWorker
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.components.CelebrationEvent
import com.example.lifeos.data.db.ExecutionOutcomeEntity
import com.example.lifeos.domain.AutonomyLevel
import com.example.lifeos.domain.AutonomyState
import com.example.lifeos.domain.DeviceIntegrationPrefs
import com.example.lifeos.domain.MemoryTier
import com.example.lifeos.domain.PerformanceTelemetry
import com.example.lifeos.domain.TwinScenarioPack
import com.example.lifeos.domain.ai.OutcomeLearningSummary
import com.example.lifeos.domain.ai.ReasoningTrace
import com.example.lifeos.domain.finance.FinanceHealthReport
import com.example.lifeos.domain.AutomationTemplateItem
import com.example.lifeos.domain.DailyMission
import com.example.lifeos.domain.DecisionArenaOutcome
import com.example.lifeos.domain.DiscoveryConnection
import com.example.lifeos.domain.EnergyRecoveryReport
import com.example.lifeos.domain.FeatureFlagsConfig
import com.example.lifeos.domain.FocusRoomConfig
import com.example.lifeos.domain.LifeRpgProfile
import com.example.lifeos.domain.LifeTimelineEvent
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.MissionClaimRecord
import com.example.lifeos.domain.PersonalUniverseSnapshot
import com.example.lifeos.domain.ResearchDiscovery
import com.example.lifeos.domain.ResearchTopic
import com.example.lifeos.domain.RollbackCheckpoint
import com.example.lifeos.domain.SkillAssessmentOutcome
import com.example.lifeos.domain.SkillNodeProgress
import com.example.lifeos.domain.SkillTreeNode
import com.example.lifeos.domain.TimelineHorizon
import com.example.lifeos.domain.WealthMissionItem
import com.example.lifeos.domain.lifex.DiscoveryAndTimelineEngine
import com.example.lifeos.domain.lifex.LifeRpgAndRecoveryEngine
import com.example.lifeos.domain.lifex.PersonalUniverseEngine
import com.example.lifeos.domain.lifex.PortableImportBundle
import com.example.lifeos.domain.lifex.WealthAndDecisionArenaEngine
import com.example.lifeos.domain.SubTaskItem
import com.example.lifeos.domain.action.ActionExecutionEngine
import com.example.lifeos.domain.action.ActionExecutionPlan
import com.example.lifeos.data.remote.CloudSessionInfo
import com.example.lifeos.data.remote.PkceOAuthSession
import com.example.lifeos.domain.integrations.ConnectedAccountRecord
import com.example.lifeos.domain.integrations.EmailDraftRecord
import com.example.lifeos.domain.integrations.EmailMessageRecord
import com.example.lifeos.domain.integrations.ExternalCalendarEvent
import com.example.lifeos.domain.integrations.IntegrationProvider
import com.example.lifeos.domain.integrations.IntegrationSyncLog
import com.example.lifeos.domain.integrations.TimeBlockRecord
import com.example.lifeos.domain.library.BookDiscoveryClient
import com.example.lifeos.domain.rankOpenTasks
import com.example.lifeos.os.LifeosMissionWidgetProvider
import com.example.lifeos.ui.theme.AccentTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.voice.AndroidVoiceEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.UUID

class LifeosViewModel(app: Application) : AndroidViewModel(app) {
    private val db = LifeosDatabase.getInstance(app)
    val repo = LifeosRepository(app, db)
    val store = repo.store
    val assets = repo.assets
    val secureStorage = repo.secureStorage
    val apiClient = repo.apiClient
    val voiceEngine = AndroidVoiceEngine(app)
    val deviceService = DeviceIntegrationService(app)
    val automationUseCase = AutomationEngineUseCase(repo)
    val toolRegistry = UniversalToolRegistry(repo)
    val aiPlatform = AiPlatformService(repo, toolRegistry)
    val voiceUseCase = VoiceCommandUseCase(repo, toolRegistry)
    val diagnosticsUseCase = SystemDiagnosticsUseCase(repo)
    private val nine = LifeosNineDelegate(app, repo, deviceService, automationUseCase, voiceUseCase, diagnosticsUseCase)
    private val ten = LifeosTenDelegate(app, repo, toolRegistry, aiPlatform, automationUseCase)
    private val xDelegate = LifeosXDelegate(repo, diagnosticsUseCase)
    val integrations = LifeosIntegrationsDelegate(repo, automationUseCase)
    val devops = LifeosDevOpsDelegate(repo)
    val docsDelegate = LifeosDocsDelegate(app, repo)
    val opportunityClient = com.example.lifeos.data.remote.OpportunityDiscoveryClient()
    val healthClient = com.example.lifeos.device.HealthIntegrationClient(app)
    private val bookDiscoveryClient = BookDiscoveryClient()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val books: List<Book> get() = assets.books
    val templates: List<Template> get() = assets.templates
    val wisdom: WisdomData get() = assets.wisdom
    val workspaces: List<WorkspaceDef> get() = assets.workspaces

    val goals: StateFlow<List<Goal>> = store.observeList<Goal>("goals").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val milestones: StateFlow<List<Milestone>> = store.observeList<Milestone>("milestones").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tasks: StateFlow<List<TaskItem>> = store.observeList<TaskItem>("tasks").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val evidence: StateFlow<List<Evidence>> = store.observeList<Evidence>("evidence").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val checkins: StateFlow<List<Checkin>> = store.observeList<Checkin>("checkins").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reminders: StateFlow<List<Reminder>> = store.observeList<Reminder>("reminders").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habits: StateFlow<List<Habit>> = store.observeList<Habit>("habits").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habitLogs: StateFlow<List<HabitLog>> = store.observeList<HabitLog>("habit_logs").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val focusSessions: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("focus_sessions").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val focusPresets: StateFlow<List<FocusPresetItem>> = store.observeList<FocusPresetItem>("focus_presets").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val wellbeingEntries: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("wellbeing_checkins").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val financeEntries: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("finance_entries").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val knowledgeNotes: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("knowledge_notes").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val dailyReflections: StateFlow<List<DailyReflection>> = store.observeList<DailyReflection>("daily_reviews").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val decisions: StateFlow<List<DecisionRecord>> = store.observeList<DecisionRecord>("decisions").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val fearWorksheets: StateFlow<List<FearSettingWorksheet>> = store.observeList<FearSettingWorksheet>("fear_worksheets").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val coachMessages: StateFlow<List<CoachMessage>> = store.observeList<CoachMessage>("coach_messages").map { it.sortedBy { m -> m.createdAt } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val aiProposals: StateFlow<List<AiProposal>> = store.observeList<AiProposal>("ai_proposals").map { it.sortedByDescending { p -> p.createdAt } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val questionnaireRuns: StateFlow<List<QuestionnaireRun>> = store.observeList<QuestionnaireRun>("questionnaires").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bookProgressList: StateFlow<List<BookProgress>> = store.observeList<BookProgress>("book_progress").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vaultIndex: StateFlow<List<VaultIndexItem>> = store.observeList<VaultIndexItem>("vault").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val auditLogs: StateFlow<List<AuditLogEntity>> = store.observeAuditLogs(60).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pendingCount: StateFlow<Int> = store.dirtyCountFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val themeMode: StateFlow<ThemeMode> = store.observeMeta("theme.mode").map { ThemeMode.fromKey(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)
    val accentTheme: StateFlow<AccentTheme> = store.observeMeta("theme.accent").map { AccentTheme.fromKey(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccentTheme.CYAN)
    val reducedMotion: StateFlow<Boolean> = store.observeMeta("ui.reduced_motion").map { it == "true" }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val todayLayout: StateFlow<TodayLayoutConfig> = store.observeMeta("today.layout").map { raw ->
        raw?.let { runCatching { json.decodeFromString<TodayLayoutConfig>(it) }.getOrNull() } ?: TodayLayoutConfig()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayLayoutConfig())

    val celebrationPrefs: StateFlow<CelebrationPrefs> = store.observeMeta("prefs.celebration").map { raw ->
        raw?.let { runCatching { json.decodeFromString<CelebrationPrefs>(it) }.getOrNull() } ?: CelebrationPrefs()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CelebrationPrefs())

    val schedulePrefs: StateFlow<SchedulePreferences> = store.observeMeta("prefs.schedule").map { raw ->
        raw?.let { runCatching { json.decodeFromString<SchedulePreferences>(it) }.getOrNull() } ?: SchedulePreferences()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SchedulePreferences())

    val intelligencePrivacy: StateFlow<IntelligencePrivacyConfig> = store.observeMeta("prefs.intelligence_privacy").map { raw ->
        raw?.let { runCatching { json.decodeFromString<IntelligencePrivacyConfig>(it) }.getOrNull() } ?: IntelligencePrivacyConfig()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), IntelligencePrivacyConfig())

    val seenCelebrationKeys: StateFlow<Set<String>> = store.observeMeta("celebration.seen_keys").map { raw ->
        raw?.split("|")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val coachCtxWellbeing: StateFlow<Boolean> = intelligencePrivacy.map { it.allowWellbeing }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val coachCtxFinance: StateFlow<Boolean> = intelligencePrivacy.map { it.allowFinance }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val coachCtxNotes: StateFlow<Boolean> = intelligencePrivacy.map { it.allowSecondBrain }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _audioPrefs = MutableStateFlow(SoundEngine.loadPrefs(app))
    val audioPrefs: StateFlow<NotificationAudioPrefs> = _audioPrefs.asStateFlow()
    private val _celebrationEvent = MutableStateFlow<CelebrationEvent?>(null)
    val celebrationEvent: StateFlow<CelebrationEvent?> = _celebrationEvent.asStateFlow()
    private val _simulatorMonthlyPrefill = MutableStateFlow<String?>(null)
    val simulatorMonthlyPrefill: StateFlow<String?> = _simulatorMonthlyPrefill.asStateFlow()
    private val _autoBackupSnapshots = MutableStateFlow(LifeosReliability.listAutoBackupSnapshots(app))
    val autoBackupSnapshots: StateFlow<List<AutoBackupSnapshot>> = _autoBackupSnapshots.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(secureStorage.isAppLockEnabled())
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()
    private val _isLocked = MutableStateFlow(secureStorage.isAppLockEnabled())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    private val _aiConsent = MutableStateFlow(secureStorage.isAiConsentAccepted())
    val aiConsent: StateFlow<Boolean> = _aiConsent.asStateFlow()
    private val _geminiModel = MutableStateFlow(secureStorage.getGeminiModel())
    val geminiModel: StateFlow<String> = _geminiModel.asStateFlow()
    private val _geminiKeyMasked = MutableStateFlow(SecureStorage.maskKey(secureStorage.getGeminiApiKey()))
    val geminiKeyMasked: StateFlow<String> = _geminiKeyMasked.asStateFlow()
    private val _hasGeminiKey = MutableStateFlow(secureStorage.getGeminiApiKey().isNotEmpty())
    val hasGeminiKey: StateFlow<Boolean> = _hasGeminiKey.asStateFlow()
    private val _serverUrl = MutableStateFlow(apiClient.currentBaseUrl())
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()
    private val _sessionEmail = MutableStateFlow(secureStorage.getSessionEmail())
    val sessionEmail: StateFlow<String> = _sessionEmail.asStateFlow()
    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()
    private val _coachSending = MutableStateFlow(false)
    val coachSending: StateFlow<Boolean> = _coachSending.asStateFlow()

    // ---- LIFEOS 9.0 StateFlows ----
    val voiceHistory: StateFlow<List<VoiceHistoryEntity>> = repo.observeVoiceHistory(60).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val knowledgeEdges: StateFlow<List<KnowledgeEdgeEntity>> = repo.observeKnowledgeEdges().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val automationWorkflows: StateFlow<List<AutomationWorkflowEntity>> = repo.observeAutomationWorkflows().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val automationExecutions: StateFlow<List<AutomationExecutionEntity>> = repo.observeAutomationExecutions(100).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val digitalTwinScenarios: StateFlow<List<DigitalTwinScenarioEntity>> = repo.observeDigitalTwinScenarios().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val agentAudits: StateFlow<List<AgentAuditEntity>> = repo.observeAgentAudits(100).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val unlockedAchievements: StateFlow<List<AchievementRecordEntity>> = repo.observeAchievements().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val systemDiagnostics: StateFlow<List<SystemDiagnosticEntity>> = repo.observeSystemDiagnostics(100).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val careerObjectives: StateFlow<List<CareerObjective>> = store.observeList<CareerObjective>("career_objectives").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val skillsInventory: StateFlow<List<SkillItem>> = store.observeList<SkillItem>("skills_inventory").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val learningRoadmaps: StateFlow<List<LearningRoadmap>> = store.observeList<LearningRoadmap>("learning_roadmaps").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val certifications: StateFlow<List<CertificationItem>> = store.observeList<CertificationItem>("certifications").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val learningResources: StateFlow<List<LearningResource>> = store.observeList<LearningResource>("learning_resources").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val portfolioProjects: StateFlow<List<PortfolioProject>> = store.observeList<PortfolioProject>("portfolio_projects").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val interviewPrepItems: StateFlow<List<InterviewPrepItem>> = store.observeList<InterviewPrepItem>("interview_prep").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val jobApplications: StateFlow<List<JobApplication>> = store.observeList<JobApplication>("job_applications").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val executionProjects: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("execution_projects").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceSettings: StateFlow<VoiceSettings> = store.observeMeta("prefs.voice").map { raw ->
        raw?.let { runCatching { json.decodeFromString<VoiceSettings>(it) }.getOrNull() } ?: VoiceSettings()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoiceSettings())

    val agentPermissions: StateFlow<AgentPermissionConfig> = store.observeMeta("prefs.agent_permissions").map { raw ->
        raw?.let { runCatching { json.decodeFromString<AgentPermissionConfig>(it) }.getOrNull() } ?: AgentPermissionConfig()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AgentPermissionConfig())

    val locationReminderRules: StateFlow<List<LocationReminderRule>> = store.observeMeta("prefs.location_rules").map { raw ->
        raw?.let { runCatching { json.decodeFromString<List<LocationReminderRule>>(it) }.getOrNull() } ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _voicePendingConfirmation = MutableStateFlow<Pair<ParsedVoiceIntent, String>?>(null)
    val voicePendingConfirmation: StateFlow<Pair<ParsedVoiceIntent, String>?> = _voicePendingConfirmation.asStateFlow()
    private val _latestAgentPlan = MutableStateFlow<ConsolidatedAgentPlan?>(null)
    val latestAgentPlan: StateFlow<ConsolidatedAgentPlan?> = _latestAgentPlan.asStateFlow()
    private val _agentRunning = MutableStateFlow(false)
    val agentRunning: StateFlow<Boolean> = _agentRunning.asStateFlow()
    private val _agentCancelRequested = MutableStateFlow(false)
    val agentMessages: StateFlow<List<com.example.lifeos.domain.AgentMessageEnvelope>> =
        store.observeList<com.example.lifeos.domain.AgentMessageEnvelope>("agent_messages")
            .map { it.sortedByDescending { m -> m.createdAt } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val latestAgentQueueState: StateFlow<com.example.lifeos.domain.AgentQueueRunState?> =
        store.observeList<com.example.lifeos.domain.AgentQueueRunState>("agent_run_states")
            .map { it.maxByOrNull { s -> s.updatedAt } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _deviceSnapshot = MutableStateFlow(deviceService.collectSnapshot(voiceEngine.ttsReady.value))
    val deviceSnapshot: StateFlow<DeviceIntegrationSnapshot> = _deviceSnapshot.asStateFlow()
    private val _healthDashboard = MutableStateFlow<SystemHealthDashboard?>(null)
    val healthDashboard: StateFlow<SystemHealthDashboard?> = _healthDashboard.asStateFlow()

    // ---- LIFEOS 10.0 StateFlows ----
    val aiMemories: StateFlow<List<AiMemoryEntity>> = repo.observeAiMemories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val aiUsageLogs: StateFlow<List<AiUsageLogEntity>> = repo.observeAiUsageLogs(100).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val universalToolExecutions: StateFlow<List<UniversalToolExecutionEntity>> = repo.observeUniversalToolExecutions(100).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val automationEmergencyDisabled: StateFlow<Boolean> = repo.observeAutomationEmergencyDisabled().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val aiPlatformPrefs: StateFlow<AiPlatformPrefs> = store.observeMeta(AiPlatformService.META_KEY).map { raw ->
        raw?.let { runCatching { json.decodeFromString<AiPlatformPrefs>(it) }.getOrNull() } ?: AiPlatformPrefs()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiPlatformPrefs())

    val commandCenterLayout: StateFlow<CommandCenterLayoutConfig> = store.observeMeta(LifeosTenDelegate.COMMAND_CENTER_LAYOUT_META).map { raw ->
        raw?.let { runCatching { json.decodeFromString<CommandCenterLayoutConfig>(it) }.getOrNull() } ?: CommandCenterLayoutConfig()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommandCenterLayoutConfig())

    val syncConflictStrategy: StateFlow<ConflictStrategy> = store.observeMeta(LifeosTenDelegate.SYNC_CONFLICT_STRATEGY_META).map { raw ->
        raw?.let { runCatching { ConflictStrategy.valueOf(it) }.getOrNull() } ?: ConflictStrategy.NEWEST_WINS
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ConflictStrategy.NEWEST_WINS)

    private val _lastAiResponseMeta = MutableStateFlow<AiPlatformResponse?>(null)
    val lastAiResponseMeta: StateFlow<AiPlatformResponse?> = _lastAiResponseMeta.asStateFlow()
    private val _offlineQueueCount = MutableStateFlow(apiClient.pendingQueueSize())
    val offlineQueueCount: StateFlow<Int> = _offlineQueueCount.asStateFlow()

    // ---- LIFEOS X StateFlows ----
    val autonomyState: StateFlow<AutonomyState> = store.observeMeta(LifeosXDelegate.AUTONOMY_STATE_META).map { raw ->
        raw?.let { runCatching { json.decodeFromString<AutonomyState>(it) }.getOrNull() } ?: AutonomyState()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutonomyState())

    val deviceIntegrationPrefs: StateFlow<DeviceIntegrationPrefs> = store.observeMeta(LifeosXDelegate.DEVICE_INTEGRATION_PREFS_META).map { raw ->
        raw?.let { runCatching { json.decodeFromString<DeviceIntegrationPrefs>(it) }.getOrNull() } ?: DeviceIntegrationPrefs()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeviceIntegrationPrefs())

    val executionOutcomes: StateFlow<List<ExecutionOutcomeEntity>> = repo.observeExecutionOutcomes(120)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val featureFlagsX: StateFlow<FeatureFlagsConfig> = store.observeMeta(LifeosXDelegate.FEATURE_FLAGS_META).map { raw ->
        raw?.let { runCatching { json.decodeFromString<FeatureFlagsConfig>(it) }.getOrNull() } ?: FeatureFlagsConfig()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FeatureFlagsConfig())

    val rollbackCheckpoints: StateFlow<List<RollbackCheckpoint>> = store.observeList<RollbackCheckpoint>("rollback_checkpoints")
        .map { it.sortedByDescending { cp -> cp.createdAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skillNodeProgress: StateFlow<List<SkillNodeProgress>> = store.observeList<SkillNodeProgress>("skill_tree_progress")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val missionClaims: StateFlow<List<MissionClaimRecord>> = store.observeList<MissionClaimRecord>("mission_claims")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusRoomConfig: StateFlow<FocusRoomConfig> = store.observeMeta(LifeosXDelegate.FOCUS_ROOM_META).map { raw ->
        raw?.let { runCatching { json.decodeFromString<FocusRoomConfig>(it) }.getOrNull() } ?: FocusRoomConfig()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FocusRoomConfig())

    val researchTopics: StateFlow<List<ResearchTopic>> = store.observeList<ResearchTopic>("research_topics")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val researchDiscoveries: StateFlow<List<ResearchDiscovery>> = store.observeList<ResearchDiscovery>("research_discoveries")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wealthMissions: StateFlow<List<WealthMissionItem>> = store.observeList<WealthMissionItem>("wealth_missions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financeBudgets: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("finance_budgets").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val financeSavings: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("finance_savings").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val financeDebts: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("finance_debts").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val financeRecurring: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("finance_recurring").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---- Ultimate Upgrade StateFlows (Connected Accounts, Email, Time Blocks, Discovery, Saved Searches) ----
    val connectedAccounts: StateFlow<List<ConnectedAccountRecord>> = store.observeList<ConnectedAccountRecord>("connected_accounts")
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val emailMessages: StateFlow<List<EmailMessageRecord>> = store.observeList<EmailMessageRecord>("email_messages")
        .map { it.sortedByDescending { m -> m.receivedAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val emailDrafts: StateFlow<List<EmailDraftRecord>> = store.observeList<EmailDraftRecord>("email_drafts")
        .map { d -> d.sortedByDescending { it.updatedAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val externalCalendarEvents: StateFlow<List<ExternalCalendarEvent>> = store.observeList<ExternalCalendarEvent>("external_calendar_events")
        .map { it.sortedBy { e -> e.startMillis } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val timeBlocks: StateFlow<List<TimeBlockRecord>> = store.observeList<TimeBlockRecord>("time_blocks")
        .map { it.sortedBy { b -> b.startHour } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val integrationSyncLogs: StateFlow<List<IntegrationSyncLog>> = store.observeList<IntegrationSyncLog>("integration_sync_logs")
        .map { it.sortedByDescending { l -> l.createdAt } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val customBooks: StateFlow<List<Book>> = store.observeList<Book>("custom_books")
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val savedSearches: StateFlow<List<FeatureRecord>> = store.observeList<FeatureRecord>("saved_searches")
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ---- DevOps & IT Operations StateFlows ----
    val devopsGithubRepos: StateFlow<List<com.example.lifeos.domain.devops.GitHubRepoRecord>> =
        store.observeList<com.example.lifeos.domain.devops.GitHubRepoRecord>("devops_github_repos")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsApiRequests: StateFlow<List<com.example.lifeos.domain.devops.ApiRequestItem>> =
        store.observeList<com.example.lifeos.domain.devops.ApiRequestItem>("devops_api_requests")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsApiEnvs: StateFlow<List<com.example.lifeos.domain.devops.ApiEnvVariable>> =
        store.observeList<com.example.lifeos.domain.devops.ApiEnvVariable>("devops_api_envs")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsVlanPlans: StateFlow<List<com.example.lifeos.domain.devops.VlanPlanRecord>> =
        store.observeList<com.example.lifeos.domain.devops.VlanPlanRecord>("devops_vlan_plans")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsNetworkAssets: StateFlow<List<com.example.lifeos.domain.devops.NetworkAssetRecord>> =
        store.observeList<com.example.lifeos.domain.devops.NetworkAssetRecord>("devops_network_assets")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsNetworkChanges: StateFlow<List<com.example.lifeos.domain.devops.NetworkChangeRecord>> =
        store.observeList<com.example.lifeos.domain.devops.NetworkChangeRecord>("devops_network_changes")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsServerHosts: StateFlow<List<com.example.lifeos.domain.devops.ServerHostRecord>> =
        store.observeList<com.example.lifeos.domain.devops.ServerHostRecord>("devops_server_hosts")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsSecOpsItems: StateFlow<List<com.example.lifeos.domain.devops.SecurityOpsItem>> =
        store.observeList<com.example.lifeos.domain.devops.SecurityOpsItem>("devops_secops_items")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val devopsDeployments: StateFlow<List<com.example.lifeos.domain.devops.DeploymentRecord>> =
        store.observeList<com.example.lifeos.domain.devops.DeploymentRecord>("devops_deployments")
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val documents: StateFlow<List<com.example.lifeos.domain.docs.DocumentRecord>> =
        store.observeList<com.example.lifeos.domain.docs.DocumentRecord>("documents")
            .map { list -> list.sortedByDescending { it.updatedAt } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val opportunities: StateFlow<List<com.example.lifeos.domain.opportunities.OpportunityRecord>> =
        store.observeList<com.example.lifeos.domain.opportunities.OpportunityRecord>("opportunities")
            .map { list -> list.sortedByDescending { it.fitScore } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val lifeExperiments: StateFlow<List<com.example.lifeos.domain.experiments.LifeExperiment>> =
        store.observeList<com.example.lifeos.domain.experiments.LifeExperiment>("life_experiments")
            .map { list -> list.sortedByDescending { it.updatedAt } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val meetings: StateFlow<List<com.example.lifeos.domain.meetings.MeetingRecord>> =
        store.observeList<com.example.lifeos.domain.meetings.MeetingRecord>("meetings")
            .map { list -> list.sortedByDescending { it.updatedAt } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sm2Flashcards: StateFlow<List<com.example.lifeos.domain.library.Sm2Flashcard>> =
        store.observeList<com.example.lifeos.domain.library.Sm2Flashcard>("sm2_flashcards")
            .map { list -> list.sortedBy { it.nextReviewDateKey } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _healthAiOptIn = MutableStateFlow(false)
    private val _healthConnectStatus = MutableStateFlow(healthClient.inspectStatus(false))
    val healthConnectStatus: StateFlow<com.example.lifeos.device.HealthConnectStatus> = _healthConnectStatus.asStateFlow()

    private val _lastReasoningTrace = MutableStateFlow<ReasoningTrace?>(null)
    val lastReasoningTrace: StateFlow<ReasoningTrace?> = _lastReasoningTrace.asStateFlow()
    private val _performanceTelemetry = MutableStateFlow<PerformanceTelemetry?>(null)
    val performanceTelemetry: StateFlow<PerformanceTelemetry?> = _performanceTelemetry.asStateFlow()
    private val _syncInProgress = MutableStateFlow(false)
    val syncInProgress: StateFlow<Boolean> = _syncInProgress.asStateFlow()
    private val _lastSyncSummary = MutableStateFlow<SyncCycleSummary?>(null)
    val lastSyncSummary: StateFlow<SyncCycleSummary?> = _lastSyncSummary.asStateFlow()
    private val syncMutex = Mutex()

    private var backgroundPausedAt: Long = 0L

    init {
        CrashDiagnosticsRecorder.install(app)
        FocusTimerManager.syncFromDisk(app)
        runCatching {
            SyncWorker.schedulePeriodic(app)
            AutoBackupWorker.scheduleDaily(app)
            AutomationWorker.schedulePeriodic(app)
        }
        ReminderScheduler.syncDailyRitualAlarms(app, _audioPrefs.value)
        viewModelScope.launch {
            repo.ensureStarterWorkflows()
            val healthOpt = store.getMeta("prefs.health_ai_opt_in") == "true"
            _healthAiOptIn.value = healthOpt
            _healthConnectStatus.value = healthClient.inspectStatus(healthOpt, deviceIntegrationPrefs.value.isEnabled("health_connect"))
        }
        if (apiClient.hasActiveSession()) {
            viewModelScope.launch { syncAndMergeNow(forceFullPull = false) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }

    fun showMessage(msg: String) { _bannerMessage.value = msg }
    fun clearMessage() { _bannerMessage.value = null }
    fun onAppBackground() { backgroundPausedAt = System.currentTimeMillis() }
    fun onAppForeground() {
        FocusTimerManager.syncFromDisk(getApplication())
        if (_appLockEnabled.value && backgroundPausedAt > 0L && System.currentTimeMillis() - backgroundPausedAt > 30_000L) {
            _isLocked.value = true
        }
        if (backgroundPausedAt > 0L && apiClient.hasActiveSession()) {
            viewModelScope.launch { syncAndMergeNow(forceFullPull = false) }
        }
        backgroundPausedAt = 0L
    }
    fun unlockApp() { _isLocked.value = false }
    fun setAppLockEnabled(enabled: Boolean) {
        secureStorage.setAppLockEnabled(enabled)
        _appLockEnabled.value = enabled
        if (!enabled) _isLocked.value = false
    }
    fun acceptAiConsent() { secureStorage.setAiConsentAccepted(true); _aiConsent.value = true }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { store.setMeta("theme.mode", mode.key) } }
    fun setAccentTheme(accent: AccentTheme) { viewModelScope.launch { store.setMeta("theme.accent", accent.key) } }
    fun setReducedMotion(reduced: Boolean) { viewModelScope.launch { store.setMeta("ui.reduced_motion", reduced.toString()) } }
    fun toggleTodayWidget(widgetId: TodayWidgetId) {
        val cur = todayLayout.value
        val nextHidden = if (widgetId in cur.hiddenWidgets) cur.hiddenWidgets - widgetId else cur.hiddenWidgets + widgetId
        viewModelScope.launch { store.setMeta("today.layout", json.encodeToString(cur.copy(hiddenWidgets = nextHidden))) }
    }
    fun moveTodayWidget(widgetId: TodayWidgetId, up: Boolean) {
        val cur = todayLayout.value
        val curList = (cur.orderedWidgets + TodayWidgetId.entries.filter { it !in cur.orderedWidgets }).toMutableList()
        val idx = curList.indexOf(widgetId)
        if (idx < 0) return
        val targetIdx = if (up) idx - 1 else idx + 1
        if (targetIdx !in curList.indices) return
        val tmp = curList[idx]
        curList[idx] = curList[targetIdx]
        curList[targetIdx] = tmp
        viewModelScope.launch { store.setMeta("today.layout", json.encodeToString(cur.copy(orderedWidgets = curList))) }
    }
    fun resetTodayLayout() {
        viewModelScope.launch { store.setMeta("today.layout", json.encodeToString(TodayLayoutConfig())) }
    }

    fun setIntelligencePrivacy(config: IntelligencePrivacyConfig) {
        viewModelScope.launch { store.setMeta("prefs.intelligence_privacy", json.encodeToString(config)) }
    }
    fun setCoachContextFlags(wellbeing: Boolean? = null, finance: Boolean? = null, notes: Boolean? = null) {
        val cur = intelligencePrivacy.value
        setIntelligencePrivacy(
            cur.copy(
                allowWellbeing = wellbeing ?: cur.allowWellbeing,
                allowFinance = finance ?: cur.allowFinance,
                allowSecondBrain = notes ?: cur.allowSecondBrain,
            ),
        )
    }

    fun setCelebrationPrefs(prefs: CelebrationPrefs) {
        viewModelScope.launch { store.setMeta("prefs.celebration", json.encodeToString(prefs)) }
    }
    fun setSchedulePrefs(prefs: SchedulePreferences) {
        viewModelScope.launch { store.setMeta("prefs.schedule", json.encodeToString(prefs)) }
    }

    fun updateAudioPrefs(transform: (NotificationAudioPrefs) -> NotificationAudioPrefs) {
        val next = transform(_audioPrefs.value)
        _audioPrefs.value = next
        val app = getApplication<Application>()
        SoundEngine.savePrefs(app, next)
        ReminderScheduler.syncDailyRitualAlarms(app, next)
    }

    fun triggerCelebration(title: String, subtitle: String, scorePercent: Int? = null) {
        val prefs = celebrationPrefs.value
        if (prefs.soundEnabled) SoundEngine.playCelebration(getApplication())
        _celebrationEvent.value = CelebrationEvent(title, subtitle, scorePercent, prefs.visualEffectsEnabled)
    }

    suspend fun evaluateAndTriggerCelebration(
        category: CelebrationCategory,
        refId: String,
        title: String,
        subtitle: String,
        scorePercent: Int? = null,
    ) {
        val prefs = celebrationPrefs.value
        val seen = seenCelebrationKeys.value
        val decision = CelebrationEngine.evaluate(
            category = category,
            refId = refId,
            dateKey = todayDateKey(),
            title = title,
            subtitle = subtitle,
            scorePercent = scorePercent,
            prefs = prefs,
            seenEventKeys = seen,
        )
        if (!decision.shouldTrigger) return
        val nextKeys = (seen + decision.eventKey).toList().takeLast(120)
        store.setMeta("celebration.seen_keys", nextKeys.joinToString("|"))
        if (prefs.soundEnabled) SoundEngine.playCelebration(getApplication())
        _celebrationEvent.value = CelebrationEvent(decision.title, decision.subtitle, decision.scorePercent, prefs.visualEffectsEnabled)
    }

    fun dismissCelebration() { _celebrationEvent.value = null }
    fun setSimulatorMonthlyPrefill(value: String) { _simulatorMonthlyPrefill.value = value }
    fun clearSimulatorMonthlyPrefill() { _simulatorMonthlyPrefill.value = null }

    fun saveGeminiKey(raw: String): Result<String> {
        val res = secureStorage.saveGeminiApiKey(raw)
        if (res.isSuccess) { _geminiKeyMasked.value = SecureStorage.maskKey(res.getOrThrow()); _hasGeminiKey.value = true }
        return res
    }
    fun clearGeminiKey() { secureStorage.clearGeminiApiKey(); _geminiKeyMasked.value = "Not set"; _hasGeminiKey.value = false }
    fun setGeminiModel(model: String) { secureStorage.setGeminiModel(model); _geminiModel.value = model }

    fun observeFeatureRecords(collection: String) = store.observeList<FeatureRecord>(collection)
    fun observeWorkspaceRecords(slug: String) = store.observeList<WorkspaceRecord>("ws_$slug")

    // ---- Intelligence, Smart Scheduling & Second Brain ----
    fun computeIntelligenceReport(nowMillis: Long = System.currentTimeMillis()): IntelligenceReport =
        IntelligenceEngine.analyze(
            goals = goals.value, milestones = milestones.value, tasks = tasks.value,
            habits = habits.value, habitLogs = habitLogs.value, focusSessions = focusSessions.value,
            financeEntries = financeEntries.value, wellbeingEntries = wellbeingEntries.value,
            questionnaireRuns = questionnaireRuns.value, templates = templates,
            knowledgeNotes = knowledgeNotes.value, reflections = dailyReflections.value,
            fearWorksheets = fearWorksheets.value, privacy = intelligencePrivacy.value, nowMillis = nowMillis,
        )

    fun previewSmartSchedule(): SmartSchedulePlan =
        SmartScheduler.buildSmartSchedule(
            tasks = tasks.value, goals = goals.value, milestones = milestones.value,
            habits = habits.value, wellbeingSummary = summarizeWellbeing(wellbeingEntries.value, 7),
            prefs = schedulePrefs.value,
        )

    suspend fun applySmartSchedule(plan: SmartSchedulePlan): Int {
        var count = 0
        plan.changesToApply.forEach { ch ->
            store.get<TaskItem>(ch.taskId)?.let { t ->
                if (!t.isManualSchedule) {
                    store.put("tasks", t.id, t.copy(dueAt = ch.newDueDate, scheduledStartHour = ch.newStartHour), t.createdAt)
                    count++
                }
            }
        }
        store.logAudit("scheduler", "info", "Smart Scheduler applied to $count task(s)")
        return count
    }

    suspend fun convertSecondBrainToItem(title: String, snippet: String, kind: String): String {
        val clean = title.trim().ifBlank { "Action from Second Brain" }
        return when (kind.lowercase()) {
            "goal" -> { createGoal(clean, snippet.take(300), "personal", "medium", null, null, null); "Goal created" }
            "habit" -> { createHabit(clean, snippet.take(120), null, "daily", 21, "checkbox", null); "Habit created" }
            else -> { addTask(clean, dueAt = todayDateKey(), estimatedMinutes = 25); "Task added to Planner" }
        }
    }

    // ---- Goals & Milestones ----
    suspend fun createGoal(title: String, description: String?, category: String, priority: String, motivation: String?, targetDate: String?, outcome: Outcome?): String {
        val goal = Goal(UUID.randomUUID().toString(), title = title.trim(), description = description?.trim()?.takeIf { it.isNotEmpty() }, category = category, priority = priority, motivation = motivation?.trim()?.takeIf { it.isNotEmpty() }, targetDate = targetDate?.trim()?.takeIf { it.isNotEmpty() }, outcome = outcome)
        return store.put("goals", goal.id, goal)
    }
    suspend fun updateGoal(goal: Goal): String = store.put("goals", goal.id, goal, goal.createdAt)
    suspend fun completeGoal(goalId: String, reason: String): Result<Unit> {
        val clean = reason.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("COMPLETION_EVIDENCE_REQUIRED"))
        val goal = store.get<Goal>(goalId) ?: return Result.failure(IllegalArgumentException("Goal not found"))
        val ev = Evidence(UUID.randomUUID().toString(), goalId = goalId, note = "Outcome achieved: $clean")
        store.put("evidence", ev.id, ev)
        store.put("goals", goal.id, goal.copy(status = "completed", completedAt = System.currentTimeMillis()), goal.createdAt)
        evaluateAndTriggerCelebration(CelebrationCategory.GOAL_MILESTONE, goal.id, "Goal Completed!", goal.title, 100)
        return Result.success(Unit)
    }
    suspend fun setGoalStatus(goalId: String, status: String) {
        val goal = store.get<Goal>(goalId) ?: return
        store.put("goals", goal.id, goal.copy(status = status, completedAt = if (status == "completed") System.currentTimeMillis() else null), goal.createdAt)
    }
    suspend fun deleteGoal(goalId: String) = store.remove(goalId)

    suspend fun addMilestone(goalId: String, title: String, targetDate: String? = null): String {
        val m = Milestone(UUID.randomUUID().toString(), goalId = goalId, title = title.trim(), targetDate = targetDate?.takeIf { it.isNotBlank() })
        return store.put("milestones", m.id, m)
    }
    suspend fun toggleMilestone(milestone: Milestone) {
        val nextDone = !milestone.completed
        store.put("milestones", milestone.id, milestone.copy(completed = nextDone, completedAt = if (nextDone) System.currentTimeMillis() else null), milestone.createdAt)
        if (nextDone) {
            evaluateAndTriggerCelebration(CelebrationCategory.GOAL_MILESTONE, milestone.id, "Milestone Reached!", milestone.title)
            runCatching {
                automationUseCase.processTriggerEvent(
                    AutomationTriggerEvent(
                        eventId = "ms_${milestone.id}_${todayDateKey()}",
                        triggerType = AutomationTriggerType.GOAL_MILESTONE_REACHED,
                        sourceRecordId = milestone.id,
                        sourceTitle = milestone.title,
                    ),
                )
            }
            syncAchievementsNow()
        }
    }
    suspend fun updateMilestone(milestone: Milestone, newTitle: String, newDate: String?) {
        val t = newTitle.trim(); if (t.isEmpty()) return
        store.put("milestones", milestone.id, milestone.copy(title = t, targetDate = newDate?.takeIf { it.isNotBlank() }), milestone.createdAt)
    }
    suspend fun deleteMilestone(id: String) {
        tasks.value.filter { it.milestoneId == id }.forEach { t -> store.put("tasks", t.id, t.copy(milestoneId = null), t.createdAt) }
        store.remove(id)
    }

    // ---- Tasks ----
    suspend fun addTask(
        title: String,
        goalId: String? = null,
        milestoneId: String? = null,
        priority: String = "medium",
        dueAt: String? = null,
        estimatedMinutes: Int? = null,
        scheduledStartHour: Int? = null,
        isManualSchedule: Boolean = false,
        subtasks: List<SubTaskItem> = emptyList(),
        dependsOnTaskIds: List<String> = emptyList(),
        recurrence: String = "none",
        actualMinutes: Int? = null,
        contextTag: String = "",
        notes: String = "",
    ): String {
        val task = TaskItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            goalId = goalId?.takeIf { it.isNotBlank() },
            milestoneId = milestoneId?.takeIf { it.isNotBlank() },
            priority = priority,
            dueAt = dueAt?.takeIf { it.isNotBlank() },
            estimatedMinutes = estimatedMinutes,
            scheduledStartHour = scheduledStartHour,
            isManualSchedule = isManualSchedule,
            subtasks = subtasks,
            dependsOnTaskIds = dependsOnTaskIds.distinct(),
            recurrence = recurrence.ifBlank { "none" },
            actualMinutes = actualMinutes,
            contextTag = contextTag.trim(),
            notes = notes.trim(),
        )
        return store.put("tasks", task.id, task)
    }
    suspend fun startTask(task: TaskItem) { store.put("tasks", task.id, task.copy(status = "in_progress"), task.createdAt) }
    suspend fun completeTask(task: TaskItem, loggedActualMinutes: Int? = null) {
        val now = System.currentTimeMillis()
        val finalActual = loggedActualMinutes ?: task.actualMinutes
        store.put("tasks", task.id, task.copy(status = "completed", completedAt = now, actualMinutes = finalActual), task.createdAt)
        val nextDue = ActionExecutionEngine.nextRecurrenceDueDate(task.dueAt, task.recurrence)
        if (nextDue != null) {
            val spawned = TaskItem(
                id = UUID.randomUUID().toString(),
                title = task.title,
                goalId = task.goalId,
                milestoneId = task.milestoneId,
                priority = task.priority,
                dueAt = nextDue,
                estimatedMinutes = task.estimatedMinutes,
                scheduledStartHour = task.scheduledStartHour,
                isManualSchedule = task.isManualSchedule,
                subtasks = task.subtasks.map { it.copy(done = false) },
                dependsOnTaskIds = emptyList(),
                recurrence = task.recurrence,
                contextTag = task.contextTag,
                notes = task.notes,
            )
            store.put("tasks", spawned.id, spawned)
        }
        val today = todayDateKey(now)
        val doneToday = tasks.value.count { it.status == "completed" && it.completedAt != null && dateKeyFromMillis(it.completedAt) == today } + 1
        if (doneToday >= 3) {
            val score = computeDailyVictoryScore(doneToday, habitLogs.value.count { it.dateKey == today }, habits.value.count { it.active && !isHabitDelayed(it, today) }, 0, 0).scorePercent
            evaluateAndTriggerCelebration(CelebrationCategory.DAILY_TARGET, "daily_$today", "Daily Target Crushed!", "$doneToday actions completed today!", score)
        } else {
            evaluateAndTriggerCelebration(CelebrationCategory.TASK_COMPLETED, task.id, "Task Completed!", task.title)
        }
        runCatching {
            val allTasksSnapshot = store.list<TaskItem>("tasks")
            task.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                val msTasks = allTasksSnapshot.filter { it.milestoneId == msId }
                if (msTasks.isNotEmpty() && msTasks.all { it.status == "completed" }) {
                    store.get<Milestone>(msId)?.takeIf { !it.completed }?.let { ms ->
                        store.put("milestones", ms.id, ms.copy(completed = true, completedAt = now), ms.createdAt)
                    }
                }
            }
            val linkedGoal = task.goalId?.let { gid -> store.get<Goal>(gid) }
            if (linkedGoal != null) {
                val goalTasks = allTasksSnapshot.filter { it.goalId == linkedGoal.id }
                val doneForGoal = goalTasks.count { it.status == "completed" }
                val totalForGoal = goalTasks.size.coerceAtLeast(1)
                val out = linkedGoal.outcome
                if (out != null && out.targetValue != null && out.targetValue > 0.0) {
                    val unitLower = out.unit?.lowercase().orEmpty()
                    val updatedCurrent = when {
                        unitLower in setOf("tasks", "steps", "milestones", "modules") ->
                            doneForGoal.toDouble().coerceAtMost(out.targetValue)
                        else -> {
                            val pctValue = (doneForGoal.toDouble() / totalForGoal) * out.targetValue
                            maxOf(out.currentValue ?: 0.0, pctValue).coerceAtMost(out.targetValue)
                        }
                    }
                    if (updatedCurrent != out.currentValue) {
                        store.put("goals", linkedGoal.id, linkedGoal.copy(outcome = out.copy(currentValue = updatedCurrent)), linkedGoal.createdAt)
                    }
                }
                val ev = Evidence(UUID.randomUUID().toString(), goalId = linkedGoal.id, note = "Completed linked task: ${task.title}")
                store.put("evidence", ev.id, ev)
            }
            automationUseCase.processTriggerEvent(
                AutomationTriggerEvent(
                    eventId = "task_${task.id}_done",
                    triggerType = AutomationTriggerType.TASK_COMPLETED,
                    sourceRecordId = task.id,
                    sourceTitle = task.title,
                    priority = task.priority,
                    completionStatus = "completed",
                    goalProgressPct = linkedGoal?.let { outcomePercent(it) },
                ),
            )
            xDelegate.recordExecutionOutcome(
                sourceType = "task",
                domain = "productivity",
                actionTitle = task.title,
                actualOutcome = "COMPLETED",
            )
            syncHomeWidgetSnapshot()
        }
        syncAchievementsNow()
    }
    suspend fun reopenTask(task: TaskItem) { store.put("tasks", task.id, task.copy(status = "not_started", completedAt = null), task.createdAt) }
    suspend fun updateTask(
        task: TaskItem,
        title: String,
        priority: String,
        dueAt: String?,
        goalId: String? = task.goalId,
        milestoneId: String? = task.milestoneId,
        estimatedMinutes: Int? = task.estimatedMinutes,
        scheduledStartHour: Int? = task.scheduledStartHour,
        isManualSchedule: Boolean = task.isManualSchedule,
        subtasks: List<SubTaskItem> = task.subtasks,
        dependsOnTaskIds: List<String> = task.dependsOnTaskIds,
        recurrence: String = task.recurrence,
        actualMinutes: Int? = task.actualMinutes,
        contextTag: String = task.contextTag,
        notes: String = task.notes,
    ) {
        val clean = title.trim(); if (clean.isEmpty()) return
        store.put(
            "tasks",
            task.id,
            task.copy(
                title = clean,
                priority = priority,
                dueAt = dueAt?.takeIf { it.isNotBlank() },
                goalId = goalId?.takeIf { it.isNotBlank() },
                milestoneId = milestoneId?.takeIf { it.isNotBlank() },
                estimatedMinutes = estimatedMinutes,
                scheduledStartHour = scheduledStartHour,
                isManualSchedule = isManualSchedule,
                subtasks = subtasks,
                dependsOnTaskIds = dependsOnTaskIds.distinct().filter { it != task.id },
                recurrence = recurrence.ifBlank { "none" },
                actualMinutes = actualMinutes,
                contextTag = contextTag.trim(),
                notes = notes.trim(),
            ),
            task.createdAt,
        )
    }
    suspend fun toggleTaskSubtask(task: TaskItem, subtaskId: String) {
        val nextSubs = task.subtasks.map { if (it.id == subtaskId) it.copy(done = !it.done) else it }
        store.put("tasks", task.id, task.copy(subtasks = nextSubs), task.createdAt)
    }
    suspend fun applyActionExecutionPlan(plan: ActionExecutionPlan): String {
        val base = LocalDate.now()
        val goalId = createGoal(
            title = plan.goalTitle,
            description = "${plan.goalDescription}\n\nAdaptive Rule: ${plan.adaptiveRuleNote}",
            category = plan.category,
            priority = "high",
            motivation = "AI Action Execution Plan",
            targetDate = plan.targetDateIso,
            outcome = Outcome(
                description = "Complete ${plan.tasks.size} planned execution tasks",
                metric = "tasks",
                unit = "tasks",
                targetValue = plan.tasks.size.toDouble().coerceAtLeast(1.0),
                currentValue = 0.0,
            ),
        )
        val milestoneIds = plan.milestones.map { ms ->
            addMilestone(goalId, ms.title, base.plusWeeks(ms.weekOffset.toLong()).toString())
        }
        var previousTaskId: String? = null
        plan.tasks.forEachIndexed { idx, spec ->
            val msId = milestoneIds.getOrNull(spec.milestoneIndex)
            val createdId = addTask(
                title = spec.title,
                goalId = goalId,
                milestoneId = msId,
                priority = spec.priority,
                dueAt = base.plusDays(spec.dayOffset.toLong()).toString(),
                estimatedMinutes = spec.estimatedMinutes,
                subtasks = ActionExecutionEngine.buildChecklist(spec.checklist),
                dependsOnTaskIds = if (idx == 2 && previousTaskId != null) listOf(previousTaskId!!) else emptyList(),
                contextTag = spec.contextTag,
            )
            previousTaskId = createdId
        }
        plan.practiceProjects.forEach { proj ->
            val rec = FeatureRecord(
                id = UUID.randomUUID().toString(),
                fields = mapOf(
                    "title" to proj.title,
                    "outcome" to proj.outcome,
                    "stack" to proj.stackOrFocus,
                    "goalId" to goalId,
                ),
                status = "Planned",
                subtasks = ActionExecutionEngine.buildChecklist(listOf("Design architecture", "Implement & test", "Ship review")),
            )
            store.put("execution_projects", rec.id, rec)
        }
        plan.resources.forEach { resTitle ->
            saveLearningResource(
                LearningResource(
                    id = UUID.randomUUID().toString(),
                    title = resTitle,
                    kind = "Docs",
                    relatedSkill = plan.goalTitle,
                ),
            )
        }
        showMessage("Created goal '${plan.goalTitle}', ${milestoneIds.size} milestones, and ${plan.tasks.size} tasks.")
        return goalId
    }
    suspend fun bulkCompleteTasks(taskIds: List<String>): Int {
        var count = 0
        taskIds.forEach { id ->
            store.get<TaskItem>(id)?.let { t ->
                if (t.status != "completed") {
                    completeTask(t)
                    count++
                }
            }
        }
        return count
    }
    suspend fun bulkRescheduleOverdueTasks(newDueDate: String = todayDateKey()): Int {
        var count = 0
        val currentOverdue = tasks.value.filter { it.status != "completed" && it.status != "skipped" && it.status != "cancelled" && it.dueAt != null && it.dueAt.take(10) < newDueDate }
        currentOverdue.forEach { t ->
            if (!t.isManualSchedule) {
                store.put("tasks", t.id, t.copy(dueAt = newDueDate), t.createdAt)
                count++
            }
        }
        showMessage(if (count > 0) "Rescheduled $count overdue task(s) to $newDueDate." else "No unpinned overdue tasks to reschedule.")
        return count
    }
    suspend fun deleteTask(id: String) = store.remove(id)
    suspend fun applyReschedule(changes: List<RescheduleChange>): Int {
        changes.forEach { ch -> store.get<TaskItem>(ch.taskId)?.let { t -> store.put("tasks", t.id, t.copy(dueAt = ch.afterDueAt), t.createdAt) } }
        return changes.size
    }

    // ---- Evidence, Check-ins & Reminders ----
    private suspend fun syncGoalCurrentValue(goalId: String, fallback: Double? = null) {
        val goal = store.get<Goal>(goalId) ?: return
        val outcome = goal.outcome ?: return
        if (outcome.targetValue == null) return
        val readings = store.list<Evidence>("evidence").filter { it.goalId == goalId && it.value != null }.sortedByDescending { it.createdAt }
        store.put("goals", goal.id, goal.copy(outcome = outcome.copy(currentValue = readings.firstOrNull()?.value ?: fallback)), goal.createdAt)
    }
    suspend fun addEvidence(goalId: String, note: String?, value: Double?, unit: String? = null, link: String? = null) {
        val goal = if (value != null) store.get<Goal>(goalId) else null
        val ev = Evidence(UUID.randomUUID().toString(), goalId = goalId, note = note?.trim()?.takeIf { it.isNotEmpty() }, value = value, prevCurrent = goal?.outcome?.currentValue, unit = unit?.takeIf { it.isNotBlank() } ?: goal?.outcome?.unit, link = link?.trim()?.takeIf { it.isNotEmpty() })
        store.put("evidence", ev.id, ev)
        if (value != null && goal?.outcome?.targetValue != null) store.put("goals", goal.id, goal.copy(outcome = goal.outcome.copy(currentValue = value)), goal.createdAt)
    }
    suspend fun deleteEvidence(ev: Evidence) { store.remove(ev.id); syncGoalCurrentValue(ev.goalId, ev.prevCurrent) }
    suspend fun saveCheckin(goalId: String, status: String, nextAction: String? = null, blocker: String? = null) {
        val key = todayDateKey()
        val existing = checkins.value.firstOrNull { it.goalId == goalId && it.dateKey == key }
        val ch = Checkin(existing?.id ?: UUID.randomUUID().toString(), goalId = goalId, dateKey = key, status = status, nextAction = nextAction?.trim()?.takeIf { it.isNotEmpty() }, blocker = blocker?.trim()?.takeIf { it.isNotEmpty() })
        store.put("checkins", ch.id, ch, existing?.createdAt)
    }
    suspend fun addReminder(title: String, goalId: String?, hour: Int, minute: Int, repeat: String, refKind: String = if (goalId != null) "goal" else "custom", refId: String? = goalId, useAlarmSound: Boolean = true): Reminder {
        val id = UUID.randomUUID().toString()
        val fireAt = ReminderScheduler.scheduleReminder(getApplication(), id, title.ifBlank { "LIFEOS Reminder" }, "Tap to review your plan.", hour, minute, repeat, refKind, refId, useAlarmSound)
        val reminder = Reminder(id, title = title.trim(), refKind = refKind, refId = refId, fireAt = fireAt, repeat = repeat)
        store.put("reminders", reminder.id, reminder)
        return reminder
    }
    suspend fun deleteReminder(id: String) { ReminderScheduler.cancelReminder(getApplication(), id); store.remove(id) }

    // ---- Habits (Advanced Recurrence, Missed-Day Recovery, Dependencies) ----
    suspend fun createHabit(
        title: String,
        why: String?,
        minimumAction: String?,
        cadence: String,
        journeyDays: Int,
        measurementMethod: String,
        target: Double?,
        scheduledTime: String? = null,
        recurrenceDays: List<Int> = emptyList(),
        intervalDays: Int = 1,
        dependsOnHabitId: String? = null,
        preferredWindow: String = "any",
    ): String {
        val h = Habit(
            id = UUID.randomUUID().toString(), title = title.trim(),
            why = why?.trim()?.takeIf { it.isNotEmpty() },
            minimumAction = minimumAction?.trim()?.takeIf { it.isNotEmpty() },
            cadence = cadence, startedAt = todayDateKey(), journeyDays = journeyDays,
            active = true, measurementMethod = measurementMethod, target = target,
            scheduledTime = scheduledTime?.trim()?.takeIf { it.isNotEmpty() },
            recurrenceDays = recurrenceDays, intervalDays = intervalDays.coerceIn(1, 30),
            dependsOnHabitId = dependsOnHabitId?.takeIf { it.isNotBlank() }, preferredWindow = preferredWindow,
        )
        return store.put("habits", h.id, h)
    }
    suspend fun updateHabit(habit: Habit) = store.put("habits", habit.id, habit, habit.createdAt)
    suspend fun setHabitActive(habit: Habit, active: Boolean) = store.put("habits", habit.id, habit.copy(active = active), habit.createdAt)
    suspend fun delayHabit(habit: Habit, untilDate: String, reason: String?) {
        store.put("habits", habit.id, habit.copy(pausedUntilDate = untilDate.take(10), delayReason = reason?.trim()?.takeIf { it.isNotEmpty() }), habit.createdAt)
    }
    suspend fun clearHabitDelay(habit: Habit) { store.put("habits", habit.id, habit.copy(pausedUntilDate = null, delayReason = null), habit.createdAt) }
    suspend fun deleteHabit(id: String) { habitLogs.value.filter { it.habitId == id }.forEach { store.remove(it.id) }; store.remove(id) }
    suspend fun logHabitToday(habitId: String, value: Double = 1.0, note: String? = null, markEarly: Boolean = false) {
        val key = todayDateKey()
        val habit = habits.value.firstOrNull { it.id == habitId }
        val timing = detectHabitTimingStatus(habit?.scheduledTime, markEarlyExplicitly = markEarly)
        val existing = habitLogs.value.firstOrNull { it.habitId == habitId && it.dateKey == key }
        val log = HabitLog(existing?.id ?: UUID.randomUUID().toString(), habitId = habitId, dateKey = key, value = value, note = note?.trim()?.takeIf { it.isNotEmpty() }, timingStatus = timing)
        store.put("habit_logs", log.id, log, existing?.createdAt)
        if (habit != null && habit.pausedUntilDate != null) clearHabitDelay(habit)
        if (timing == "early") {
            SoundEngine.playCelebration(getApplication())
            showMessage("Early Accomplishment! ${habit?.title ?: "Habit"} logged ahead of schedule.")
        }
        val st = habitStreaks(habitLogs.value + log, System.currentTimeMillis(), habitId)
        if (st.current in listOf(7, 21, 42, 63)) {
            evaluateAndTriggerCelebration(CelebrationCategory.HABIT_MILESTONE, "${habitId}_${st.current}", "${st.current}-Day Habit Streak!", habit?.title ?: "Consistency win")
        }
        if (habit != null && habitConsistencyPercent(habit, habitLogs.value + log, 7) >= 85) {
            evaluateAndTriggerCelebration(CelebrationCategory.WEEKLY_ACHIEVEMENT, "weekly_${habit.id}", "Weekly Habit Consistency!", "${habit.title} hit >=85% this week.")
        }
        runCatching {
            automationUseCase.processTriggerEvent(
                AutomationTriggerEvent(
                    eventId = "hab_${habitId}_$key",
                    triggerType = AutomationTriggerType.HABIT_COMPLETED,
                    sourceRecordId = habitId,
                    sourceTitle = habit?.title ?: "Habit",
                ),
            )
        }
        syncAchievementsNow()
    }
    suspend fun recoverHabitMissedDay(habitId: String, dateKey: String, note: String = "Grace day recovery") {
        val existing = habitLogs.value.firstOrNull { it.habitId == habitId && it.dateKey == dateKey }
        if (existing == null) {
            val log = HabitLog(UUID.randomUUID().toString(), habitId = habitId, dateKey = dateKey, value = 1.0, note = note, timingStatus = "recovered")
            store.put("habit_logs", log.id, log)
            showMessage("Recovered $dateKey without losing momentum.")
            syncAchievementsNow()
        }
    }
    suspend fun undoHabitToday(habitId: String) {
        val key = todayDateKey()
        habitLogs.value.filter { it.habitId == habitId && it.dateKey == key }.forEach { store.remove(it.id) }
    }

    // ---- Focus Custom Presets ----
    suspend fun addFocusPreset(label: String, minutes: Int) {
        val p = FocusPresetItem(UUID.randomUUID().toString(), label.trim().ifBlank { "${minutes}m Focus" }, minutes.coerceIn(1, 1440))
        store.put("focus_presets", p.id, p)
    }
    suspend fun deleteFocusPreset(id: String) = store.remove(id)

    // ---- Feature Modules, Reflections, Decisions, Vault ----
    suspend fun saveFeatureRecord(collection: String, record: FeatureRecord) {
        store.put(collection, record.id, record, record.createdAt.takeIf { it > 0L })
        if (collection == "finance_entries") {
            val amt = record.fields["amount"]?.toDoubleOrNull() ?: 0.0
            runCatching {
                automationUseCase.processTriggerEvent(
                    AutomationTriggerEvent(
                        eventId = "fin_${record.id}",
                        triggerType = AutomationTriggerType.NEW_FINANCIAL_TRANSACTION,
                        sourceRecordId = record.id,
                        sourceTitle = record.fields["title"] ?: "Finance transaction",
                        transactionAmount = amt,
                        metadataText = "${record.status} ${record.fields["category"].orEmpty()}",
                    ),
                )
            }
        }
    }
    suspend fun deleteFeatureRecord(id: String) = store.remove(id)
    suspend fun toggleProjectSubtask(collection: String, project: FeatureRecord, subId: String) {
        val next = project.subtasks.map { if (it.id == subId) it.copy(done = !it.done) else it }
        store.put(collection, project.id, project.copy(subtasks = next), project.createdAt)
    }
    suspend fun saveWorkspaceRecord(slug: String, record: WorkspaceRecord) { store.put("ws_$slug", record.id, record, record.createdAt.takeIf { it > 0L }) }
    suspend fun deleteWorkspaceRecord(id: String) = store.remove(id)
    suspend fun saveDailyReflection(reflection: DailyReflection) { store.put("daily_reviews", reflection.id, reflection, reflection.createdAt.takeIf { it > 0L }) }
    suspend fun saveDecision(decision: DecisionRecord) { store.put("decisions", decision.id, decision, decision.createdAt.takeIf { it > 0L }) }
    suspend fun deleteDecision(id: String) = store.remove(id)
    suspend fun saveFearWorksheet(ws: FearSettingWorksheet) { store.put("fear_worksheets", ws.id, ws, ws.createdAt.takeIf { it > 0L }) }
    suspend fun deleteFearWorksheet(id: String) = store.remove(id)
    suspend fun saveBookProgress(bp: BookProgress) { store.put("book_progress", bp.id, bp, bp.createdAt.takeIf { it > 0L }) }
    suspend fun saveQuestionnaireRun(run: QuestionnaireRun) { store.put("questionnaires", run.id, run, run.createdAt.takeIf { it > 0L }) }
    suspend fun deleteQuestionnaireRun(id: String) = store.remove(id)

    suspend fun createVaultItem(title: String, type: String, secret: VaultSecret): String? {
        val id = UUID.randomUUID().toString()
        val err = secureStorage.saveVaultSecret(id, secret); if (err != null) return err
        store.put("vault", id, VaultIndexItem(id = id, title = title.trim(), type = type))
        return null
    }
    suspend fun updateVaultItem(existing: VaultIndexItem, title: String, type: String, secret: VaultSecret): String? {
        val err = secureStorage.saveVaultSecret(existing.id, secret); if (err != null) return err
        store.put(
            "vault",
            existing.id,
            existing.copy(title = title.trim(), type = type, version = existing.version + 1),
            existing.createdAt.takeIf { it > 0L },
        )
        return null
    }
    suspend fun deleteVaultItem(id: String) { secureStorage.deleteVaultSecret(id); store.remove(id) }

    // ---- AI Coach & Structured Proposals ----
    suspend fun askCoach(prompt: String, goalId: String? = null, extraSystem: String? = null): GeminiClient.AskResult {
        val clean = prompt.trim()
        if (clean.isEmpty()) return GeminiClient.AskResult.Failure("error", "Enter a question first.")
        val userMsg = CoachMessage(UUID.randomUUID().toString(), role = "user", content = clean, status = "sent", goalId = goalId)
        store.put("coach_messages", userMsg.id, userMsg)
        _coachSending.value = true
        return try {
            val aiWellbeing = if (_healthAiOptIn.value) {
                wellbeingEntries.value
            } else {
                wellbeingEntries.value.filter { it.fields["source"] != "health_checkin" && it.fields["source"] != "health_connect" }
            }
            val bundle = CoachContextBuilder.buildWithIntelligence(
                goals = goals.value, milestones = milestones.value, tasks = tasks.value,
                habits = habits.value, habitLogs = habitLogs.value, focusSessions = focusSessions.value,
                financeEntries = financeEntries.value, wellbeingEntries = aiWellbeing,
                questionnaireRuns = questionnaireRuns.value, templates = templates,
                knowledgeNotes = knowledgeNotes.value, reflections = dailyReflections.value,
                fearWorksheets = fearWorksheets.value, privacy = intelligencePrivacy.value,
                executionOutcomes = executionOutcomes.value,
                autonomyState = autonomyState.value,
            )
            _lastReasoningTrace.value = xDelegate.buildReasoningTrace(
                objective = clean,
                goals = goals.value,
                tasks = tasks.value,
                habits = habits.value,
                habitLogs = habitLogs.value,
                wellbeingEntries = wellbeingEntries.value,
                financeEntries = financeEntries.value,
                outcomes = executionOutcomes.value,
                autonomyState = autonomyState.value,
                dailyCapacityMinutes = schedulePrefs.value.capacityMinutesPerDay(),
            )
            val sys = GeminiClient.buildCoachSystem(goals.value, tasks.value, extra = extraSystem, contextBundle = bundle)
            val aiResp = ten.chatWithAiPlatform(sys, coachMessages.value, clean, intelligencePrivacy.value, agentPermissions.value, autonomyState.value)
            _lastAiResponseMeta.value = aiResp
            if (aiResp.error == null && aiResp.text.isNotBlank()) {
                val assistantId = UUID.randomUUID().toString()
                val sourceLabel = "${aiResp.usedProviderType.label} (${aiResp.usedModel})"
                val (stripped, proposals) = CoachFormat.parseAiProposals(aiResp.text, assistantId, sourceLabel)
                store.put("coach_messages", assistantId, CoachMessage(assistantId, role = "assistant", content = stripped.ifBlank { aiResp.text }, status = "sent", goalId = goalId))
                proposals.forEach { prop -> store.put("ai_proposals", prop.id, prop) }
                GeminiClient.AskResult.Success(aiResp.text)
            } else {
                store.put("coach_messages", userMsg.id, userMsg.copy(status = "failed"), userMsg.createdAt)
                GeminiClient.AskResult.Failure("error", aiResp.error ?: "AI request failed.")
            }
        } finally {
            _coachSending.value = false
        }
    }

    suspend fun generateOfflineDiagnosticProposals(): Int {
        val report = computeIntelligenceReport()
        val msgId = UUID.randomUUID().toString()
        val summaryText = buildString {
            appendLine("## NEXT ACTION\n${report.recommendations.firstOrNull() ?: "Focus on your #1 ranked action."}")
            appendLine("\n## LIFEOS DATA")
            report.trends.forEach { appendLine("- $it") }
            report.behavioralPatterns.forEach { appendLine("- Pattern: $it") }
            report.goalConflicts.forEach { appendLine("- Conflict: $it") }
        }
        store.put("coach_messages", msgId, CoachMessage(msgId, role = "assistant", content = summaryText, status = "sent"))
        var created = 0
        if (tasks.value.count { it.status != "completed" } >= 2) {
            val p = CoachFormat.validateProposal(
                AiProposal(
                    id = "prop_${msgId}_0",
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    messageId = msgId,
                    actionType = "RESCHEDULE_TASKS",
                    title = "Rebalance overdue & open schedule",
                    explanation = report.headline,
                    sourceContext = "Offline Intelligence Engine (${report.alerts.size} alerts)",
                    dedupKey = "RESCHEDULE_TASKS_${todayDateKey()}",
                ),
            )
            store.put("ai_proposals", p.id, p)
            created++
        }
        return created
    }

    suspend fun updateAiProposal(proposal: AiProposal) {
        val validated = CoachFormat.validateProposal(proposal.copy(updatedAt = System.currentTimeMillis()))
        store.put("ai_proposals", validated.id, validated, proposal.createdAt.takeIf { it > 0L })
    }

    suspend fun approveAndExecuteAiProposal(proposal: AiProposal): Result<String> =
        LifeosAiDelegate.executeProposalTransactionally(
            store = store, proposal = proposal, goals = goals.value, milestones = milestones.value,
            tasks = tasks.value, habits = habits.value, wellbeingSummary = summarizeWellbeing(wellbeingEntries.value, 7),
            schedulePrefs = schedulePrefs.value,
        )

    suspend fun rejectAiProposal(proposal: AiProposal) {
        store.put("ai_proposals", proposal.id, proposal.copy(status = "REJECTED", updatedAt = System.currentTimeMillis()), proposal.createdAt.takeIf { it > 0L })
        store.logAudit("ai_proposal", "info", "Rejected ${proposal.actionType}: ${proposal.title}")
    }

    suspend fun executeCoachProposal(p: CoachFormat.CoachActionProposal): String {
        val prop = CoachFormat.validateProposal(
            AiProposal(
                id = UUID.randomUUID().toString(), createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis(),
                actionType = CoachFormat.normalizeActionType(p.type), title = p.title.trim(),
                explanation = p.explanation, sourceContext = p.sourceContext.ifBlank { "AI Coach" },
                goalId = p.goalId, priority = p.priority, category = p.category, dueDate = p.dueDate,
                targetDate = p.targetDate, estimatedMinutes = p.estimatedMinutes, minimumAction = p.minimumAction,
                journeyDays = p.journeyDays, cadence = p.cadence, tasksBatch = p.tasks, recommendedStatus = p.recommendedStatus,
            ),
        )
        return approveAndExecuteAiProposal(prop).getOrElse { it.message ?: "Execution failed" }
    }

    suspend fun clearCoachHistory() {
        coachMessages.value.forEach { store.remove(it.id) }
        aiProposals.value.forEach { store.remove(it.id) }
    }

    // ---- Backups, Validation, Integrity & Server Sync ----
    suspend fun exportJsonBackup(): String = store.exportAllJson()
    fun validateJsonBackup(rawJson: String): BackupValidationReport = LifeosReliability.validateBackupJson(rawJson)
    suspend fun importJsonBackup(rawJson: String, strategy: ConflictStrategy = ConflictStrategy.NEWEST_WINS): Result<Int> =
        runCatching { store.importAllJson(rawJson, strategy) }
    suspend fun createAutoBackupNow(): Result<AutoBackupSnapshot> {
        val res = LifeosReliability.createAutoBackupSnapshot(getApplication(), store)
        _autoBackupSnapshots.value = LifeosReliability.listAutoBackupSnapshots(getApplication())
        return res
    }
    fun readAutoBackupSnapshot(fileName: String): String? = LifeosReliability.readAutoBackupSnapshot(getApplication(), fileName)
    suspend fun checkDatabaseIntegrity(): DatabaseIntegrityReport = LifeosReliability.checkDatabaseIntegrity(store.dao)

    fun shareCsvExport(): Intent? {
        val csv = buildProgressCsv(goals.value, tasks.value, evidence.value, habits.value, habitLogs.value)
        val file = File(getApplication<Application>().cacheDir, "lifeos-progress-${todayDateKey()}.csv")
        file.writeText(csv)
        val uri = FileProvider.getUriForFile(getApplication(), "${getApplication<Application>().packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply { type = "text/csv"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    suspend fun syncAndMergeNow(forceFullPull: Boolean = false): SyncCycleSummary = syncMutex.withLock {
        _syncInProgress.value = true
        try {
            val summary = SyncEngine.runSyncCycle(
                dao = store.dao,
                api = apiClient,
                strategyOverride = ConflictStrategy.NEWEST_WINS,
                forceFullPull = forceFullPull,
            )
            _lastSyncSummary.value = summary
            _offlineQueueCount.value = apiClient.pendingQueueSize()
            if (summary.authenticated && (!summary.reachable || !summary.pullSucceeded || summary.pushFailed > 0)) {
                runCatching { SyncWorker.enqueueNow(getApplication()) }
            }
            summary
        } finally {
            _syncInProgress.value = false
        }
    }

    private suspend fun syncAndMergeAfterSignIn() {
        val summary = syncAndMergeNow(forceFullPull = true)
        if (summary.errorMessage == null && summary.reachable) {
            showMessage(summary.message)
        }
    }

    fun triggerImmediateSync() {
        if (!apiClient.hasActiveSession()) {
            showMessage("Sign in to your cloud account first in Account.")
            return
        }
        viewModelScope.launch {
            val summary = syncAndMergeNow(forceFullPull = false)
            if (summary.errorMessage == null) {
                showMessage(summary.message)
            } else {
                showMessage("Sync status: ${summary.errorMessage}")
            }
        }
    }

    fun updateServerUrl(url: String): Result<String> = apiClient.configureBaseUrl(url).also { if (it.isSuccess) _serverUrl.value = it.getOrThrow() }
    suspend fun testServerConnection(candidateUrl: String? = null) = apiClient.testConnection(candidateUrl)
    suspend fun loginServer(email: String, password: String) =
        apiClient.login(email, password).also { res ->
            val auth = res.getOrNull()
            if (auth != null && !auth.requiresMfa && apiClient.hasActiveSession()) {
                _sessionEmail.value = secureStorage.getSessionEmail()
                syncAndMergeAfterSignIn()
            }
        }

    suspend fun registerServer(email: String, password: String, displayName: String) =
        apiClient.register(email, password, displayName).also { res ->
            val auth = res.getOrNull()
            if (auth != null && !auth.requiresMfa && apiClient.hasActiveSession()) {
                _sessionEmail.value = secureStorage.getSessionEmail()
                syncAndMergeAfterSignIn()
            }
        }

    suspend fun verifyMfa(code: String) =
        apiClient.verifyMfa(code).also { res ->
            if (res.isSuccess && apiClient.hasActiveSession()) {
                _sessionEmail.value = secureStorage.getSessionEmail()
                syncAndMergeAfterSignIn()
            }
        }

    suspend fun exchangeOauthCode(code: String) =
        apiClient.exchangeOauthCode(code).also { res ->
            if (res.isSuccess && apiClient.hasActiveSession()) {
                _sessionEmail.value = secureStorage.getSessionEmail()
                syncAndMergeAfterSignIn()
            }
        }

    suspend fun fetchOauthProviders(): List<OAuthProviderInfo> = apiClient.fetchOauthProviders()
    suspend fun logoutServer() {
        apiClient.logout()
        _sessionEmail.value = ""
        _lastSyncSummary.value = null
    }

    // ===================== LIFEOS 9.0 ACTIONS =====================

    // 9.1 Voice Intelligence
    fun updateVoiceSettings(next: VoiceSettings) {
        viewModelScope.launch { store.setMeta("prefs.voice", json.encodeToString(next)) }
    }
    fun startVoiceListening(onNavigateKey: ((String) -> Unit)? = null) {
        voiceEngine.startListening(voiceSettings.value) { spoken ->
            viewModelScope.launch {
                val res = processVoiceTranscript(spoken)
                if (res is VoiceExecutionResult.Executed && res.navigateTo != null) {
                    onNavigateKey?.invoke(res.navigateTo)
                }
            }
        }
    }
    fun stopVoiceListening() = voiceEngine.stopListening()
    fun speakText(text: String) = voiceEngine.speak(text, voiceSettings.value)
    fun stopSpeaking() = voiceEngine.stopSpeaking()

    suspend fun processVoiceTranscript(transcript: String, confirmed: Boolean = false): VoiceExecutionResult {
        val settings = voiceSettings.value
        val result = nine.runVoiceTranscript(transcript, settings, confirmed, intelligencePrivacy.value)
        when (result) {
            is VoiceExecutionResult.NeedsConfirmation -> {
                _voicePendingConfirmation.value = result.intent to result.prompt
                if (settings.autoSpeakResponses) voiceEngine.speak(result.prompt, settings)
            }
            is VoiceExecutionResult.Executed -> {
                _voicePendingConfirmation.value = null
                if (settings.autoSpeakResponses) voiceEngine.speak(result.spokenMessage, settings)
                syncAchievementsNow()
            }
            is VoiceExecutionResult.Rejected -> {
                _voicePendingConfirmation.value = null
                if (settings.autoSpeakResponses) voiceEngine.speak(result.reason, settings)
            }
        }
        return result
    }

    suspend fun confirmPendingVoiceAction(): VoiceExecutionResult? {
        val pending = _voicePendingConfirmation.value ?: return null
        _voicePendingConfirmation.value = null
        val res = nine.confirmVoiceIntent(pending.first, voiceSettings.value, intelligencePrivacy.value)
        if (res is VoiceExecutionResult.Executed && voiceSettings.value.autoSpeakResponses) {
            voiceEngine.speak(res.spokenMessage, voiceSettings.value)
        }
        return res
    }
    fun cancelPendingVoiceAction() { _voicePendingConfirmation.value = null }
    suspend fun clearVoiceHistory() = repo.clearVoiceHistory()

    // 9.2 Multi-Agent Intelligence
    fun updateAgentPermissions(config: AgentPermissionConfig) {
        viewModelScope.launch { store.setMeta("prefs.agent_permissions", json.encodeToString(config)) }
    }
    fun cancelMultiAgentOrchestration() {
        _agentCancelRequested.value = true
    }

    suspend fun runMultiAgentOrchestration(
        objective: String,
        mode: com.example.lifeos.domain.AgentExecutionMode = com.example.lifeos.domain.AgentExecutionMode.SEQUENTIAL,
    ): ConsolidatedAgentPlan {
        _agentCancelRequested.value = false
        _agentRunning.value = true
        return try {
            val aiWellbeing = if (_healthAiOptIn.value) {
                wellbeingEntries.value
            } else {
                wellbeingEntries.value.filter { it.fields["source"] != "health_checkin" && it.fields["source"] != "health_connect" }
            }
            val plan = nine.runMultiAgentCouncil(
                objective = objective, goals = goals.value, milestones = milestones.value,
                tasks = tasks.value, checkins = checkins.value, habits = habits.value,
                habitLogs = habitLogs.value, focusSessions = focusSessions.value,
                financeEntries = financeEntries.value, wellbeingEntries = aiWellbeing,
                knowledgeNotes = knowledgeNotes.value, careerObjectives = careerObjectives.value,
                skills = skillsInventory.value, roadmaps = learningRoadmaps.value,
                privacy = intelligencePrivacy.value, perms = agentPermissions.value,
                geminiApiKey = secureStorage.getGeminiApiKey(), geminiModel = secureStorage.getGeminiModel(),
                projects = executionProjects.value,
                decisions = decisions.value,
                executionOutcomes = executionOutcomes.value,
                vaultLockEnabled = _appLockEnabled.value,
                automationEmergencyDisabled = automationEmergencyDisabled.value,
                documentsCount = documents.value.size,
                confidentialDocsCount = documents.value.count { it.isConfidential },
                opportunities = opportunities.value,
                experimentsCount = lifeExperiments.value.size,
                activeExperimentsCount = lifeExperiments.value.count { it.status == "ACTIVE" },
                connectedAccountsCount = connectedAccounts.value.size,
                emailsCount = emailMessages.value.size,
                upcomingMeetingsCount = externalCalendarEvents.value.size,
                githubReposCount = devopsGithubRepos.value.size,
                networkAssetsCount = devopsNetworkAssets.value.size,
                deploymentsCount = devopsDeployments.value.size,
                pendingSyncCount = pendingCount.value,
                mode = mode,
                cancelSignal = { _agentCancelRequested.value },
            )
            _latestAgentPlan.value = plan
            plan
        } finally {
            _agentRunning.value = false
            _agentCancelRequested.value = false
        }
    }

    // 9.3 Predictive Life Intelligence
    fun computePredictiveReport(nowMillis: Long = System.currentTimeMillis()): PredictiveReport =
        PredictiveEngine.evaluateAll(
            goals = goals.value, milestones = milestones.value, tasks = tasks.value,
            checkins = checkins.value, habits = habits.value, habitLogs = habitLogs.value,
            focusSessions = focusSessions.value, financeEntries = financeEntries.value,
            wellbeingEntries = wellbeingEntries.value, skills = skillsInventory.value,
            roadmaps = learningRoadmaps.value, careerObjectives = careerObjectives.value,
            dailyCapacityMinutes = schedulePrefs.value.capacityMinutesPerDay(), nowMillis = nowMillis,
            projects = executionProjects.value,
        )

    // 9.4 Personal Knowledge Graph
    fun buildKnowledgeNodes(): List<KnowledgeNode> = KnowledgeGraphEngine.buildAllNodes(
        goals = goals.value, milestones = milestones.value, tasks = tasks.value,
        projects = executionProjects.value, habits = habits.value, books = books,
        notes = knowledgeNotes.value, decisions = decisions.value,
        questionnaireRuns = questionnaireRuns.value, templates = templates,
        skills = skillsInventory.value, roadmaps = learningRoadmaps.value,
        careerObjectives = careerObjectives.value, privacy = intelligencePrivacy.value,
    )
    fun resolveKnowledgeEdges(nodes: List<KnowledgeNode>): List<KnowledgeEdgeView> =
        KnowledgeGraphEngine.resolveEdges(knowledgeEdges.value, nodes)
    suspend fun createKnowledgeEdge(from: KnowledgeNode, to: KnowledgeNode, relation: KnowledgeRelationType, label: String = "", notes: String = "") {
        nine.createKnowledgeEdge(from.id, from.type.key, to.id, to.type.key, relation, label, notes)
    }
    suspend fun updateKnowledgeEdge(edge: KnowledgeEdgeEntity) = repo.saveKnowledgeEdge(edge.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteKnowledgeEdge(id: String) = repo.deleteKnowledgeEdge(id)
    suspend fun summarizeKnowledgeNode(node: KnowledgeNode, related: List<KnowledgeNode>, edges: List<KnowledgeEdgeView>): String =
        nine.summarizeKnowledgeNode(node, related, edges, agentPermissions.value.useGeminiEnrichment, secureStorage.getGeminiApiKey(), secureStorage.getGeminiModel())

    // 9.5 Automation Studio
    suspend fun saveAutomationWorkflow(
        id: String? = null,
        name: String,
        description: String,
        triggerType: AutomationTriggerType,
        conditions: List<AutomationCondition>,
        actions: List<AutomationAction>,
        requireApproval: Boolean,
        cooldownMinutes: Int = 60,
        maxRunsPerDay: Int = 5,
    ) = nine.saveAutomationWorkflow(id, name, description, triggerType, conditions, actions, requireApproval, cooldownMinutes, maxRunsPerDay)

    suspend fun toggleAutomationWorkflow(wf: AutomationWorkflowEntity, enabled: Boolean? = null, userPermitted: Boolean? = null) {
        repo.saveAutomationWorkflow(
            wf.copy(
                enabled = enabled ?: wf.enabled,
                userPermitted = userPermitted ?: wf.userPermitted,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }
    suspend fun deleteAutomationWorkflow(id: String) = repo.deleteAutomationWorkflow(id)
    suspend fun triggerAutomationEvent(event: AutomationTriggerEvent) = automationUseCase.processTriggerEvent(event)
    suspend fun approveAutomationExecution(executionId: String) = automationUseCase.approvePendingExecution(executionId)
    suspend fun rejectAutomationExecution(executionId: String) = automationUseCase.rejectPendingExecution(executionId)
    suspend fun retryDueAutomations(): Int = automationUseCase.processDueRetries()

    // 9.6 Personal Digital Twin
    fun computeTwinBaseline(): TwinAssumptions = DigitalTwinEngine.computeBaselineAssumptions(
        goals = goals.value, tasks = tasks.value, habits = habits.value, habitLogs = habitLogs.value,
        focusSessions = focusSessions.value, financeEntries = financeEntries.value,
        wellbeingEntries = wellbeingEntries.value, skills = skillsInventory.value,
    )
    fun simulateTwinScenario(domain: TwinScenarioDomain, baseline: TwinAssumptions, alternative: TwinAssumptions): TwinSimulationResult =
        DigitalTwinEngine.simulate(
            domain = domain, baseline = baseline, alternative = alternative,
            activeGoalsCount = goals.value.count { it.status == "active" },
            openTasksCount = tasks.value.count { it.status == "not_started" || it.status == "in_progress" },
        )
    suspend fun saveTwinScenario(name: String, domain: TwinScenarioDomain, assumptions: TwinAssumptions, result: TwinSimulationResult) =
        nine.saveTwinScenario(null, name, domain, computeTwinBaseline(), assumptions, result)
    suspend fun deleteTwinScenario(id: String) = repo.deleteDigitalTwinScenario(id)

    // 9.7 Career & Learning Intelligence
    suspend fun saveCareerObjective(item: CareerObjective) { store.put("career_objectives", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteCareerObjective(id: String) = store.remove(id)
    suspend fun saveSkillItem(item: SkillItem) { store.put("skills_inventory", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteSkillItem(id: String) = store.remove(id)
    suspend fun saveLearningRoadmap(item: LearningRoadmap) { store.put("learning_roadmaps", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteLearningRoadmap(id: String) = store.remove(id)
    suspend fun saveCertification(item: CertificationItem) { store.put("certifications", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteCertification(id: String) = store.remove(id)
    suspend fun saveLearningResource(item: LearningResource) { store.put("learning_resources", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteLearningResource(id: String) = store.remove(id)
    suspend fun savePortfolioProject(item: PortfolioProject) { store.put("portfolio_projects", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deletePortfolioProject(id: String) = store.remove(id)
    suspend fun saveInterviewPrep(item: InterviewPrepItem) { store.put("interview_prep", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteInterviewPrep(id: String) = store.remove(id)
    suspend fun saveJobApplication(item: JobApplication) { store.put("job_applications", item.id, item, item.createdAt.takeIf { it > 0L }) }
    suspend fun deleteJobApplication(id: String) = store.remove(id)
    fun analyzeSkillGaps(): List<SkillGapItem> = CareerLearningEngine.analyzeSkillGaps(careerObjectives.value, skillsInventory.value)
    fun computeCareerAnalytics(): CareerLearningAnalytics = CareerLearningEngine.computeAnalytics(
        objectives = careerObjectives.value, skills = skillsInventory.value, roadmaps = learningRoadmaps.value,
        certifications = certifications.value, interviewItems = interviewPrepItems.value, applications = jobApplications.value,
    )
    suspend fun convertCareerObjectiveToProposals(objective: CareerObjective): Int =
        nine.queueCareerProposals(objective, skillsInventory.value)

    // 9.8 Device Integrations & Optional Health Connect
    fun refreshDeviceIntegrations() {
        _deviceSnapshot.value = deviceService.collectSnapshot(voiceEngine.ttsReady.value, deviceIntegrationPrefs.value)
        _healthConnectStatus.value = healthClient.inspectStatus(_healthAiOptIn.value, deviceIntegrationPrefs.value.isEnabled("health_connect"))
    }
    fun setHealthAiOptIn(optIn: Boolean) {
        _healthAiOptIn.value = optIn
        _healthConnectStatus.value = healthClient.inspectStatus(optIn, deviceIntegrationPrefs.value.isEnabled("health_connect"))
        viewModelScope.launch { store.setMeta("prefs.health_ai_opt_in", optIn.toString()) }
        showMessage(if (optIn) "Health metrics AI opt-in enabled." else "Health metrics kept local-only.")
    }
    fun logLocalHealthCheckin(sleepHours: Double?, activityMinutes: Int?, exerciseNote: String) {
        viewModelScope.launch {
            val cleanNote = exerciseNote.trim()
            val fields = buildMap {
                put("title", "Health Check-In (${todayDateKey()})")
                put("source", "health_checkin")
                if (sleepHours != null) put("sleep", sleepHours.toString())
                if (activityMinutes != null) put("activityMinutes", activityMinutes.toString())
                if (cleanNote.isNotEmpty()) put("movement", cleanNote)
                put("note", listOfNotNull(sleepHours?.let { "Sleep ${it}h" }, activityMinutes?.let { "Activity ${it}m" }, cleanNote.takeIf { it.isNotEmpty() }).joinToString(" · "))
            }
            val rec = FeatureRecord(id = UUID.randomUUID().toString(), fields = fields, status = "Logged")
            store.put("wellbeing_checkins", rec.id, rec)
            showMessage("Logged health check-in locally.")
        }
    }
    fun saveLocationReminderRules(rules: List<LocationReminderRule>) {
        viewModelScope.launch { store.setMeta("prefs.location_rules", json.encodeToString(rules)) }
    }

    // 9.9 Achievements & Accountability
    fun evaluateAchievementsDashboard(): AchievementDashboardState = AchievementEngine.evaluate(
        goals = goals.value, milestones = milestones.value, tasks = tasks.value,
        habits = habits.value, habitLogs = habitLogs.value, focusSessions = focusSessions.value,
        existingUnlocked = unlockedAchievements.value,
    ).dashboard
    private fun syncAchievementsNow() {
        viewModelScope.launch {
            nine.syncAndEvaluateAchievements(goals.value, milestones.value, tasks.value, habits.value, habitLogs.value, focusSessions.value)
        }
    }

    // 9.10 Self-Diagnostics & System Health
    suspend fun runSystemHealthCheck(probeRemote: Boolean = false): SystemHealthDashboard {
        val res = diagnosticsUseCase.runFullHealthCheck(probeRemote)
        _healthDashboard.value = res
        _performanceTelemetry.value = xDelegate.collectPerformanceTelemetry()
        return res
    }
    suspend fun runHealthRecovery(checkId: String): String {
        val msg = nine.runRecoveryAction(checkId)
        _healthDashboard.value = diagnosticsUseCase.runFullHealthCheck(false)
        _performanceTelemetry.value = xDelegate.collectPerformanceTelemetry()
        showMessage(msg)
        return msg
    }
    fun exportDiagnosticsJson(): String {
        val cur = _healthDashboard.value ?: return "{}"
        return diagnosticsUseCase.exportDiagnosticsJson(cur)
    }

    // ===================== LIFEOS 10.0 ACTIONS =====================

    suspend fun saveAiPlatformPrefs(prefs: AiPlatformPrefs) = ten.saveAiPlatformPrefs(prefs)
    suspend fun setActiveAiProvider(providerId: String) {
        val cur = aiPlatformPrefs.value
        val updated = cur.copy(
            activeProviderId = providerId,
            providers = cur.providers.map { if (it.id == providerId) it.copy(enabled = true) else it },
        )
        ten.saveAiPlatformPrefs(updated)
    }
    fun saveCustomProviderApiKey(providerId: String, raw: String): Result<String> =
        secureStorage.saveProviderApiKey(providerId, raw)
    suspend fun testAiProvider(config: AiProviderConfig): AiProviderTestResult = ten.testProviderConnection(config)
    suspend fun addAiMemory(content: String, category: String = "preference", tags: String = "", importance: Int = 3, privacySensitive: Boolean = false) =
        ten.saveAiMemory(content, category, tags, importance, privacySensitive)
    suspend fun deleteAiMemory(id: String) = ten.deleteAiMemory(id)
    suspend fun clearAiUsageLogs() = ten.clearAiUsageLogs()

    suspend fun executeUniversalTool(request: UniversalToolRequest): UniversalToolOutcome =
        ten.executeUniversalTool(request, intelligencePrivacy.value, agentPermissions.value, autonomyState.value)
    suspend fun cancelUniversalTool(executionId: String): Boolean = ten.cancelUniversalTool(executionId)

    suspend fun dryRunAutomationWorkflow(wf: AutomationWorkflowEntity): AutomationDryRunResult =
        ten.dryRunAutomationWorkflow(wf)
    suspend fun cancelAutomationExecution(executionId: String): Boolean = ten.cancelAutomationExecution(executionId)
    suspend fun setAutomationEmergencyDisabled(disabled: Boolean) = ten.setAutomationEmergencyDisabled(disabled)

    fun computePersonalPerformanceReport(periodDays: Int = 7, nowMillis: Long = System.currentTimeMillis()): PersonalPerformanceReport =
        ten.buildPerformanceReport(
            periodDays = periodDays,
            goals = goals.value,
            milestones = milestones.value,
            tasks = tasks.value,
            checkins = checkins.value,
            habits = habits.value,
            habitLogs = habitLogs.value,
            focusSessions = focusSessions.value,
            financeEntries = financeEntries.value,
            wellbeingEntries = wellbeingEntries.value,
            reflections = dailyReflections.value,
            skills = skillsInventory.value,
            roadmaps = learningRoadmaps.value,
            careerObjectives = careerObjectives.value,
            dailyCapacityMinutes = schedulePrefs.value.capacityMinutesPerDay(),
            nowMillis = nowMillis,
            projects = executionProjects.value,
        )

    suspend fun autoLinkCareerKnowledgeGraph(): Int =
        ten.autoLinkCareerKnowledgeGraph(careerObjectives.value, skillsInventory.value, learningRoadmaps.value, goals.value)
    fun detectKnowledgeDuplicates(nodes: List<KnowledgeNode>): List<DuplicateCandidate> =
        ten.detectKnowledgeDuplicates(nodes)

    fun toggleCommandCenterWidget(widgetId: CommandCenterWidgetId) {
        val cur = commandCenterLayout.value
        val nextHidden = if (widgetId in cur.hiddenWidgets) cur.hiddenWidgets - widgetId else cur.hiddenWidgets + widgetId
        viewModelScope.launch { ten.saveCommandCenterLayout(cur.copy(hiddenWidgets = nextHidden)) }
    }
    fun moveCommandCenterWidget(widgetId: CommandCenterWidgetId, up: Boolean) {
        val curList = (commandCenterLayout.value.orderedWidgets + CommandCenterWidgetId.entries.filter { it !in commandCenterLayout.value.orderedWidgets }).toMutableList()
        val idx = curList.indexOf(widgetId)
        if (idx < 0) return
        val targetIdx = if (up) idx - 1 else idx + 1
        if (targetIdx !in curList.indices) return
        val tmp = curList[idx]
        curList[idx] = curList[targetIdx]
        curList[targetIdx] = tmp
        viewModelScope.launch { ten.saveCommandCenterLayout(commandCenterLayout.value.copy(orderedWidgets = curList)) }
    }
    fun setMeasuredBadgesVisible(show: Boolean) {
        viewModelScope.launch { ten.saveCommandCenterLayout(commandCenterLayout.value.copy(showMeasuredVsEstimateBadges = show)) }
    }

    fun setSyncConflictStrategy(strategy: ConflictStrategy) {
        viewModelScope.launch { store.setMeta(LifeosTenDelegate.SYNC_CONFLICT_STRATEGY_META, strategy.name) }
    }
    suspend fun exportEncryptedBackup(passphrase: String): Result<String> = ten.exportEncryptedBackup(passphrase)
    fun isEncryptedBackupPayload(raw: String): Boolean = BackupCrypto.isEncryptedBackup(raw)
    fun decryptAndValidateBackup(rawPayload: String, passphrase: String?): Pair<String?, BackupValidationReport> =
        ten.decryptAndValidateBackup(rawPayload, passphrase)
    suspend fun importMaybeEncryptedBackup(rawPayload: String, passphrase: String?, strategy: ConflictStrategy = ConflictStrategy.NEWEST_WINS): Result<Int> =
        ten.importMaybeEncryptedBackup(rawPayload, passphrase, strategy)
    fun refreshOfflineQueueCount() { _offlineQueueCount.value = apiClient.pendingQueueSize() }

    suspend fun secureWipeAllData() {
        ten.secureWipeAllData()
        _hasGeminiKey.value = false
        _geminiKeyMasked.value = "Not set"
        _sessionEmail.value = ""
        _appLockEnabled.value = false
        _isLocked.value = false
        _aiConsent.value = false
        _autoBackupSnapshots.value = emptyList()
        _offlineQueueCount.value = 0
        showMessage("All local LIFEOS data, keys, and backups securely wiped.")
    }

    // ===================== LIFEOS X ACTIONS =====================

    fun setAutonomyLevel(level: AutonomyLevel) {
        viewModelScope.launch { xDelegate.updateAutonomyLevel(autonomyState.value, level) }
    }
    fun setAutonomyGlobalPause(paused: Boolean) {
        viewModelScope.launch { xDelegate.saveAutonomyState(autonomyState.value.copy(globalPaused = paused)) }
    }
    fun setAutonomyEmergencyStop(stopped: Boolean) {
        viewModelScope.launch { xDelegate.saveAutonomyState(autonomyState.value.copy(emergencyStopped = stopped)) }
    }

    fun setDeviceAdapterEnabled(adapterId: String, enabled: Boolean) {
        viewModelScope.launch {
            val next = deviceIntegrationPrefs.value.copy(
                enabledAdapters = deviceIntegrationPrefs.value.enabledAdapters + (adapterId to enabled),
            )
            xDelegate.saveDeviceIntegrationPrefs(next)
            _deviceSnapshot.value = deviceService.collectSnapshot(voiceEngine.ttsReady.value, next)
        }
    }

    suspend fun addTieredAiMemory(
        content: String,
        category: String = "preference",
        tier: MemoryTier = MemoryTier.PREFERENCE,
        tags: String = "",
        importance: Int = 3,
        privacySensitive: Boolean = false,
    ) = xDelegate.saveTieredMemory(content, category, tier, tags, importance, privacySensitive)

    suspend fun consolidateAiMemories(): Int {
        val merged = xDelegate.consolidateAiMemories()
        showMessage(if (merged > 0) "Consolidated $merged duplicate/related AI memory group(s)." else "No duplicate memories ready to consolidate.")
        return merged
    }

    suspend fun correctAiMemory(existing: AiMemoryEntity, newContent: String, newTier: MemoryTier? = null, newImportance: Int? = null) =
        xDelegate.correctAiMemory(existing, newContent, newTier, newImportance)

    fun refreshReasoningTrace(objective: String = "Personal Operating Plan"): ReasoningTrace {
        val trace = xDelegate.buildReasoningTrace(
            objective = objective,
            goals = goals.value,
            tasks = tasks.value,
            habits = habits.value,
            habitLogs = habitLogs.value,
            wellbeingEntries = wellbeingEntries.value,
            financeEntries = financeEntries.value,
            outcomes = executionOutcomes.value,
            autonomyState = autonomyState.value,
            dailyCapacityMinutes = schedulePrefs.value.capacityMinutesPerDay(),
        )
        _lastReasoningTrace.value = trace
        return trace
    }

    fun summarizeOutcomeLearning(): OutcomeLearningSummary =
        xDelegate.summarizeOutcomes(executionOutcomes.value)

    suspend fun recordExecutionOutcome(sourceType: String, domain: String, actionTitle: String, actualOutcome: String, reflectionNote: String = "") =
        xDelegate.recordExecutionOutcome(sourceType = sourceType, domain = domain, actionTitle = actionTitle, actualOutcome = actualOutcome, reflectionNote = reflectionNote)

    fun computeFinancialIntelligence(): FinanceHealthReport =
        xDelegate.analyzeFinance(financeEntries.value, financeBudgets.value, financeSavings.value, financeDebts.value, financeRecurring.value)

    suspend fun saveFinanceBudget(category: String, limitAmount: Double) {
        xDelegate.saveFinanceSubRecord("finance_budgets", mapOf("category" to category.trim(), "limit" to limitAmount.toString()), "Active")
    }
    suspend fun saveFinanceSavingsGoal(title: String, targetAmount: Double, currentAmount: Double) {
        xDelegate.saveFinanceSubRecord("finance_savings", mapOf("title" to title.trim(), "target" to targetAmount.toString(), "current" to currentAmount.toString()), "Active")
    }
    suspend fun saveFinanceDebt(title: String, balance: Double, aprPct: Double, monthlyPayment: Double) {
        xDelegate.saveFinanceSubRecord("finance_debts", mapOf("title" to title.trim(), "balance" to balance.toString(), "apr" to aprPct.toString(), "monthly_payment" to monthlyPayment.toString()), "Active")
    }
    suspend fun saveFinanceRecurring(title: String, amount: Double, cadence: String = "Monthly") {
        xDelegate.saveFinanceSubRecord("finance_recurring", mapOf("title" to title.trim(), "amount" to amount.toString(), "cadence" to cadence), "Active")
    }

    fun simulateTwinScenarioPack(domain: TwinScenarioDomain, baseline: TwinAssumptions, userDefined: TwinAssumptions): TwinScenarioPack =
        xDelegate.simulateTwinScenarioPack(
            domain = domain,
            baseline = baseline,
            userDefined = userDefined,
            activeGoalsCount = goals.value.count { it.status == "active" },
            openTasksCount = tasks.value.count { it.status == "not_started" || it.status == "in_progress" },
        )

    // ===================== LIFEOS X EXPERIENCE, ENGAGEMENT & SAFE EVOLUTION =====================

    fun isFeatureEnabled(flag: LifeXFeatureFlag): Boolean = featureFlagsX.value.isEnabled(flag)

    suspend fun toggleFeatureFlag(flag: LifeXFeatureFlag, enabled: Boolean) {
        val next = xDelegate.toggleFeatureFlag(featureFlagsX.value, flag, enabled)
        showMessage("${flag.title} ${if (enabled) "enabled" else "safely disabled"} (checkpoint saved).")
        if (next.disabledFlags.isEmpty()) syncHomeWidgetSnapshot()
    }

    suspend fun saveRollbackCheckpoint(label: String) {
        xDelegate.saveRollbackCheckpoint(label.ifBlank { "Manual Checkpoint" }, featureFlagsX.value)
        showMessage("Rollback checkpoint saved.")
    }

    suspend fun restoreLatestRollbackCheckpoint(): RollbackCheckpoint? {
        val cp = xDelegate.restoreLatestRollbackCheckpoint()
        showMessage(if (cp != null) "Rolled back configuration to '${cp.label}'." else "No rollback checkpoint found.")
        return cp
    }

    fun buildPersonalUniverse(nowMillis: Long = System.currentTimeMillis()): PersonalUniverseSnapshot =
        PersonalUniverseEngine.buildUniverse(
            goals = goals.value,
            tasks = tasks.value,
            habits = habits.value,
            habitLogs = habitLogs.value,
            focusSessions = focusSessions.value,
            financeEntries = financeEntries.value,
            wealthMissions = wealthMissions.value,
            wellbeingEntries = wellbeingEntries.value,
            skills = skillsInventory.value,
            skillProgress = skillNodeProgress.value,
            roadmaps = learningRoadmaps.value,
            careerObjectives = careerObjectives.value,
            decisions = decisions.value,
            knowledgeNotes = knowledgeNotes.value,
            researchTopics = researchTopics.value,
            bookProgressCount = bookProgressList.value.size,
            nowMillis = nowMillis,
        )

    fun analyzeEnergyRecovery(nowMillis: Long = System.currentTimeMillis()): EnergyRecoveryReport =
        LifeRpgAndRecoveryEngine.analyzeEnergyRecovery(
            tasks = tasks.value,
            focusSessions = focusSessions.value,
            wellbeingEntries = wellbeingEntries.value,
            reflections = dailyReflections.value,
            nowMillis = nowMillis,
        )

    fun computeLifeRpgProfile(nowMillis: Long = System.currentTimeMillis()): LifeRpgProfile =
        LifeRpgAndRecoveryEngine.buildLifeRpgProfile(
            goals = goals.value,
            milestones = milestones.value,
            tasks = tasks.value,
            habits = habits.value,
            habitLogs = habitLogs.value,
            focusSessions = focusSessions.value,
            financeEntries = financeEntries.value,
            wealthMissions = wealthMissions.value,
            skillProgress = skillNodeProgress.value,
            missionClaims = missionClaims.value,
            wellbeingEntries = wellbeingEntries.value,
            reflections = dailyReflections.value,
            nowMillis = nowMillis,
        )

    suspend fun claimDailyMission(mission: DailyMission) {
        if (xDelegate.claimDailyMission(mission)) {
            showMessage("Mission claimed: +${mission.xpReward} XP")
            syncAchievementsNow()
        }
    }

    suspend fun submitSkillAssessment(
        node: SkillTreeNode,
        selectedAnswers: Map<String, Int>,
        labSubmission: String,
    ): SkillAssessmentOutcome {
        val outcome = xDelegate.submitSkillAssessment(
            node = node,
            selectedAnswers = selectedAnswers,
            labSubmission = labSubmission,
            existingProgress = skillNodeProgress.value,
            existingSkills = skillsInventory.value,
            existingRoadmaps = learningRoadmaps.value,
        )
        showMessage(outcome.summary)
        if (outcome.passedNow) syncAchievementsNow()
        return outcome
    }

    fun discoverCrossRecordInsights(): List<DiscoveryConnection> =
        DiscoveryAndTimelineEngine.discoverRelationships(
            goals = goals.value,
            tasks = tasks.value,
            notes = knowledgeNotes.value,
            decisions = decisions.value,
            researchTopics = researchTopics.value,
            researchDiscoveries = researchDiscoveries.value,
            books = books,
            existingEdges = knowledgeEdges.value,
        )

    fun buildLifeTimeline(horizon: TimelineHorizon, nowMillis: Long = System.currentTimeMillis()): List<LifeTimelineEvent> =
        DiscoveryAndTimelineEngine.buildTimeline(
            horizon = horizon,
            goals = goals.value,
            milestones = milestones.value,
            tasks = tasks.value,
            habits = habits.value,
            habitLogs = habitLogs.value,
            focusSessions = focusSessions.value,
            financeEntries = financeEntries.value,
            decisions = decisions.value,
            skillProgress = skillNodeProgress.value,
            achievements = unlockedAchievements.value,
            nowMillis = nowMillis,
        )

    fun evaluateDecisionArena(decision: DecisionRecord): List<DecisionArenaOutcome> =
        WealthAndDecisionArenaEngine.evaluateDecisionArena(decision)

    suspend fun saveFocusRoomConfig(config: FocusRoomConfig) {
        xDelegate.saveFocusRoomConfig(config)
    }

    suspend fun saveResearchTopic(topic: String, domain: String, linkedGoalId: String?, priority: String = "medium"): String {
        val item = ResearchTopic(
            id = UUID.randomUUID().toString(),
            topic = topic.trim(),
            domain = domain.trim().ifBlank { "General" },
            linkedGoalId = linkedGoalId?.takeIf { it.isNotBlank() },
            priority = priority,
        )
        xDelegate.saveResearchTopic(item)
        return item.id
    }

    suspend fun deleteResearchTopic(id: String) = xDelegate.deleteResearchTopic(id)

    suspend fun addResearchDiscovery(topicId: String, title: String, keyTakeaway: String, sourceNote: String = "") {
        val disc = ResearchDiscovery(
            id = UUID.randomUUID().toString(),
            topicId = topicId,
            title = title.trim(),
            sourceNote = sourceNote.trim(),
            keyTakeaway = keyTakeaway.trim(),
        )
        xDelegate.saveResearchDiscovery(disc, researchTopics.value)
        showMessage("Saved research finding '${disc.title}'.")
    }

    suspend fun saveWealthMission(title: String, kind: String, targetAmount: Double, currentAmount: Double, monthlyContribution: Double) {
        val m = WealthMissionItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            kind = kind,
            targetAmount = targetAmount.coerceAtLeast(1.0),
            currentAmount = currentAmount.coerceAtLeast(0.0),
            monthlyContribution = monthlyContribution.coerceAtLeast(0.0),
        )
        xDelegate.saveWealthMission(m)
        showMessage("Wealth mission '${m.title}' saved.")
    }

    suspend fun contributeWealthMission(mission: WealthMissionItem, addAmount: Double) {
        val updated = mission.copy(currentAmount = (mission.currentAmount + addAmount).coerceAtLeast(0.0))
        xDelegate.saveWealthMission(updated)
    }

    suspend fun deleteWealthMission(id: String) = xDelegate.deleteWealthMission(id)

    suspend fun installMarketplaceWorkflow(template: AutomationTemplateItem): String {
        val id = xDelegate.installMarketplaceWorkflow(template)
        showMessage("Installed automation '${template.title}'.")
        return id
    }

    suspend fun importPortableFile(rawContent: String, fileNameHint: String): Result<PortableImportBundle> {
        xDelegate.saveRollbackCheckpoint("Before importing $fileNameHint", featureFlagsX.value)
        val res = xDelegate.importPortableData(rawContent, fileNameHint)
        res.onSuccess { showMessage(it.summary) }
            .onFailure { showMessage(it.message ?: "Import failed safely.") }
        return res
    }

    fun syncHomeWidgetSnapshot() {
        val topTask = rankOpenTasks(tasks.value).firstOrNull()?.title ?: "All caught up — set today's top mission"
        val today = todayDateKey()
        val doneToday = tasks.value.count { it.status == "completed" && it.completedAt != null && dateKeyFromMillis(it.completedAt) == today }
        val activeHabits = habits.value.count { it.active && !isHabitDelayed(it, today) }
        val doneHabits = habitLogs.value.count { it.dateKey == today }
        val score = computeDailyVictoryScore(doneToday, doneHabits, activeHabits, 0, 0).scorePercent
        LifeosMissionWidgetProvider.syncSnapshot(getApplication(), score, topTask)
    }

    // ===================== INTEGRATIONS, LIBRARY DISCOVERY, TIME BLOCKS & CLOUD SECURITY =====================

    fun prepareIntegrationPkce(
        provider: IntegrationProvider,
        email: String,
        clientId: String,
        displayName: String = "",
    ): PkceOAuthSession = integrations.preparePkceConnect(provider, email, clientId, displayName)

    suspend fun completeIntegrationPkce(authCode: String, state: String? = null): Result<ConnectedAccountRecord> =
        integrations.completePkceAuthorization(authCode, state)
            .onSuccess { showMessage("Connected ${it.provider.label} (${it.email}).") }
            .onFailure { showMessage(it.message ?: "OAuth authorization failed.") }

    suspend fun connectIntegrationWithToken(
        provider: IntegrationProvider,
        email: String,
        accessToken: String,
        refreshToken: String = "",
        selectedFolders: List<String> = listOf("INBOX"),
        syncIntervalMinutes: Int = 30,
    ): Result<ConnectedAccountRecord> =
        integrations.connectWithToken(provider, email, accessToken, refreshToken, selectedFolders, syncIntervalMinutes)
            .onSuccess { showMessage("Connected ${it.provider.label} (${it.email}).") }
            .onFailure { showMessage(it.message ?: "Failed to connect account.") }

    suspend fun syncConnectedAccount(acc: ConnectedAccountRecord): IntegrationSyncLog =
        integrations.syncAccount(acc).also { showMessage(it.message) }

    suspend fun syncAllConnectedAccounts(): Int {
        val active = connectedAccounts.value.filter { it.status == "CONNECTED" && it.syncEnabled }
        if (active.isEmpty()) {
            showMessage("No active connected accounts to sync.")
            return 0
        }
        var newTotal = 0
        active.forEach { acc -> newTotal += integrations.syncAccount(acc).newCount }
        showMessage("Synced ${active.size} account(s): $newTotal new item(s).")
        return newTotal
    }

    suspend fun revokeConnectedAccount(acc: ConnectedAccountRecord) {
        integrations.revokeAndDisconnect(acc)
        showMessage("Revoked ${acc.provider.label} (${acc.email}).")
    }

    suspend fun deleteConnectedAccount(acc: ConnectedAccountRecord) {
        integrations.deleteConnectedAccount(acc)
        showMessage("Removed ${acc.email}.")
    }

    suspend fun ingestEmailForTriage(sender: String, subject: String, body: String): EmailMessageRecord =
        integrations.ingestManualEmailForTriage(sender, subject, body)
            .also { showMessage("Triaged '${it.subject}' (${it.category}, score ${it.importanceScore}).") }

    suspend fun convertEmailToTask(msg: EmailMessageRecord): TaskItem =
        integrations.convertEmailToTask(msg)
            .also { showMessage("Created Planner task '${it.title}'.") }

    suspend fun convertEmailToCalendarEvent(msg: EmailMessageRecord): ExternalCalendarEvent =
        integrations.convertEmailToCalendarEvent(msg)
            .also { showMessage("Added event '${it.title}' on ${it.dateKey}.") }

    suspend fun archiveEmailMessage(msg: EmailMessageRecord) {
        integrations.archiveEmail(msg)
        showMessage("Archived message.")
    }

    suspend fun saveIntegrationEmailDraft(
        accountId: String,
        toEmail: String,
        subject: String,
        body: String,
        replyToMessageId: String? = null,
    ): EmailDraftRecord =
        integrations.saveEmailDraft(accountId, toEmail, subject, body, replyToMessageId)
            .also { showMessage("Saved email draft.") }

    suspend fun sendEmailConfirmed(
        account: ConnectedAccountRecord,
        toEmail: String,
        subject: String,
        body: String,
        replyToMessageId: String?,
        explicitUserConfirmation: Boolean,
    ): Result<String> =
        integrations.sendEmailWithConfirmation(account, toEmail, subject, body, replyToMessageId, explicitUserConfirmation)
            .onSuccess { showMessage(it) }
            .onFailure { showMessage(it.message ?: "Email send failed.") }

    suspend fun searchBooksOnline(query: String): Result<List<Book>> = bookDiscoveryClient.searchOnline(query)

    suspend fun saveDiscoveredBook(book: Book) {
        store.put("custom_books", book.id, book)
        showMessage("Saved '${book.title}' to LIFEOS Library.")
    }

    suspend fun saveTimeBlock(
        title: String,
        dateKey: String,
        startHour: Int,
        durationMinutes: Int = 90,
        linkedTaskId: String? = null,
        linkedGoalId: String? = null,
        isUltradian90m: Boolean = durationMinutes == 90,
    ): TimeBlockRecord =
        integrations.saveTimeBlock(title, dateKey, startHour, durationMinutes, linkedTaskId, linkedGoalId, isUltradian90m)
            .also { showMessage("Scheduled ${it.durationMinutes}m block on ${it.dateKey}.") }

    suspend fun completeTimeBlock(block: TimeBlockRecord, actualMinutes: Int) {
        integrations.completeTimeBlock(block, actualMinutes)
        showMessage("Completed '${block.title}' (${actualMinutes}m logged).")
    }

    suspend fun deleteTimeBlock(id: String) = integrations.deleteTimeBlock(id)

    suspend fun saveSavedSearch(label: String, query: String, sourceFilter: String, selectedTag: String?) {
        val rec = FeatureRecord(
            id = UUID.randomUUID().toString(),
            fields = buildMap {
                put("label", label.trim().ifBlank { query.trim().ifBlank { "All Records" } })
                put("query", query.trim())
                put("source", sourceFilter)
                if (!selectedTag.isNullOrBlank()) put("tag", selectedTag)
            },
            status = "Saved",
        )
        store.put("saved_searches", rec.id, rec)
        showMessage("Saved search '${rec.fields["label"]}'.")
    }

    suspend fun deleteSavedSearch(id: String) = store.remove(id)

    suspend fun fetchCloudSessions(): Result<List<CloudSessionInfo>> = apiClient.listActiveSessions()

    suspend fun revokeCloudSession(sessionId: String): Result<Unit> =
        apiClient.revokeSession(sessionId).onSuccess { showMessage("Revoked session.") }

    suspend fun deleteCloudAccount(): Result<Unit> =
        apiClient.deleteCloudAccount().onSuccess {
            _sessionEmail.value = ""
            _lastSyncSummary.value = null
            showMessage("Cloud account deleted. Local SQLite data remains intact on this device.")
        }

    // ===================== DEVELOPER & IT OPERATIONS CENTER =====================

    fun saveDevOpsSecret(scopeKey: String, rawToken: String) {
        secureStorage.saveDevOpsToken(scopeKey, rawToken)
            .onSuccess { showMessage("Saved encrypted DevOps secret ($scopeKey).") }
            .onFailure { showMessage(it.message ?: "Failed to store secret.") }
    }

    suspend fun syncDevOpsGitHubRepo(fullName: String): Result<com.example.lifeos.domain.devops.GitHubRepoRecord> =
        devops.syncGitHubRepo(fullName)
            .onSuccess { showMessage("Synced ${it.fullName} (CI ${it.ciStatus}, health ${it.healthScore}).") }
            .onFailure { showMessage(it.message ?: "GitHub sync failed.") }

    suspend fun searchDevOpsGitHubRepos(query: String): Result<List<com.example.lifeos.domain.devops.GitHubRepoRecord>> =
        devops.searchGitHubRepos(query)
            .onFailure { showMessage(it.message ?: "GitHub search failed.") }

    suspend fun saveDevOpsApiRequest(item: com.example.lifeos.domain.devops.ApiRequestItem): com.example.lifeos.domain.devops.ApiRequestItem =
        devops.saveApiRequest(item)

    suspend fun runDevOpsApiRequest(item: com.example.lifeos.domain.devops.ApiRequestItem): Result<com.example.lifeos.domain.devops.ApiRequestItem> =
        devops.runApiRequest(item)
            .onSuccess { showMessage("${it.method} -> HTTP ${it.lastStatus ?: "?"} (${it.lastLatencyMs}ms)") }
            .onFailure { showMessage(it.message ?: "API execution failed.") }

    suspend fun saveDevOpsApiEnvVar(envName: String, key: String, value: String, isSecret: Boolean): Result<com.example.lifeos.domain.devops.ApiEnvVariable> =
        devops.saveApiEnvVar(envName, key, value, isSecret)
            .onSuccess { showMessage("Saved env var ${it.key}.") }
            .onFailure { showMessage(it.message ?: "Failed to save env var.") }

    suspend fun addDevOpsVlanPlan(vlanId: Int, name: String, cidr: String, gateway: String, purpose: String) =
        devops.addVlanPlan(vlanId, name, cidr, gateway, purpose)
            .onSuccess { showMessage("Added VLAN ${it.vlanId} (${it.name}).") }
            .onFailure { showMessage(it.message ?: "Invalid VLAN plan.") }

    suspend fun addDevOpsNetworkAsset(hostname: String, ip: String, iface: String, vlanId: Int?, role: String, routeNote: String) =
        devops.addNetworkAsset(hostname, ip, iface, vlanId, role, routeNote)
            .onSuccess { showMessage("Added IPAM asset ${it.hostname}.") }
            .onFailure { showMessage(it.message ?: "Invalid asset.") }

    suspend fun proposeDevOpsNetworkChange(title: String, targetDevice: String, diffNote: String, rollbackPlan: String) =
        devops.proposeNetworkChange(title, targetDevice, diffNote, rollbackPlan)

    suspend fun approveDevOpsNetworkChange(change: com.example.lifeos.domain.devops.NetworkChangeRecord) =
        devops.approveAndApplyNetworkChange(change, explicitApproval = true)
            .onSuccess { showMessage("Approved & applied '${it.title}'.") }
            .onFailure { showMessage(it.message ?: "Approval required.") }

    suspend fun saveDevOpsServerHost(name: String, host: String, port: Int, probeType: String, gatewayUrl: String, osAndRole: String, maintWindow: String) =
        devops.saveServerHost(name, host, port, probeType, gatewayUrl, osAndRole, maintWindow)
            .onSuccess { showMessage("Added host ${it.name} (read-only default).") }
            .onFailure { showMessage(it.message ?: "Invalid host.") }

    suspend fun probeDevOpsServerHost(server: com.example.lifeos.domain.devops.ServerHostRecord) {
        val updated = devops.probeHost(server)
        showMessage("${updated.name}: ${if (updated.lastReachable == true) "UP" else "DOWN"} (${updated.lastLatencyMs ?: 0}ms)")
    }

    suspend fun addDevOpsSecOpsItem(title: String, category: String, severity: String, asset: String, cve: String, plan: String) =
        devops.addSecurityOpsItem(title, category, severity, asset, cve, plan)
            .onSuccess { showMessage("Logged ${it.severity} security item.") }
            .onFailure { showMessage(it.message ?: "Invalid security item.") }

    suspend fun advanceDevOpsSecOpsStatus(item: com.example.lifeos.domain.devops.SecurityOpsItem, nextStatus: String) {
        devops.advanceSecOpsStatus(item, nextStatus)
        showMessage("Updated '${item.title}' -> $nextStatus.")
    }

    suspend fun createDevOpsDeployment(service: String, version: String, env: String, commitSha: String, rollbackTag: String) =
        devops.createDeploymentProposal(service, version, env, commitSha, rollbackTag)
            .onSuccess { showMessage("Queued release ${it.serviceName} ${it.versionTag} for approval.") }
            .onFailure { showMessage(it.message ?: "Invalid deployment proposal.") }

    suspend fun transitionDevOpsDeployment(dep: com.example.lifeos.domain.devops.DeploymentRecord, targetStatus: String, explicitApproval: Boolean) =
        devops.transitionDeployment(dep, targetStatus, explicitApproval)
            .onSuccess { showMessage("${it.serviceName} ${it.versionTag} -> ${it.status}.") }
            .onFailure { showMessage(it.message ?: "Approval required.") }

    suspend fun deleteDevOpsRecord(id: String) = devops.removeRecord(id)

    // ===================== DOCUMENT INTELLIGENCE STUDIO =====================

    suspend fun importDocumentFromUri(uri: android.net.Uri, isConfidential: Boolean = false): Result<com.example.lifeos.domain.docs.DocumentRecord> =
        docsDelegate.importDocumentFromUri(uri, isConfidential)
            .onSuccess { showMessage("Imported '${it.title}' (${it.format.label}).") }
            .onFailure { showMessage(it.message ?: "Failed to import document.") }

    suspend fun createWrittenDocument(
        title: String,
        template: com.example.lifeos.domain.docs.WritingTemplateType? = null,
        initialContent: String? = null,
        isConfidential: Boolean = false,
    ): com.example.lifeos.domain.docs.DocumentRecord =
        docsDelegate.createWrittenDocument(title, template, initialContent, isConfidential)
            .also { showMessage("Saved document '${it.title}'.") }

    suspend fun saveDocumentRevision(
        doc: com.example.lifeos.domain.docs.DocumentRecord,
        newTitle: String,
        newContent: String,
        changeSummary: String,
        isConfidential: Boolean,
    ): com.example.lifeos.domain.docs.DocumentRecord =
        docsDelegate.saveDocumentRevision(doc, newTitle, newContent, changeSummary, isConfidential)
            .also { showMessage("Saved revision v${it.versions.size} of '${it.title}'.") }

    suspend fun saveDocumentToSecondBrain(doc: com.example.lifeos.domain.docs.DocumentRecord): Result<String> =
        docsDelegate.saveDocumentToSecondBrain(doc)
            .onSuccess { showMessage("Saved summary note to Second Brain.") }
            .onFailure { showMessage(it.message ?: "Export blocked.") }

    suspend fun deleteDocument(id: String) {
        docsDelegate.deleteDocument(id)
        showMessage("Deleted document.")
    }

    // ===================== OPPORTUNITY INTELLIGENCE =====================

    suspend fun syncLiveOpportunities(query: String): Result<Int> {
        val res = opportunityClient.fetchLiveOpportunities(query)
        return res.map { fetched ->
            val existing = store.list<com.example.lifeos.domain.opportunities.OpportunityRecord>("opportunities")
            val deduped = com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine.deduplicate(existing, fetched)
            deduped.forEach { raw ->
                val scored = com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine.evaluateFit(
                    raw,
                    skillsInventory.value,
                    careerObjectives.value,
                )
                store.put("opportunities", scored.id, scored, scored.createdAt)
            }
            showMessage("Discovered ${deduped.size} new verified opportunities (${fetched.size - deduped.size} duplicates skipped).")
            deduped.size
        }.onFailure {
            showMessage(it.message ?: "Opportunity discovery feed unavailable.")
        }
    }

    suspend fun addManualOpportunity(
        title: String,
        organization: String,
        category: com.example.lifeos.domain.opportunities.OpportunityCategory,
        deadlineDate: String? = null,
        requiredSkills: List<String> = emptyList(),
    ): com.example.lifeos.domain.opportunities.OpportunityRecord {
        val raw = com.example.lifeos.domain.opportunities.OpportunityRecord(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            organization = organization.trim(),
            category = category,
            deadlineDate = deadlineDate,
            requiredSkills = requiredSkills,
        )
        val scored = com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine.evaluateFit(
            raw,
            skillsInventory.value,
            careerObjectives.value,
        )
        store.put("opportunities", scored.id, scored, scored.createdAt)
        showMessage("Added '${scored.title}' (${scored.fitScore}% skill fit).")
        return scored
    }

    suspend fun rescoreAllOpportunities() {
        val list = store.list<com.example.lifeos.domain.opportunities.OpportunityRecord>("opportunities")
        list.forEach { opp ->
            val scored = com.example.lifeos.domain.opportunities.OpportunityIntelligenceEngine.evaluateFit(
                opp,
                skillsInventory.value,
                careerObjectives.value,
            )
            store.put("opportunities", scored.id, scored, scored.createdAt)
        }
        showMessage("Re-scored ${list.size} opportunity record(s).")
    }

    suspend fun advanceOpportunityStage(
        opp: com.example.lifeos.domain.opportunities.OpportunityRecord,
        nextStage: com.example.lifeos.domain.opportunities.OpportunityStage,
        outcomeResult: String = opp.outcomeResult,
    ) {
        val updated = opp.copy(stage = nextStage, outcomeResult = outcomeResult, updatedAt = System.currentTimeMillis())
        store.put("opportunities", updated.id, updated, updated.createdAt)
        showMessage("'${updated.title}' moved to ${nextStage.label}.")
    }

    suspend fun convertOpportunityToGoalAndTasks(opp: com.example.lifeos.domain.opportunities.OpportunityRecord): String {
        val goalId = createGoal(
            title = "Win Opportunity: ${opp.title}",
            description = "${opp.category.label} at ${opp.organization.ifBlank { opp.sourceName }}",
            category = "career",
            priority = if (opp.fitScore >= 70) "high" else "medium",
            motivation = "Fit score ${opp.fitScore}%",
            targetDate = opp.deadlineDate,
            outcome = Outcome(description = "Application accepted", metric = "Prep checklist", unit = "steps", targetValue = 3.0, currentValue = 0.0),
        )
        val steps = opp.prepChecklist.ifEmpty { listOf("Prepare application package", "Submit before deadline") }
        steps.forEach { step -> addTask(step, goalId = goalId, dueAt = opp.deadlineDate ?: todayDateKey(), estimatedMinutes = 45) }
        val updated = opp.copy(linkedGoalId = goalId, stage = com.example.lifeos.domain.opportunities.OpportunityStage.PREPARED, updatedAt = System.currentTimeMillis())
        store.put("opportunities", updated.id, updated, updated.createdAt)
        showMessage("Created Goal & ${steps.size} prep task(s) for '${opp.title}'.")
        return goalId
    }

    suspend fun deleteOpportunity(id: String) = store.remove(id)

    // ===================== LIFE EXPERIMENTS LAB =====================

    suspend fun createLifeExperiment(
        title: String,
        domain: com.example.lifeos.domain.experiments.ExperimentDomain,
        hypothesis: String,
        independentVar: String,
        dependentVar: String,
        baselineValue: Double,
        targetValue: Double,
        unit: String,
        durationDays: Int = 14,
    ): com.example.lifeos.domain.experiments.LifeExperiment {
        val now = System.currentTimeMillis()
        val exp = com.example.lifeos.domain.experiments.LifeExperiment(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            domain = domain,
            hypothesis = hypothesis.trim(),
            independentVariable = independentVar.trim(),
            dependentVariable = dependentVar.trim(),
            baselineValue = baselineValue,
            targetValue = targetValue,
            unit = unit,
            durationDays = durationDays,
            startDate = todayDateKey(),
            createdAt = now,
            updatedAt = now,
        )
        store.put("life_experiments", exp.id, exp, now)
        showMessage("Launched experiment '${exp.title}'.")
        return exp
    }

    suspend fun logExperimentObservation(
        exp: com.example.lifeos.domain.experiments.LifeExperiment,
        measuredValue: Double,
        note: String = "",
    ) {
        val obs = com.example.lifeos.domain.experiments.ExperimentObservation(
            id = UUID.randomUUID().toString(),
            dateKey = todayDateKey(),
            measuredValue = measuredValue,
            note = note.trim(),
        )
        val updated = exp.copy(
            observations = exp.observations + obs,
            updatedAt = System.currentTimeMillis(),
        )
        store.put("life_experiments", updated.id, updated, updated.createdAt)
        showMessage("Logged ${measuredValue} ${exp.unit} for '${exp.title}'.")
    }

    suspend fun concludeExperiment(
        exp: com.example.lifeos.domain.experiments.LifeExperiment,
        decisionOutcome: String,
        conclusionNote: String,
    ) {
        val updated = exp.copy(
            status = "COMPLETED",
            decisionOutcome = decisionOutcome,
            conclusionNote = conclusionNote,
            updatedAt = System.currentTimeMillis(),
        )
        store.put("life_experiments", updated.id, updated, updated.createdAt)
        if (decisionOutcome == "ADOPTED") {
            addTask("Adopt protocol: ${exp.independentVariable} (from ${exp.title})", dueAt = todayDateKey(), estimatedMinutes = 20)
        }
        showMessage("Experiment concluded ($decisionOutcome).")
    }

    suspend fun deleteExperiment(id: String) = store.remove(id)

    // ===================== MEETING INTELLIGENCE & SM-2 SPACED REPETITION =====================

    suspend fun createMeetingRecord(
        title: String,
        dateKey: String,
        startTimeLabel: String,
        timeZoneId: String,
        agendaItems: List<String>,
    ): com.example.lifeos.domain.meetings.MeetingRecord {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Untitled Meeting" }
        val rec = com.example.lifeos.domain.meetings.MeetingRecord(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            dateKey = dateKey.trim().ifBlank { todayDateKey() },
            startTimeLabel = startTimeLabel.trim().ifBlank { "09:00" },
            timeZoneId = timeZoneId,
            agendaItems = agendaItems,
            prepChecklist = com.example.lifeos.domain.meetings.MeetingIntelligenceEngine.defaultPrepChecklist(cleanTitle),
            createdAt = now,
            updatedAt = now,
        )
        store.put("meetings", rec.id, rec, now)
        showMessage("Created meeting '${rec.title}'.")
        return rec
    }

    suspend fun deleteMeetingRecord(id: String) = store.remove(id)

    suspend fun toggleMeetingPrepItem(meeting: com.example.lifeos.domain.meetings.MeetingRecord, prepId: String) {
        val next = meeting.prepChecklist.map { if (it.id == prepId) it.copy(done = !it.done) else it }
        store.put("meetings", meeting.id, meeting.copy(prepChecklist = next, updatedAt = System.currentTimeMillis()), meeting.createdAt)
    }

    suspend fun updateMeetingConsent(meeting: com.example.lifeos.domain.meetings.MeetingRecord, granted: Boolean) {
        store.put("meetings", meeting.id, meeting.copy(transcriptConsentGranted = granted, updatedAt = System.currentTimeMillis()), meeting.createdAt)
        showMessage(if (granted) "Transcript recording consent logged." else "Transcript recording disabled.")
    }

    suspend fun saveAndExtractMeetingNotes(
        meeting: com.example.lifeos.domain.meetings.MeetingRecord,
        notes: String,
        transcript: String,
    ): com.example.lifeos.domain.meetings.MeetingRecord {
        val combined = listOf(notes.trim(), transcript.trim()).filter { it.isNotEmpty() }.joinToString("\n")
        val extracted = com.example.lifeos.domain.meetings.MeetingIntelligenceEngine.extractActionItemsAndDecisions(
            notesAndTranscript = combined,
            defaultDueDate = meeting.dateKey,
        )
        val mergedActions = (meeting.actionItems + extracted.actionItems).distinctBy { it.title.lowercase().trim() }
        val mergedDecisions = (meeting.decisions + extracted.decisions).distinct()
        val updated = meeting.copy(
            notes = notes,
            transcript = transcript,
            decisions = mergedDecisions,
            actionItems = mergedActions,
            updatedAt = System.currentTimeMillis(),
        )
        store.put("meetings", updated.id, updated, meeting.createdAt)
        showMessage("Extracted ${extracted.decisions.size} decision(s) & ${extracted.actionItems.size} action item(s).")
        return updated
    }

    suspend fun appendMeetingTranscript(meeting: com.example.lifeos.domain.meetings.MeetingRecord, spoken: String) {
        if (!meeting.transcriptConsentGranted) {
            showMessage("Enable participant recording consent before appending live transcript.")
            return
        }
        val clean = spoken.trim()
        if (clean.isEmpty()) return
        val nextTranscript = listOf(meeting.transcript.trim(), clean).filter { it.isNotEmpty() }.joinToString("\n")
        saveAndExtractMeetingNotes(meeting, meeting.notes, nextTranscript)
    }

    suspend fun convertMeetingActionToTask(
        meeting: com.example.lifeos.domain.meetings.MeetingRecord,
        action: com.example.lifeos.domain.meetings.MeetingActionItem,
    ): String {
        val taskId = addTask(
            title = action.title,
            dueAt = action.dueDate.ifBlank { meeting.dateKey },
            estimatedMinutes = 30,
            notes = "From meeting: ${meeting.title}",
        )
        val nextActions = meeting.actionItems.map { if (it.id == action.id) it.copy(convertedTaskId = taskId) else it }
        store.put("meetings", meeting.id, meeting.copy(actionItems = nextActions, updatedAt = System.currentTimeMillis()), meeting.createdAt)
        showMessage("Converted action item to Planner task.")
        return taskId
    }

    suspend fun generateSm2CardsForBook(book: Book, progress: BookProgress?): Int {
        val existing = store.list<com.example.lifeos.domain.library.Sm2Flashcard>("sm2_flashcards")
        val created = com.example.lifeos.domain.library.SpacedRepetitionEngine.buildCardsFromBook(
            book = book,
            progress = progress,
            existingCards = existing,
            todayKey = todayDateKey(),
        )
        created.forEach { card -> store.put("sm2_flashcards", card.id, card) }
        showMessage(if (created.isNotEmpty()) "Generated ${created.size} SM-2 flashcard(s) for '${book.title}'." else "All flashcards for '${book.title}' already exist.")
        return created.size
    }

    suspend fun gradeFlashcard(card: com.example.lifeos.domain.library.Sm2Flashcard, quality: Int) {
        val updated = com.example.lifeos.domain.library.SpacedRepetitionEngine.reviewCard(card, quality)
        store.put("sm2_flashcards", updated.id, updated)
        showMessage("Next review in ${updated.intervalDays}d (${updated.nextReviewDateKey}).")
    }
}
