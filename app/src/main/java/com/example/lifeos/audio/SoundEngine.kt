package com.example.lifeos.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundPreset(val key: String, val label: String) {
    CRISP_BEEP("crisp_beep", "Crisp Beep"),
    SOFT_CHIME("soft_chime", "Soft Chime"),
    MEDITATION_BELL("bell", "Zen Bell"),
    URGENT_ALARM("urgent_alarm", "Triple Alarm"),
    SUCCESS_FANFARE("fanfare", "Victory Chime"),
    SYSTEM_ALARM("system_alarm", "System Alarm"),
    SYSTEM_NOTIF("system_notif", "System Notification"),
    CUSTOM("custom", "Custom Ringtone"),
    SILENT("silent", "Vibrate Only");

    companion object {
        fun fromKey(raw: String?): SoundPreset = entries.firstOrNull { it.key == raw } ?: CRISP_BEEP
    }
}

enum class NotificationCategory(
    val key: String,
    val label: String,
    val description: String,
    val channelId: String,
    val defaultSound: SoundPreset,
    val defaultPriority: String,
) {
    MORNING_BRIEF(
        key = "morning_brief",
        label = "Morning Briefing",
        description = "Daily morning operating plan & priority review",
        channelId = "lifeos_ch_morning",
        defaultSound = SoundPreset.SOFT_CHIME,
        defaultPriority = "high",
    ),
    TASK_REMINDER(
        key = "task_reminder",
        label = "Task Reminders",
        description = "Scheduled task due alerts and snoozed nudges",
        channelId = "lifeos_ch_tasks",
        defaultSound = SoundPreset.URGENT_ALARM,
        defaultPriority = "high",
    ),
    HABIT_REMINDER(
        key = "habit_reminder",
        label = "Habit Reminders",
        description = "Daily, weekly & custom habit check-in alerts",
        channelId = "lifeos_ch_habits",
        defaultSound = SoundPreset.SOFT_CHIME,
        defaultPriority = "default",
    ),
    FOCUS_COMPLETE(
        key = "focus_complete",
        label = "Focus Completion",
        description = "Alarm & tone when a focus timer finishes",
        channelId = "lifeos_focus_done",
        defaultSound = SoundPreset.CRISP_BEEP,
        defaultPriority = "high",
    ),
    EVENING_REVIEW(
        key = "evening_review",
        label = "Evening Review",
        description = "Nightly reflection, gratitude & daily summary",
        channelId = "lifeos_ch_evening",
        defaultSound = SoundPreset.MEDITATION_BELL,
        defaultPriority = "default",
    ),
    GOAL_MILESTONE(
        key = "goal_milestone",
        label = "Goal Milestones",
        description = "Milestone check-ins and goal completion alerts",
        channelId = "lifeos_ch_milestones",
        defaultSound = SoundPreset.SUCCESS_FANFARE,
        defaultPriority = "high",
    ),
    DAILY_CELEBRATION(
        key = "daily_celebration",
        label = "Daily Celebrations",
        description = "Win, streak & target achievement celebrations",
        channelId = "lifeos_ch_celebrations",
        defaultSound = SoundPreset.SUCCESS_FANFARE,
        defaultPriority = "default",
    );

    companion object {
        fun fromKey(raw: String?): NotificationCategory? = entries.firstOrNull { it.key == raw }
    }
}

@Serializable
data class CategoryNotificationConfig(
    val enabled: Boolean = true,
    val soundKey: String = SoundPreset.CRISP_BEEP.key,
    val customUri: String? = null,
    val volume: Float = 0.85f,
    val vibrationEnabled: Boolean = true,
    val priority: String = "high", // low | default | high
) {
    val soundPreset: SoundPreset get() = SoundPreset.fromKey(soundKey)
}

fun defaultCategoryConfigs(): Map<String, CategoryNotificationConfig> =
    NotificationCategory.entries.associate { cat ->
        cat.key to CategoryNotificationConfig(
            enabled = true,
            soundKey = cat.defaultSound.key,
            customUri = null,
            volume = 0.85f,
            vibrationEnabled = true,
            priority = cat.defaultPriority,
        )
    }

