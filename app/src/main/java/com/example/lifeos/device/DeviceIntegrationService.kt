package com.example.lifeos.device

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Process
import android.provider.CalendarContract
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.lifeos.domain.DeviceCalendarEvent
import com.example.lifeos.domain.DeviceIntegrationPrefs
import com.example.lifeos.domain.DeviceIntegrationSnapshot
import com.example.lifeos.domain.DeviceIntegrationStatus
import com.example.lifeos.domain.DeviceUsageSummary
import com.example.lifeos.notifications.ReminderScheduler
import java.util.concurrent.TimeUnit

class DeviceIntegrationService(private val context: Context) {

    fun collectSnapshot(
        ttsReady: Boolean,
        prefs: DeviceIntegrationPrefs = DeviceIntegrationPrefs(),
    ): DeviceIntegrationSnapshot {
        val calEnabled = prefs.isEnabled("calendar")
        val hcEnabled = prefs.isEnabled("health_connect")
        val speechEnabled = prefs.isEnabled("speech")
        val ttsEnabled = prefs.isEnabled("tts")
        val usageEnabled = prefs.isEnabled("usage_stats")
        val notifEnabled = prefs.isEnabled("notifications")
        val btEnabled = prefs.isEnabled("bluetooth_audio")
        val locEnabled = prefs.isEnabled("location_reminders")

        val calendarGranted = calEnabled && hasPermission(Manifest.permission.READ_CALENDAR)
        val audioGranted = speechEnabled && hasPermission(Manifest.permission.RECORD_AUDIO)
        val locationGranted = locEnabled && hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        val notifGranted = notifEnabled && ReminderScheduler.hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        val btConnectGranted = btEnabled && if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        } else true
        val usageGranted = usageEnabled && hasUsageStatsPermission()
        val speechAvailable = speechEnabled && runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        val healthConnectInstalled = hcEnabled && isHealthConnectAvailable()

        val calendarEvents = if (calendarGranted) readUpcomingCalendarEvents() else emptyList()
        val usageSummary = if (usageGranted) readTodayUsageSummary() else DeviceUsageSummary(
            available = false,
            totalForegroundMinutesToday = 0,
            topPackages = emptyList(),
            note = if (!usageEnabled) "Adapter disabled by user." else "Usage access optional — enable in System Usage Access to inspect screen-time balance.",
        )
        val btDevices = if (btConnectGranted) readConnectedBluetoothAudioDevices() else emptyList()
        val coarseLoc = if (locationGranted) readLastCoarseLocation() else null

        val statuses = listOf(
            DeviceIntegrationStatus(
                id = "calendar",
                name = "Android Calendar",
                availableOnDevice = true,
                permissionGranted = calendarGranted,
                permissionName = Manifest.permission.READ_CALENDAR,
                summary = when {
                    !calEnabled -> "Revoked / disabled by user"
                    calendarGranted -> "${calendarEvents.size} event(s) synced for next 7 days"
                    else -> "Permission not granted"
                },
                degradedFallback = "Local offline Agenda & Smart Scheduler continue normally.",
                userEnabled = calEnabled,
            ),
            DeviceIntegrationStatus(
                id = "health_connect",
                name = "Health Connect",
                availableOnDevice = healthConnectInstalled,
                permissionGranted = healthConnectInstalled,
                summary = when {
                    !hcEnabled -> "Revoked / disabled by user"
                    healthConnectInstalled -> "Health Connect provider detected on device"
                    else -> "Health Connect app/service not installed on this device"
                },
                degradedFallback = "Manual Life Balance energy/sleep/stress logs work offline.",
                userEnabled = hcEnabled,
            ),
            DeviceIntegrationStatus(
                id = "speech",
                name = "Speech Recognition",
                availableOnDevice = speechAvailable,
                permissionGranted = audioGranted,
                permissionName = Manifest.permission.RECORD_AUDIO,
                summary = when {
                    !speechEnabled -> "Revoked / disabled by user"
                    !speechAvailable -> "On-device speech service unavailable"
                    !audioGranted -> "Microphone permission needed for live dictation"
                    else -> "Ready (supports offline speech packs when installed)"
                },
                degradedFallback = "Direct command/journal text entry remains available in Voice Assistant.",
                userEnabled = speechEnabled,
            ),
            DeviceIntegrationStatus(
                id = "tts",
                name = "Text-to-Speech",
                availableOnDevice = ttsEnabled,
                permissionGranted = ttsEnabled,
                summary = when {
                    !ttsEnabled -> "Revoked / disabled by user"
                    ttsReady -> "TTS engine ready for spoken briefings & replies"
                    else -> "Initializing or no TTS voice pack installed"
                },
                degradedFallback = "All spoken briefings appear in readable Voice History cards.",
                userEnabled = ttsEnabled,
            ),
            DeviceIntegrationStatus(
                id = "usage_stats",
                name = "Usage Statistics",
                availableOnDevice = usageEnabled,
                permissionGranted = usageGranted,
                summary = when {
                    !usageEnabled -> "Revoked / disabled by user"
                    usageGranted -> "${usageSummary.totalForegroundMinutesToday}m foreground usage today"
                    else -> "Special Usage Access not granted"
                },
                degradedFallback = "Focus Timer sessions track deep work independently.",
                userEnabled = usageEnabled,
            ),
            DeviceIntegrationStatus(
                id = "notifications",
                name = "Notification Management",
                availableOnDevice = notifEnabled,
                permissionGranted = notifGranted,
                permissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS else null,
                summary = when {
                    !notifEnabled -> "Revoked / disabled by user"
                    notifGranted -> "Notifications & ritual alarms active"
                    else -> "Notification permission or channel disabled"
                },
                degradedFallback = "In-app banners & Command Center alerts remain visible.",
                userEnabled = notifEnabled,
            ),
            DeviceIntegrationStatus(
                id = "bluetooth_audio",
                name = "Bluetooth Audio Routing",
                availableOnDevice = btEnabled,
                permissionGranted = btConnectGranted,
                permissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else null,
                summary = when {
                    !btEnabled -> "Revoked / disabled by user"
                    btDevices.isNotEmpty() -> "Connected: ${btDevices.joinToString()}"
                    else -> "No Bluetooth audio headset connected"
                },
                degradedFallback = "Focus & ritual audio routes cleanly through device speaker.",
                userEnabled = btEnabled,
            ),
            DeviceIntegrationStatus(
                id = "location_reminders",
                name = "Location Reminders (Coarse)",
                availableOnDevice = locEnabled,
                permissionGranted = locationGranted,
                permissionName = Manifest.permission.ACCESS_COARSE_LOCATION,
                summary = when {
                    !locEnabled -> "Revoked / disabled by user"
                    locationGranted -> (coarseLoc ?: "Coarse location ready (foreground only)")
                    else -> "Coarse location permission not granted"
                },
                degradedFallback = "Time-based reminders & alarms operate without location.",
                userEnabled = locEnabled,
            ),
        )

