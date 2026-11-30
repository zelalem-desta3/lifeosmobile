package com.example.lifeos.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.domain.Checkin
import com.example.lifeos.domain.HabitLog
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.todayDateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 0)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val refKind = intent.getStringExtra(EXTRA_REF_KIND).orEmpty()
        val refId = intent.getStringExtra(EXTRA_REF_ID)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (notifId != 0) nm.cancel(notifId)

        if (action == ACTION_SNOOZE || action == ACTION_SNOOZE_15M) {
            val mins = intent.getIntExtra(
                EXTRA_SNOOZE_MINUTES,
                SoundEngine.loadPrefs(context.applicationContext).snoozeMinutes,
            ).coerceIn(1, 120)
            ReminderScheduler.scheduleSnoozeMinutes(
                context = context.applicationContext,
                id = "snooze_${notifId}_${System.currentTimeMillis()}",
                title = title.ifBlank { "LIFEOS Reminder" },
                body = "Snoozed $mins minutes",
                minutes = mins,
                refKind = refKind.ifBlank { "custom" },
                refId = refId,
            )
            return
        }

        if (action == ACTION_MARK_DONE && !refId.isNullOrBlank()) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val app = context.applicationContext
                    val dao = LifeosDatabase.getInstance(app).lifeosDao()
                    val store = LifeosStore(dao)
                    when (refKind) {
                        "task" -> {
                            store.get<TaskItem>(refId)?.let { t ->
                                store.put("tasks", t.id, t.copy(status = "completed", completedAt = System.currentTimeMillis()), t.createdAt)
                            }
                        }
                        "habit" -> {
                            val key = todayDateKey()
                            val existing = store.list<HabitLog>("habit_logs").firstOrNull { it.habitId == refId && it.dateKey == key }
                            if (existing == null) {
                                val log = HabitLog(id = UUID.randomUUID().toString(), habitId = refId, dateKey = key, value = 1.0, timingStatus = "on_time")
                                store.put("habit_logs", log.id, log)
                            }
                        }
                        "goal" -> {
                            val key = todayDateKey()
                            val ch = Checkin(id = UUID.randomUUID().toString(), goalId = refId, dateKey = key, status = "on_track", nextAction = "Checked in from reminder")
                            store.put("checkins", ch.id, ch)
                        }
                    }
                    LifeosReliability.logAudit(dao, "notification", "info", "Completed $refKind from notification action")
                    SoundEngine.playCelebration(app)
                }
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_DONE = "com.example.lifeos.notif.MARK_DONE"
        const val ACTION_SNOOZE = "com.example.lifeos.notif.SNOOZE"
        const val ACTION_SNOOZE_15M = "com.example.lifeos.notif.SNOOZE_15M"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_REF_KIND = "extra_ref_kind"
        const val EXTRA_REF_ID = "extra_ref_id"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