data class NotificationAudioPrefs(
    val masterSoundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val celebrationSoundEnabled: Boolean = true,
    val focusSound: SoundPreset = SoundPreset.CRISP_BEEP,
    val alarmSound: SoundPreset = SoundPreset.URGENT_ALARM,
    val customFocusUri: String? = null,
    val customAlarmUri: String? = null,
    val morningBriefEnabled: Boolean = false,
    val morningHour: Int = 8,
    val morningMinute: Int = 0,
    val nightCelebrationEnabled: Boolean = false,
    val nightHour: Int = 21,
    val nightMinute: Int = 0,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val snoozeMinutes: Int = 15,
    val repeatMode: String = "once", // once | repeat_2 | daily
    val categories: Map<String, CategoryNotificationConfig> = defaultCategoryConfigs(),
) {
    fun configFor(category: NotificationCategory): CategoryNotificationConfig =
        categories[category.key] ?: CategoryNotificationConfig(
            enabled = true,
            soundKey = category.defaultSound.key,
            priority = category.defaultPriority,
        )

    fun withCategory(category: NotificationCategory, config: CategoryNotificationConfig): NotificationAudioPrefs {
        val updated = categories.toMutableMap()
        updated[category.key] = config.copy(volume = config.volume.coerceIn(0f, 1f))
        return when (category) {
            NotificationCategory.FOCUS_COMPLETE -> copy(
                categories = updated,
                focusSound = config.soundPreset,
                customFocusUri = config.customUri,
            )
            NotificationCategory.TASK_REMINDER -> copy(
                categories = updated,
                alarmSound = config.soundPreset,
                customAlarmUri = config.customUri,
            )
            NotificationCategory.DAILY_CELEBRATION -> copy(
                categories = updated,
                celebrationSoundEnabled = config.enabled,
            )
            else -> copy(categories = updated)
        }
    }
}

object SoundEngine {
    private const val PREF_NAME = "lifeos_audio_prefs"
    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val catMapSerializer = MapSerializer(String.serializer(), CategoryNotificationConfig.serializer())

    fun isWithinQuietHours(prefs: NotificationAudioPrefs, hour: Int = LocalTime.now().hour): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val start = prefs.quietStartHour.coerceIn(0, 23)
        val end = prefs.quietEndHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun loadPrefs(context: Context): NotificationAudioPrefs {
        val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val focusSound = SoundPreset.fromKey(sp.getString("focus_sound", SoundPreset.CRISP_BEEP.key))
        val alarmSound = SoundPreset.fromKey(sp.getString("alarm_sound", SoundPreset.URGENT_ALARM.key))
        val customFocusUri = sp.getString("custom_focus_uri", null)
        val customAlarmUri = sp.getString("custom_alarm_uri", null)
        val celebrationEnabled = sp.getBoolean("celebration_sound", true)

        val baseCats = defaultCategoryConfigs().toMutableMap()
        sp.getString("categories_json", null)?.let { raw ->
            runCatching { json.decodeFromString(catMapSerializer, raw) }.getOrNull()?.forEach { (k, v) ->
                baseCats[k] = v
            }
        } ?: run {
            baseCats[NotificationCategory.FOCUS_COMPLETE.key] = baseCats[NotificationCategory.FOCUS_COMPLETE.key]!!.copy(
                soundKey = focusSound.key,
                customUri = customFocusUri,
            )
            baseCats[NotificationCategory.TASK_REMINDER.key] = baseCats[NotificationCategory.TASK_REMINDER.key]!!.copy(
                soundKey = alarmSound.key,
                customUri = customAlarmUri,
            )
            baseCats[NotificationCategory.DAILY_CELEBRATION.key] = baseCats[NotificationCategory.DAILY_CELEBRATION.key]!!.copy(
                enabled = celebrationEnabled,
            )
        }

        return NotificationAudioPrefs(
            masterSoundEnabled = sp.getBoolean("master_sound", true),
            vibrationEnabled = sp.getBoolean("vibration", true),
            celebrationSoundEnabled = celebrationEnabled,
            focusSound = focusSound,
            alarmSound = alarmSound,
            customFocusUri = customFocusUri,
            customAlarmUri = customAlarmUri,
            morningBriefEnabled = sp.getBoolean("morning_brief_enabled", false),
            morningHour = sp.getInt("morning_hour", 8),
            morningMinute = sp.getInt("morning_min", 0),
            nightCelebrationEnabled = sp.getBoolean("night_cel_enabled", false),
            nightHour = sp.getInt("night_hour", 21),
            nightMinute = sp.getInt("night_min", 0),
            quietHoursEnabled = sp.getBoolean("quiet_hours_enabled", false),
            quietStartHour = sp.getInt("quiet_start_hour", 22),
            quietEndHour = sp.getInt("quiet_end_hour", 7),
            snoozeMinutes = sp.getInt("snooze_minutes", 15).coerceIn(1, 120),
            repeatMode = sp.getString("repeat_mode", "once") ?: "once",
            categories = baseCats,
        )
    }

