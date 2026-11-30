package com.example.lifeos.timer

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.domain.FeatureRecord
import com.example.lifeos.domain.todayDateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class FocusTimerState(
    val totalMinutes: Int = 25,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val intention: String = "",
    val note: String = "",
    val linkedGoalId: String? = null,
    val justCompletedLabel: String? = null,
    val sessionId: String = "",
)

object FocusTimerManager {
    const val MIN_CUSTOM_MINUTES = 1
    const val MAX_CUSTOM_MINUTES = 1440 // 24 hours practical ceiling

    private const val PREFS = "lifeos_focus_timer_state"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    fun validateDurationInput(raw: String): Pair<Int?, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to "Enter focus duration in minutes (1–$MAX_CUSTOM_MINUTES)."
        val parsed = trimmed.toIntOrNull() ?: return null to "Enter a whole number between $MIN_CUSTOM_MINUTES and $MAX_CUSTOM_MINUTES."
        if (parsed < MIN_CUSTOM_MINUTES || parsed > MAX_CUSTOM_MINUTES) {
            return null to "Focus duration must be between $MIN_CUSTOM_MINUTES and $MAX_CUSTOM_MINUTES minutes (up to 24h)."
        }
        return parsed to null
    }

    fun syncFromDisk(context: Context) {
        val app = context.applicationContext
        val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val totalSecs = sp.getInt("total_secs", 25 * 60).coerceIn(60, MAX_CUSTOM_MINUTES * 60)
        val totalMins = (totalSecs / 60).coerceAtLeast(1)
        val endMs = sp.getLong("end_ms", 0L)
        val pausedSecs = sp.getInt("paused_secs", totalSecs)
        val running = sp.getBoolean("running", false)
        val intention = sp.getString("intention", "").orEmpty()
        val note = sp.getString("note", "").orEmpty()
        val goalId = sp.getString("goal_id", null)
        val sessionId = sp.getString("session_id", "").orEmpty()

        val now = System.currentTimeMillis()
        if (running && endMs > 0L) {
            val left = ((endMs - now + 999L) / 1000L).toInt()
            if (left <= 0) {
                completeInternal(app, totalMins, intention, note, goalId, sessionId)
            } else {
                _state.value = FocusTimerState(
                    totalMinutes = totalMins,
                    totalSeconds = totalSecs,
                    remainingSeconds = left,
                    isRunning = true,
                    isPaused = false,
                    intention = intention,
                    note = note,
                    linkedGoalId = goalId,
                    sessionId = sessionId,
                )
                ensureTicker(app)
            }
        } else {
            val isPaused = !running && (pausedSecs in 1 until totalSecs || (sessionId.isNotBlank() && pausedSecs > 0))
            _state.value = FocusTimerState(
                totalMinutes = totalMins,
                totalSeconds = totalSecs,
                remainingSeconds = pausedSecs.coerceIn(0, totalSecs),
                isRunning = false,
                isPaused = isPaused,
                intention = intention,
                note = note,
                linkedGoalId = goalId,
                sessionId = sessionId,
            )
        }
    }

    fun setDurationMinutes(context: Context, minutes: Int) {
        if (_state.value.isRunning) return
        val clamped = minutes.coerceIn(MIN_CUSTOM_MINUTES, MAX_CUSTOM_MINUTES)
        val secs = clamped * 60
        persist(context, totalSecs = secs, endMs = 0L, pausedSecs = secs, running = false, sessionId = "")
        _state.value = _state.value.copy(
            totalMinutes = clamped,
            totalSeconds = secs,
            remainingSeconds = secs,
            isRunning = false,
            isPaused = false,
            justCompletedLabel = null,
            sessionId = "",
        )
    }

    fun updateMeta(context: Context, intention: String, note: String, goalId: String?) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("intention", intention)
            .putString("note", note)
            .putString("goal_id", goalId)
            .apply()
        _state.value = _state.value.copy(intention = intention, note = note, linkedGoalId = goalId)
    }

    fun adjustRemainingMinutes(context: Context, deltaMinutes: Int) {
        val cur = _state.value
        val nextLeft = (cur.remainingSeconds + deltaMinutes * 60).coerceIn(60, MAX_CUSTOM_MINUTES * 60)
        val nextTotal = maxOf(cur.totalSeconds, nextLeft)
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (cur.isRunning) {
            val newEnd = System.currentTimeMillis() + nextLeft * 1000L
            sp.edit().putLong("end_ms", newEnd).putInt("total_secs", nextTotal).apply()
        } else {
            sp.edit().putInt("paused_secs", nextLeft).putInt("total_secs", nextTotal).apply()
        }
        _state.value = cur.copy(
            totalSeconds = nextTotal,
            totalMinutes = (nextTotal / 60).coerceAtLeast(1),
            remainingSeconds = nextLeft,
        )
    }

    fun startOrResume(context: Context) {
        val app = context.applicationContext
        val cur = _state.value
        val left = if (cur.remainingSeconds > 0) cur.remainingSeconds else cur.totalSeconds
        val activeSessionId = cur.sessionId.ifBlank { UUID.randomUUID().toString() }
        val endMs = System.currentTimeMillis() + left * 1000L
        persist(app, totalSecs = cur.totalSeconds, endMs = endMs, pausedSecs = left, running = true, sessionId = activeSessionId)
        _state.value = cur.copy(
            remainingSeconds = left,
            isRunning = true,
            isPaused = false,
            justCompletedLabel = null,
            sessionId = activeSessionId,
        )
        startForegroundTimerService(app)
        ensureTicker(app)
    }

    fun pause(context: Context) {
        val app = context.applicationContext
        syncFromDisk(app)
        val cur = _state.value
        if (!cur.isRunning) return
        val left = cur.remainingSeconds.coerceAtLeast(1)
        tickJob?.cancel()
        persist(app, totalSecs = cur.totalSeconds, endMs = 0L, pausedSecs = left, running = false, sessionId = cur.sessionId)
        _state.value = cur.copy(isRunning = false, isPaused = true, remainingSeconds = left)
        startForegroundTimerService(app)
    }

    fun reset(context: Context) {
        val app = context.applicationContext
        tickJob?.cancel()
        val cur = _state.value
        persist(app, totalSecs = cur.totalSeconds, endMs = 0L, pausedSecs = cur.totalSeconds, running = false, sessionId = "")
        _state.value = cur.copy(
            remainingSeconds = cur.totalSeconds,
            isRunning = false,
            isPaused = false,
            justCompletedLabel = null,
            sessionId = "",
        )
        stopForegroundTimerService(app)
    }

    fun finishAndLogNow(context: Context) {
        val app = context.applicationContext
        syncFromDisk(app)
        val cur = _state.value
        val elapsedMins = if (cur.remainingSeconds == cur.totalSeconds) {
            cur.totalMinutes
        } else {
            ((cur.totalSeconds - cur.remainingSeconds) / 60).coerceAtLeast(1)
        }
        completeInternal(app, elapsedMins, cur.intention, cur.note, cur.linkedGoalId, cur.sessionId)
    }

    fun clearJustCompleted() {
        _state.value = _state.value.copy(justCompletedLabel = null)
    }

    private fun ensureTicker(app: Context) {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val running = sp.getBoolean("running", false)
                val endMs = sp.getLong("end_ms", 0L)
                if (!running || endMs <= 0L) break
                val left = ((endMs - System.currentTimeMillis() + 999L) / 1000L).toInt()
                if (left <= 0) {
                    val cur = _state.value
                    completeInternal(app, cur.totalMinutes, cur.intention, cur.note, cur.linkedGoalId, cur.sessionId)
                    break
                } else {
                    _state.value = _state.value.copy(remainingSeconds = left, isRunning = true, isPaused = false)
                }
                delay(500L)
            }
        }
    }

    @Synchronized
    private fun completeInternal(
        app: Context,
        loggedMins: Int,
        intention: String,
        note: String,
        goalId: String?,
        sessionId: String,
    ) {
        tickJob?.cancel()
        val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val effectiveSessionId = sessionId.ifBlank { UUID.randomUUID().toString() }
        val lastLogged = sp.getString("last_logged_session_id", null)
        val alreadyLogged = lastLogged == effectiveSessionId

        val cur = _state.value
        val totalSecs = cur.totalSeconds.coerceIn(60, MAX_CUSTOM_MINUTES * 60)
        sp.edit()
            .putString("last_logged_session_id", effectiveSessionId)
            .apply()
        persist(app, totalSecs = totalSecs, endMs = 0L, pausedSecs = totalSecs, running = false, sessionId = "")

        val label = intention.trim().ifEmpty { "$loggedMins-min Focus Sprint" }
        _state.value = cur.copy(
            remainingSeconds = totalSecs,
            isRunning = false,
            isPaused = false,
            justCompletedLabel = "$label ($loggedMins min)",
            sessionId = "",
        )
        stopForegroundTimerService(app)
        if (alreadyLogged) return

        SoundEngine.playTimerComplete(app)
        FocusTimerService.postFinishedNotification(app, label, loggedMins)

        val recId = "focus_$effectiveSessionId"
        scope.launch(Dispatchers.IO) {
            runCatching {
                val dao = LifeosDatabase.getInstance(app).lifeosDao()
                val store = LifeosStore(dao)
                if (store.get<FeatureRecord>(recId) == null) {
                    val rec = FeatureRecord(
                        id = recId,
                        fields = buildMap {
                            put("title", label)
                            put("minutes", loggedMins.toString())
                            put("plannedMinutes", cur.totalMinutes.toString())
                            put("date", todayDateKey())
                            if (note.isNotBlank()) put("note", note.trim())
                            if (!goalId.isNullOrBlank()) put("goalId", goalId)
                        },
                        status = "Completed",
                    )
                    store.put("focus_sessions", rec.id, rec)
                    LifeosReliability.logAudit(dao, "timer", "info", "Logged focus sprint ($loggedMins min)")
                    val db = LifeosDatabase.getInstance(app)
                    val repo = com.example.lifeos.data.repository.LifeosRepository(app, db, dao = dao, store = store)
                    com.example.lifeos.domain.usecase.AutomationEngineUseCase(repo).processTriggerEvent(
                        com.example.lifeos.domain.AutomationTriggerEvent(
                            eventId = "focus_$effectiveSessionId",
                            triggerType = com.example.lifeos.domain.AutomationTriggerType.FOCUS_SESSION_FINISHED,
                            sourceRecordId = rec.id,
                            sourceTitle = label,
                            availableMinutes = loggedMins,
                        ),
                    )
                }
            }
        }
    }

    private fun persist(
        context: Context,
        totalSecs: Int,
        endMs: Long,
        pausedSecs: Int,
        running: Boolean,
        sessionId: String,
    ) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("total_secs", totalSecs)
            .putLong("end_ms", endMs)
            .putInt("paused_secs", pausedSecs)
            .putBoolean("running", running)
            .putString("session_id", sessionId)
            .apply()
    }

    private fun startForegroundTimerService(app: Context) {
        val intent = Intent(app, FocusTimerService::class.java).setAction(FocusTimerService.ACTION_START_OR_UPDATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { app.startForegroundService(intent) }
        } else {
            runCatching { app.startService(intent) }
        }
    }

    private fun stopForegroundTimerService(app: Context) {
        runCatching { app.stopService(Intent(app, FocusTimerService::class.java)) }
    }
}
