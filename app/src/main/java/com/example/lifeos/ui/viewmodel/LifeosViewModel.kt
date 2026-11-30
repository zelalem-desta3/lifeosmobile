package com.example.lifeos.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lifeos.audio.NotificationAudioPrefs
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.data.assets.AssetRepository
import com.example.lifeos.data.db.AuditLogEntity
import com.example.lifeos.data.db.AutoBackupSnapshot
import com.example.lifeos.data.db.BackupValidationReport
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.DatabaseIntegrityReport
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.data.remote.CoachContextBuilder
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.remote.OAuthProviderInfo
import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.domain.AiProposal
import com.example.lifeos.domain.Book
import com.example.lifeos.domain.BookProgress
import com.example.lifeos.domain.CelebrationCategory
import com.example.lifeos.domain.CelebrationEngine
import com.example.lifeos.domain.CelebrationPrefs
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.CoachFormat
import com.example.lifeos.domain.CoachMessage
import com.example.lifeos.domain.DailyReflection
import com.example.lifeos.domain.DecisionRecord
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
import com.example.lifeos.domain.Milestone
import com.example.lifeos.domain.Outcome
import com.example.lifeos.domain.QuestionnaireRun
import com.example.lifeos.domain.Reminder
import com.example.lifeos.domain.RescheduleChange
import com.example.lifeos.domain.SchedulePreferences
import com.example.lifeos.domain.SmartSchedulePlan
import com.example.lifeos.domain.SmartScheduler
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.Template
import com.example.lifeos.domain.VaultIndexItem
import com.example.lifeos.domain.VaultSecret
import com.example.lifeos.domain.WisdomData
import com.example.lifeos.domain.WorkspaceDef
import com.example.lifeos.domain.WorkspaceRecord
import com.example.lifeos.domain.buildProgressCsv
import com.example.lifeos.domain.computeDailyVictoryScore
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.detectHabitTimingStatus
import com.example.lifeos.domain.habitConsistencyPercent
import com.example.lifeos.domain.habitStreaks
import com.example.lifeos.domain.isHabitDelayed
import com.example.lifeos.domain.summarizeWellbeing
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.sync.AutoBackupWorker
import com.example.lifeos.sync.SyncWorker
import com.example.lifeos.timer.FocusTimerManager
import com.example.lifeos.ui.components.CelebrationEvent
import com.example.lifeos.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class LifeosViewModel(app: Application) : AndroidViewModel(app) {
    private val db = LifeosDatabase.getInstance(app)
    val store = LifeosStore(db.lifeosDao())
    val assets = AssetRepository(app)
    val secureStorage = SecureStorage(app)
    val apiClient = LifeosApiClient(app, secureStorage)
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
    val themeMode: StateFlow<ThemeMode> = store.observeMeta("theme.mode").map { ThemeMode.fromKey(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.CLASSIC)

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

    private var backgroundPausedAt: Long = 0L

    init {
        FocusTimerManager.syncFromDisk(app)
        SyncWorker.schedulePeriodic(app)
        AutoBackupWorker.scheduleDaily(app)
        ReminderScheduler.syncDailyRitualAlarms(app, _audioPrefs.value)
    }

    fun showMessage(msg: String) { _bannerMessage.value = msg }
    fun clearMessage() { _bannerMessage.value = null }
    fun onAppBackground() { backgroundPausedAt = System.currentTimeMillis() }
    fun onAppForeground() {
        FocusTimerManager.syncFromDisk(getApplication())
        if (_appLockEnabled.value && backgroundPausedAt > 0L && System.currentTimeMillis() - backgroundPausedAt > 30_000L) {
            _isLocked.value = true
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
    suspend fun addTask(title: String, goalId: String? = null, milestoneId: String? = null, priority: String = "medium", dueAt: String? = null, estimatedMinutes: Int? = null, scheduledStartHour: Int? = null, isManualSchedule: Boolean = false): String {
        val task = TaskItem(UUID.randomUUID().toString(), title = title.trim(), goalId = goalId?.takeIf { it.isNotBlank() }, milestoneId = milestoneId?.takeIf { it.isNotBlank() }, priority = priority, dueAt = dueAt?.takeIf { it.isNotBlank() }, estimatedMinutes = estimatedMinutes, scheduledStartHour = scheduledStartHour, isManualSchedule = isManualSchedule)
        return store.put("tasks", task.id, task)
    }
    suspend fun startTask(task: TaskItem) { store.put("tasks", task.id, task.copy(status = "in_progress"), task.createdAt) }
    suspend fun completeTask(task: TaskItem) {
        val now = System.currentTimeMillis()
        store.put("tasks", task.id, task.copy(status = "completed", completedAt = now), task.createdAt)
        val today = todayDateKey(now)
        val doneToday = tasks.value.count { it.status == "completed" && it.completedAt != null && dateKeyFromMillis(it.completedAt) == today } + 1
        if (doneToday >= 3) {
            val score = computeDailyVictoryScore(doneToday, habitLogs.value.count { it.dateKey == today }, habits.value.count { it.active && !isHabitDelayed(it, today) }, 0, 0).scorePercent
            evaluateAndTriggerCelebration(CelebrationCategory.DAILY_TARGET, "daily_$today", "Daily Target Crushed!", "$doneToday actions completed today!", score)
        } else {
            evaluateAndTriggerCelebration(CelebrationCategory.TASK_COMPLETED, task.id, "Task Completed!", task.title)
        }
    }
    suspend fun reopenTask(task: TaskItem) { store.put("tasks", task.id, task.copy(status = "not_started", completedAt = null), task.createdAt) }
    suspend fun updateTask(task: TaskItem, title: String, priority: String, dueAt: String?, goalId: String? = task.goalId, milestoneId: String? = task.milestoneId, estimatedMinutes: Int? = task.estimatedMinutes, scheduledStartHour: Int? = task.scheduledStartHour, isManualSchedule: Boolean = task.isManualSchedule) {
        val clean = title.trim(); if (clean.isEmpty()) return
        store.put("tasks", task.id, task.copy(title = clean, priority = priority, dueAt = dueAt?.takeIf { it.isNotBlank() }, goalId = goalId?.takeIf { it.isNotBlank() }, milestoneId = milestoneId?.takeIf { it.isNotBlank() }, estimatedMinutes = estimatedMinutes, scheduledStartHour = scheduledStartHour, isManualSchedule = isManualSchedule), task.createdAt)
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
    }
    suspend fun recoverHabitMissedDay(habitId: String, dateKey: String, note: String = "Grace day recovery") {
        val existing = habitLogs.value.firstOrNull { it.habitId == habitId && it.dateKey == dateKey }
        if (existing == null) {
            val log = HabitLog(UUID.randomUUID().toString(), habitId = habitId, dateKey = dateKey, value = 1.0, note = note, timingStatus = "recovered")
            store.put("habit_logs", log.id, log)
            showMessage("Recovered $dateKey without losing momentum.")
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
    suspend fun saveFeatureRecord(collection: String, record: FeatureRecord) { store.put(collection, record.id, record, record.createdAt.takeIf { it > 0L }) }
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
    suspend fun deleteVaultItem(id: String) { secureStorage.deleteVaultSecret(id); store.remove(id) }

    // ---- AI Coach & Structured Proposals ----
    suspend fun askCoach(prompt: String, goalId: String? = null, extraSystem: String? = null): GeminiClient.AskResult {
        val clean = prompt.trim()
        if (clean.isEmpty()) return GeminiClient.AskResult.Failure("error", "Enter a question first.")
        val userMsg = CoachMessage(UUID.randomUUID().toString(), role = "user", content = clean, status = "sent", goalId = goalId)
        store.put("coach_messages", userMsg.id, userMsg)
        _coachSending.value = true
        return try {
            val bundle = CoachContextBuilder.buildWithIntelligence(
                goals = goals.value, milestones = milestones.value, tasks = tasks.value,
                habits = habits.value, habitLogs = habitLogs.value, focusSessions = focusSessions.value,
                financeEntries = financeEntries.value, wellbeingEntries = wellbeingEntries.value,
                questionnaireRuns = questionnaireRuns.value, templates = templates,
                knowledgeNotes = knowledgeNotes.value, reflections = dailyReflections.value,
                fearWorksheets = fearWorksheets.value, privacy = intelligencePrivacy.value,
            )
            val sys = GeminiClient.buildCoachSystem(goals.value, tasks.value, extra = extraSystem, contextBundle = bundle)
            val result = GeminiClient.askGemini(secureStorage.getGeminiApiKey(), sys, coachMessages.value, clean, _geminiModel.value)
            when (result) {
                is GeminiClient.AskResult.Success -> {
                    val assistantId = UUID.randomUUID().toString()
                    val (stripped, proposals) = CoachFormat.parseAiProposals(result.text, assistantId, "AI Coach (${_geminiModel.value})")
                    store.put("coach_messages", assistantId, CoachMessage(assistantId, role = "assistant", content = stripped.ifBlank { result.text }, status = "sent", goalId = goalId))
                    proposals.forEach { prop -> store.put("ai_proposals", prop.id, prop) }
                }
                is GeminiClient.AskResult.Failure -> store.put("coach_messages", userMsg.id, userMsg.copy(status = "failed"), userMsg.createdAt)
            }
            result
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

    fun triggerImmediateSync() { SyncWorker.enqueueNow(getApplication()); showMessage("Background sync queued.") }
    fun updateServerUrl(url: String): Result<String> = apiClient.configureBaseUrl(url).also { if (it.isSuccess) _serverUrl.value = it.getOrThrow() }
    suspend fun testServerConnection(candidateUrl: String? = null) = apiClient.testConnection(candidateUrl)
    suspend fun loginServer(email: String, password: String) = apiClient.login(email, password).also { if (it.isSuccess) _sessionEmail.value = secureStorage.getSessionEmail() }
    suspend fun registerServer(email: String, password: String, displayName: String) = apiClient.register(email, password, displayName)
    suspend fun verifyMfa(code: String) = apiClient.verifyMfa(code).also { if (it.isSuccess) _sessionEmail.value = secureStorage.getSessionEmail() }
    suspend fun exchangeOauthCode(code: String) = apiClient.exchangeOauthCode(code).also { if (it.isSuccess) _sessionEmail.value = secureStorage.getSessionEmail() }
    suspend fun fetchOauthProviders(): List<OAuthProviderInfo> = apiClient.fetchOauthProviders()
    suspend fun logoutServer() { apiClient.logout(); _sessionEmail.value = "" }
}