    fun savePrefs(context: Context, prefs: NotificationAudioPrefs) {
        val catsJson = runCatching { json.encodeToString(catMapSerializer, prefs.categories) }.getOrNull()
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("master_sound", prefs.masterSoundEnabled)
            .putBoolean("vibration", prefs.vibrationEnabled)
            .putBoolean("celebration_sound", prefs.celebrationSoundEnabled)
            .putString("focus_sound", prefs.focusSound.key)
            .putString("alarm_sound", prefs.alarmSound.key)
            .putString("custom_focus_uri", prefs.customFocusUri)
            .putString("custom_alarm_uri", prefs.customAlarmUri)
            .putBoolean("morning_brief_enabled", prefs.morningBriefEnabled)
            .putInt("morning_hour", prefs.morningHour)
            .putInt("morning_min", prefs.morningMinute)
            .putBoolean("night_cel_enabled", prefs.nightCelebrationEnabled)
            .putInt("night_hour", prefs.nightHour)
            .putInt("night_min", prefs.nightMinute)
            .putBoolean("quiet_hours_enabled", prefs.quietHoursEnabled)
            .putInt("quiet_start_hour", prefs.quietStartHour.coerceIn(0, 23))
            .putInt("quiet_end_hour", prefs.quietEndHour.coerceIn(0, 23))
            .putInt("snooze_minutes", prefs.snoozeMinutes.coerceIn(1, 120))
            .putString("repeat_mode", prefs.repeatMode)
            .putString("categories_json", catsJson)
            .apply()
    }

    fun playCategory(context: Context, category: NotificationCategory, ignoreQuietHours: Boolean = false) {
        val prefs = loadPrefs(context)
        val cfg = prefs.configFor(category)
        if (!cfg.enabled) return
        if (!ignoreQuietHours && isWithinQuietHours(prefs)) return

        if (prefs.vibrationEnabled && cfg.vibrationEnabled) {
            val pattern = when (category) {
                NotificationCategory.FOCUS_COMPLETE -> longArrayOf(0, 220, 120, 220, 120, 360)
                NotificationCategory.DAILY_CELEBRATION -> longArrayOf(0, 80, 70, 140)
                NotificationCategory.GOAL_MILESTONE -> longArrayOf(0, 140, 80, 200)
                else -> longArrayOf(0, 240, 140, 240)
            }
            vibratePattern(context, pattern)
        }
        if (!prefs.masterSoundEnabled || cfg.volume <= 0.01f) return
        playPreset(context, cfg.soundPreset, cfg.customUri, cfg.volume)
    }

    fun playTimerComplete(context: Context) {
        playCategory(context, NotificationCategory.FOCUS_COMPLETE, ignoreQuietHours = true)
    }

    fun playAlarm(context: Context, useAlarmStyle: Boolean = true) {
        val category = if (useAlarmStyle) NotificationCategory.TASK_REMINDER else NotificationCategory.HABIT_REMINDER
        playCategory(context, category)
    }

    fun playCelebration(context: Context) {
        val prefs = loadPrefs(context)
        if (!prefs.celebrationSoundEnabled) return
        playCategory(context, NotificationCategory.DAILY_CELEBRATION)
    }

