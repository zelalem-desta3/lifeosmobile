package com.example.lifeos.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.lifeos.MainActivity
import com.example.lifeos.R
import com.example.lifeos.audio.NotificationCategory
import com.example.lifeos.audio.SoundEngine

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "LIFEOS Reminder"
        val body = intent.getStringExtra(EXTRA_BODY)?.takeIf { it.isNotBlank() } ?: "Time to check in on your goal."
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, System.currentTimeMillis().toInt())
        val refKind = intent.getStringExtra(EXTRA_REF_KIND).orEmpty()
        val refId = intent.getStringExtra(EXTRA_REF_ID)
        val useAlarmSound = intent.getBooleanExtra(EXTRA_USE_ALARM, true)
        val isSnoozeRepeat = intent.getBooleanExtra(EXTRA_IS_REPEAT, false)

        val prefs = SoundEngine.loadPrefs(context.applicationContext)
        val category = resolveCategory(refKind, useAlarmSound)
        val catConfig = prefs.configFor(category)
        if (!catConfig.enabled) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val inQuietHours = SoundEngine.isWithinQuietHours(prefs)
        val channelId = category.channelId
        val compatPriority = when (catConfig.priority) {
            "low" -> NotificationCompat.PRIORITY_LOW
            "default" -> NotificationCompat.PRIORITY_DEFAULT
            else -> NotificationCompat.PRIORITY_HIGH
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TARGET, refKind)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeMins = prefs.snoozeMinutes.coerceIn(1, 120)
        val snoozeIntent = PendingIntent.getBroadcast(
            context,
            notifId + 10_000,
            Intent(context, ReminderActionReceiver::class.java).apply {
                action = ReminderActionReceiver.ACTION_SNOOZE
                putExtra(ReminderActionReceiver.EXTRA_NOTIF_ID, notifId)
                putExtra(ReminderActionReceiver.EXTRA_TITLE, title)
                putExtra(ReminderActionReceiver.EXTRA_REF_KIND, refKind)
                putExtra(ReminderActionReceiver.EXTRA_REF_ID, refId)
                putExtra(ReminderActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMins)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.lifeos_icon_1796045136725)
            .setContentTitle(title)
            .setContentText(if (inQuietHours) "$body (Quiet hours)" else body)
            .setPriority(compatPriority)
            .setCategory(if (useAlarmSound) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setSilent(true) // Audio played directly by SoundEngine respecting category volume & quiet hours
            .setContentIntent(contentPending)
            .addAction(0, "Snooze ${snoozeMins}m", snoozeIntent)

        if (refKind in listOf("task", "habit", "goal") && !refId.isNullOrBlank()) {
            val doneIntent = PendingIntent.getBroadcast(
                context,
                notifId + 20_000,
                Intent(context, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_MARK_DONE
                    putExtra(ReminderActionReceiver.EXTRA_NOTIF_ID, notifId)
                    putExtra(ReminderActionReceiver.EXTRA_TITLE, title)
                    putExtra(ReminderActionReceiver.EXTRA_REF_KIND, refKind)
                    putExtra(ReminderActionReceiver.EXTRA_REF_ID, refId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Done", doneIntent)
        }

        if (!inQuietHours) {
            SoundEngine.playCategory(context.applicationContext, category)
        }
        manager.notify(notifId, builder.build())

        if (prefs.repeatMode == "repeat_2" && !isSnoozeRepeat && !inQuietHours) {
            ReminderScheduler.scheduleSnoozeMinutes(
                context = context.applicationContext,
                id = "repeat2_${notifId}",
                title = title,
                body = "Follow-up reminder: $body",
                minutes = 5,
                refKind = refKind.ifBlank { "custom" },
                refId = refId,
                isRepeat = true,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "lifeos_reminders"
        const val CHANNEL_ALARM_ID = "lifeos_alarms"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_REF_KIND = "extra_ref_kind"
        const val EXTRA_REF_ID = "extra_ref_id"
        const val EXTRA_USE_ALARM = "extra_use_alarm"
        const val EXTRA_NAV_TARGET = "extra_nav_target"
        const val EXTRA_IS_REPEAT = "extra_is_repeat"

        fun resolveCategory(refKind: String, useAlarmSound: Boolean): NotificationCategory = when (refKind.lowercase()) {
            "morning_brief" -> NotificationCategory.MORNING_BRIEF
            "night_celebration", "evening_review" -> NotificationCategory.EVENING_REVIEW
            "habit" -> NotificationCategory.HABIT_REMINDER
            "milestone", "goal" -> NotificationCategory.GOAL_MILESTONE
            "focus" -> NotificationCategory.FOCUS_COMPLETE
            "celebration" -> NotificationCategory.DAILY_CELEBRATION
            "task" -> NotificationCategory.TASK_REMINDER
            else -> if (useAlarmSound) NotificationCategory.TASK_REMINDER else NotificationCategory.HABIT_REMINDER
        }

        fun ensureChannel(manager: NotificationManager) {
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "LIFEOS Reminders", NotificationManager.IMPORTANCE_HIGH)
                        .apply { description = "General goal check-ins and scheduled nudges" },
                )
            }
            if (manager.getNotificationChannel(CHANNEL_ALARM_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ALARM_ID, "LIFEOS Alarms & Briefings", NotificationManager.IMPORTANCE_HIGH)
                        .apply { description = "Legacy high-priority reminders and briefings" },
                )
            }
            NotificationCategory.entries.forEach { cat ->
                if (manager.getNotificationChannel(cat.channelId) == null) {
                    val importance = when (cat.defaultPriority) {
                        "low" -> NotificationManager.IMPORTANCE_LOW
                        "default" -> NotificationManager.IMPORTANCE_DEFAULT
                        else -> NotificationManager.IMPORTANCE_HIGH
                    }
                    manager.createNotificationChannel(
                        NotificationChannel(cat.channelId, cat.label, importance).apply {
                            description = cat.description
                        },
                    )
                }
            }
        }
    }
}
