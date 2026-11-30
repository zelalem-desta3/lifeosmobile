package com.example.lifeos.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.lifeos.audio.NotificationAudioPrefs
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosReliability
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.domain.Reminder
import com.example.lifeos.timer.FocusTimerService
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.util.Calendar
import kotlin.math.abs

object ReminderScheduler {
    private const val MORNING_BRIEF_ID = "lifeos_daily_morning_brief"
    private const val NIGHT_CELEBRATION_ID = "lifeos_daily_night_celebration"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ReminderReceiver.ensureChannel(manager)
        FocusTimerService.ensureChannels(context)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationChannelSettings(context: Context, channelId: String) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure { openAppNotificationSettings(context) }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(details) }
        }
    }

    fun extractHourMinute(fireAtIso: String): Pair<Int, Int> =
        runCatching {
            val zdt = OffsetDateTime.parse(fireAtIso).toZonedDateTime()
            zdt.hour to zdt.minute
        }.getOrDefault(9 to 0)

    fun scheduleReminder(
        context: Context,
        id: String,
        title: String,
        body: String,
        hour: Int,
        minute: Int,
        repeat: String, // none | daily | weekly
        refKind: String = "custom",
        refId: String? = null,
        useAlarmSound: Boolean = true,
    ): String {
        ensureChannel(context)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val reqCode = abs(id.hashCode())
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_BODY, body)
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, reqCode)
            putExtra(ReminderReceiver.EXTRA_REF_KIND, refKind)
            putExtra(ReminderReceiver.EXTRA_REF_ID, refId)
            putExtra(ReminderReceiver.EXTRA_USE_ALARM, useAlarmSound)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        when (repeat) {
            "daily" -> alarm.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
            "weekly" -> alarm.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY * 7L, pi)
            else -> alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
        return ZonedDateTime.ofInstant(cal.toInstant(), cal.timeZone.toZoneId()).toOffsetDateTime().toString()
    }

    fun scheduleSnoozeMinutes(
        context: Context,
        id: String,
        title: String,
        body: String,
        minutes: Int,
        refKind: String = "custom",
        refId: String? = null,
        isRepeat: Boolean = false,
    ) {
        ensureChannel(context)
        val fireMs = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        val reqCode = abs(id.hashCode())
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_BODY, body)
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, reqCode)
            putExtra(ReminderReceiver.EXTRA_REF_KIND, refKind)
            putExtra(ReminderReceiver.EXTRA_REF_ID, refId)
            putExtra(ReminderReceiver.EXTRA_USE_ALARM, true)
            putExtra(ReminderReceiver.EXTRA_IS_REPEAT, isRepeat)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireMs, pi)
    }

    fun syncDailyRitualAlarms(context: Context, prefs: NotificationAudioPrefs) {
        if (prefs.morningBriefEnabled && prefs.configFor(com.example.lifeos.audio.NotificationCategory.MORNING_BRIEF).enabled) {
            scheduleReminder(
                context = context,
                id = MORNING_BRIEF_ID,
                title = "Good Morning — Your LIFEOS Plan",
                body = "Review your top priority, habits, and daily energy check-in.",
                hour = prefs.morningHour,
                minute = prefs.morningMinute,
                repeat = "daily",
                refKind = "morning_brief",
                useAlarmSound = true,
            )
        } else {
            cancelReminder(context, MORNING_BRIEF_ID)
        }

        if (prefs.nightCelebrationEnabled && prefs.configFor(com.example.lifeos.audio.NotificationCategory.EVENING_REVIEW).enabled) {
            scheduleReminder(
                context = context,
                id = NIGHT_CELEBRATION_ID,
                title = "Evening Victory & Reflection",
                body = "Celebrate today's wins, log progress, and prepare tomorrow.",
                hour = prefs.nightHour,
                minute = prefs.nightMinute,
                repeat = "daily",
                refKind = "night_celebration",
                useAlarmSound = true,
            )
        } else {
            cancelReminder(context, NIGHT_CELEBRATION_ID)
        }
    }

    suspend fun restoreAllAlarms(context: Context): Int {
        val app = context.applicationContext
        ensureChannel(app)
        val dao = LifeosDatabase.getInstance(app).lifeosDao()
        val store = LifeosStore(dao)
        val reminders = store.list<Reminder>("reminders").filter { !it.cancelled }
        reminders.forEach { r ->
            val hm = extractHourMinute(r.fireAt)
            scheduleReminder(
                context = app,
                id = r.id,
                title = r.title,
                body = "Scheduled LIFEOS check-in",
                hour = hm.first,
                minute = hm.second,
                repeat = r.repeat,
                refKind = r.refKind,
                refId = r.refId,
            )
        }
        val prefs = SoundEngine.loadPrefs(app)
        syncDailyRitualAlarms(app, prefs)
        LifeosReliability.logAudit(
            dao = dao,
            category = "notification",
            severity = "info",
            message = "Restored ${reminders.size} reminders and daily ritual alarms",
        )
        return reminders.size
    }

    fun cancelReminder(context: Context, id: String) {
        val reqCode = abs(id.hashCode())
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pi)
        pi.cancel()
    }
}