    fun playPreset(
        context: Context,
        preset: SoundPreset,
        customUri: String? = null,
        volume: Float = 0.85f,
    ) {
        val scaledVol = volume.coerceIn(0f, 1f)
        if (scaledVol <= 0.01f || preset == SoundPreset.SILENT) return
        when (preset) {
            SoundPreset.SILENT -> Unit
            SoundPreset.SYSTEM_ALARM -> playSystemUri(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), scaledVol)
            SoundPreset.SYSTEM_NOTIF -> playSystemUri(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), scaledVol)
            SoundPreset.CUSTOM -> {
                val uri = customUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                playSystemUri(context, uri, scaledVol)
            }
            SoundPreset.CRISP_BEEP -> playNotesAsync(listOf(880.0 to 140, 0.0 to 80, 1174.66 to 220), scaledVol)
            SoundPreset.SOFT_CHIME -> playNotesAsync(listOf(523.25 to 220, 659.25 to 220, 783.99 to 360), scaledVol)
            SoundPreset.MEDITATION_BELL -> playBellAsync(432.0, 950, scaledVol)
            SoundPreset.URGENT_ALARM -> playNotesAsync(
                listOf(987.77 to 140, 0.0 to 70, 987.77 to 140, 0.0 to 70, 1318.51 to 260),
                scaledVol,
            )
            SoundPreset.SUCCESS_FANFARE -> playNotesAsync(
                listOf(523.25 to 110, 659.25 to 110, 783.99 to 130, 1046.50 to 340),
                scaledVol,
            )
        }
    }

    private fun playSystemUri(context: Context, uri: Uri?, volume: Float) {
        if (uri == null) return
        runCatching {
            val r = RingtoneManager.getRingtone(context.applicationContext, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && r != null) {
                r.volume = volume.coerceIn(0f, 1f)
            }
            r?.play()
        }
    }

    private fun vibratePattern(context: Context, pattern: LongArray) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    private fun playNotesAsync(notes: List<Pair<Double, Int>>, volume: Float) {
        scope.launch {
            runCatching {
                val totalSamples = notes.sumOf { (_, ms) -> (SAMPLE_RATE * ms) / 1000 }
                val pcm = ShortArray(totalSamples)
                var offset = 0
                for ((freq, ms) in notes) {
                    val count = (SAMPLE_RATE * ms) / 1000
                    for (i in 0 until count) {
                        val idx = offset + i
                        if (idx >= totalSamples) break
                        if (freq <= 0.0) {
                            pcm[idx] = 0
                        } else {
                            val t = i.toDouble() / SAMPLE_RATE
                            val env = envelope(i, count)
                            val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)
                            pcm[idx] = (wave * env * 12000.0 * volume).toInt().coerceIn(-32767, 32767).toShort()
                        }
                    }
                    offset += count
                }
                streamPcm(pcm)
            }
        }
    }

    private fun playBellAsync(freq: Double, ms: Int, volume: Float) {
        scope.launch {
            runCatching {
                val count = (SAMPLE_RATE * ms) / 1000
                val pcm = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val attack = (i / (SAMPLE_RATE * 0.015)).coerceAtMost(1.0)
                    val decay = exp(-3.5 * t)
                    val wave = 0.7 * sin(2.0 * PI * freq * t) + 0.3 * sin(2.0 * PI * (freq * 2.0) * t)
                    pcm[i] = (wave * attack * decay * 15000.0 * volume).toInt().coerceIn(-32767, 32767).toShort()
                }
                streamPcm(pcm)
            }
        }
    }

    private fun envelope(index: Int, total: Int): Double {
        val fadeSamples = (SAMPLE_RATE * 0.012).toInt().coerceAtLeast(1)
        val fadeIn = (index.toDouble() / fadeSamples).coerceAtMost(1.0)
        val fadeOut = ((total - index).toDouble() / fadeSamples).coerceAtMost(1.0)
        return fadeIn * fadeOut
    }

    private fun streamPcm(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufBytes = (pcm.size * 2).coerceAtLeast(minBuf)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        val durationMs = ((pcm.size.toDouble() / SAMPLE_RATE) * 1000).toLong() + 120L
        Thread.sleep(durationMs)
        track.stop()
        track.release()
    }
}