        return DeviceIntegrationSnapshot(
            statuses = statuses,
            calendarEvents = calendarEvents,
            usageSummary = usageSummary,
            bluetoothAudioConnected = btDevices.isNotEmpty(),
            bluetoothAudioLabels = btDevices,
            lastKnownCoarseLocation = coarseLoc,
        )
    }

    fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasUsageStatsPermission(): Boolean = runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun openUsageAccessSettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun isHealthConnectAvailable(): Boolean {
        val pm = context.packageManager
        val intent = Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS")
        val hasActivity = intent.resolveActivity(pm) != null
        val hasPkg = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo("com.google.android.apps.healthdata", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo("com.google.android.apps.healthdata", 0)
            }
            true
        }.getOrDefault(false)
        return hasActivity || hasPkg || Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }

    @SuppressLint("MissingPermission")
    fun readUpcomingCalendarEvents(daysAhead: Int = 7): List<DeviceCalendarEvent> {
        if (!hasPermission(Manifest.permission.READ_CALENDAR)) return emptyList()
        return runCatching {
            val now = System.currentTimeMillis()
            val end = now + daysAhead * 86_400_000L
            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            android.content.ContentUris.appendId(builder, now)
            android.content.ContentUris.appendId(builder, end)
            val list = mutableListOf<DeviceCalendarEvent>()
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext() && list.size < 25) {
                    val id = cursor.getString(0) ?: continue
                    val title = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: "Calendar Event"
                    val beginMs = cursor.getLong(2)
                    val endMs = cursor.getLong(3)
                    val loc = cursor.getString(4).orEmpty()
                    list += DeviceCalendarEvent(id, title, beginMs, endMs, loc)
                }
            }
            list
        }.getOrDefault(emptyList())
    }

    fun readTodayUsageSummary(): DeviceUsageSummary {
        if (!hasUsageStatsPermission()) {
            return DeviceUsageSummary(false, 0, emptyList(), "Usage access not granted.")
        }
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val start = end - TimeUnit.HOURS.toMillis(24)
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end).orEmpty()
            val totalMins = stats.sumOf { TimeUnit.MILLISECONDS.toMinutes(it.totalTimeInForeground).toInt() }
            val top = stats.filter { it.totalTimeInForeground >= 60_000L }
                .sortedByDescending { it.totalTimeInForeground }
                .take(5)
                .map { it.packageName.substringAfterLast('.') to TimeUnit.MILLISECONDS.toMinutes(it.totalTimeInForeground).toInt() }
            DeviceUsageSummary(true, totalMins, top, "Last 24h foreground app summary")
        }.getOrElse {
            DeviceUsageSummary(false, 0, emptyList(), "UsageStats unavailable on this build.")
        }
    }

    fun readConnectedBluetoothAudioDevices(): List<String> = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            .map { dev -> dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio" }
            .distinct()
    }.getOrDefault(emptyList())

    @SuppressLint("MissingPermission")
    fun readLastCoarseLocation(): String? {
        if (!hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            loc?.let {
                "Lat ${String.format("%.3f", it.latitude)}, Lon ${String.format("%.3f", it.longitude)} (±${it.accuracy.toInt()}m)"
            }
        }.getOrNull()
    }

    fun isDoNotDisturbActive(): Boolean = runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }.getOrDefault(false)
}
