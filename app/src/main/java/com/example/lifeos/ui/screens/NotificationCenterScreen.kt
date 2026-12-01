package com.example.lifeos.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.audio.NotificationCategory
import com.example.lifeos.audio.SoundEngine
import com.example.lifeos.audio.SoundPreset
import com.example.lifeos.notifications.ReminderScheduler
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlin.math.roundToInt

@Composable
fun NotificationCenterScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val audioPrefs by vm.audioPrefs.collectAsStateWithLifecycle()
    var hasNotifPerm by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    var ignoringBattery by remember { mutableStateOf(ReminderScheduler.isIgnoringBatteryOptimizations(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = ReminderScheduler.hasNotificationPermission(context)
                ignoringBattery = ReminderScheduler.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var pickingCategory by remember { mutableStateOf<NotificationCategory?>(null) }

    val ringtonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val cat = pickingCategory ?: return@rememberLauncherForActivityResult
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                vm.updateAudioPrefs { prefs ->
                    val cfg = prefs.configFor(cat)
                    prefs.withCategory(cat, cfg.copy(soundKey = SoundPreset.CUSTOM.key, customUri = uri.toString()))
                }
                vm.showMessage("Custom sound saved for ${cat.label}.")
            }
        }
    }

    val enabledCats = NotificationCategory.entries.count { audioPrefs.configFor(it).enabled }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Notification & Sound Center",
                subtitle = "$enabledCats/${NotificationCategory.entries.size} channels active · Snooze ${audioPrefs.snoozeMinutes}m",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            // OS Channel & Reliability Guidance
            LifeosCard(
                accentBorder = if (hasNotifPerm && ignoringBattery) c.accentDim else c.warnLine,
                stripeColor = if (hasNotifPerm && ignoringBattery) c.accent else c.warn,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(
                        icon = Icons.Outlined.NotificationsActive,
                        tint = if (hasNotifPerm) c.accent else c.warn,
                    )
                    Column(Modifier.weight(1f)) {
                        Eyebrow("ANDROID SYSTEM PERMISSIONS & CHANNELS")
                        Text("Alert Delivery & OS Reliability", style = MaterialTheme.typography.titleSmall, color = c.text)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill(
                        if (hasNotifPerm) "Notifications Allowed" else "Permission Needed",
                        if (hasNotifPerm) "accent" else "bad",
                    )
                    StatusPill(
                        if (ignoringBattery) "Battery Unrestricted" else "Battery Optimized",
                        if (ignoringBattery) "accent" else "warn",
                    )
                }
                MutedText("Android 8+ caches channel importance and DND rules inside OS settings once created. Use 'OS Channel' on any category below to adjust system lockscreen or override settings.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "App Notification Settings",
                        icon = Icons.Outlined.Settings,
                        onClick = { ReminderScheduler.openAppNotificationSettings(context) },
                        modifier = Modifier.weight(1f),
                        testTag = "nc_open_app_notif",
                    )
                    if (!ignoringBattery) {
                        SecondaryBtn(
                            label = "Battery Settings",
                            onClick = { ReminderScheduler.openBatteryOptimizationSettings(context) },
                            testTag = "nc_open_battery",
                        )
                    }
                }
            }

            // Global Controls: Master, Vibration, Quiet Hours, Snooze, Repetition
            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("GLOBAL BEHAVIOR & QUIET HOURS")
                NcSwitchRow(
                    title = "Master Sound Alerts",
                    subtitle = "Enable built-in chimes & alarms globally",
                    checked = audioPrefs.masterSoundEnabled,
                    onCheckedChange = { v -> vm.updateAudioPrefs { it.copy(masterSoundEnabled = v) } },
                    testTag = "nc_master_sound",
                )
                NcSwitchRow(
                    title = "Master Vibration",
                    subtitle = "Allow haptic feedback across alerts",
                    checked = audioPrefs.vibrationEnabled,
                    onCheckedChange = { v -> vm.updateAudioPrefs { it.copy(vibrationEnabled = v) } },
                    testTag = "nc_master_vibrate",
                )
                NcSwitchRow(
                    title = "Quiet Hours (${audioPrefs.quietStartHour}:00 → ${audioPrefs.quietEndHour}:00)",
                    subtitle = "Mute reminder sound & vibration overnight",
                    checked = audioPrefs.quietHoursEnabled,
                    onCheckedChange = { v -> vm.updateAudioPrefs { it.copy(quietHoursEnabled = v) } },
                    testTag = "nc_quiet_hours_switch",
                )
                if (audioPrefs.quietHoursEnabled) {
                    Text("Quiet window", style = MaterialTheme.typography.labelMedium, color = c.sub)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(21 to 6, 22 to 7, 23 to 7, 0 to 8).forEach { (s, e) ->
                            FilterChipPill(
                                label = "${s}:00–${e}:00",
                                selected = audioPrefs.quietStartHour == s && audioPrefs.quietEndHour == e,
                                onClick = { vm.updateAudioPrefs { it.copy(quietStartHour = s, quietEndHour = e) } },
                                testTag = "nc_quiet_${s}_$e",
                            )
                        }
                    }
                }

                Text("Snooze Duration (${audioPrefs.snoozeMinutes} min)", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15, 30, 60).forEach { mins ->
                        FilterChipPill(
                            label = "${mins}m",
                            selected = audioPrefs.snoozeMinutes == mins,
                            onClick = { vm.updateAudioPrefs { it.copy(snoozeMinutes = mins) } },
                            testTag = "nc_snooze_$mins",
                        )
                    }
                }

                Text("Repetition Mode", style = MaterialTheme.typography.labelMedium, color = c.sub)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("once" to "Once", "repeat_2" to "Repeat +5m", "daily" to "Daily").forEach { (mode, label) ->
                        FilterChipPill(
                            label = label,
                            selected = audioPrefs.repeatMode == mode,
                            onClick = { vm.updateAudioPrefs { it.copy(repeatMode = mode) } },
                            testTag = "nc_repeat_$mode",
                        )
                    }
                }

                NcSwitchRow(
                    title = "Daily Morning Plan (${audioPrefs.morningHour.toString().padStart(2, '0')}:00)",
                    subtitle = "Scheduled morning operating briefing",
                    checked = audioPrefs.morningBriefEnabled,
                    onCheckedChange = { v -> vm.updateAudioPrefs { it.copy(morningBriefEnabled = v) } },
                    testTag = "nc_morning_brief",
                )
                NcSwitchRow(
                    title = "Evening Review (${audioPrefs.nightHour.toString().padStart(2, '0')}:00)",
                    subtitle = "Scheduled nightly debrief & celebration",
                    checked = audioPrefs.nightCelebrationEnabled,
                    onCheckedChange = { v -> vm.updateAudioPrefs { it.copy(nightCelebrationEnabled = v) } },
                    testTag = "nc_evening_review",
                )
            }

            // All 7 Individual Category Controllers
            SectionHeader(
                title = "Notification Categories",
                subtitle = "$enabledCats of ${NotificationCategory.entries.size} enabled",
            )
            NotificationCategory.entries.forEach { cat ->
                val cfg = audioPrefs.configFor(cat)
                LifeosCard(
                    accentBorder = if (cfg.enabled) c.line else c.bad,
                    stripeColor = if (cfg.enabled) c.accent else c.bad,
                    testTag = "nc_cat_${cat.key}",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(cat.label, style = MaterialTheme.typography.titleMedium, color = c.text)
                            MutedText(cat.description)
                        }
                        Switch(
                            checked = cfg.enabled,
                            onCheckedChange = { enabled ->
                                vm.updateAudioPrefs { it.withCategory(cat, cfg.copy(enabled = enabled)) }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
                            modifier = Modifier.testTag("nc_toggle_${cat.key}"),
                        )
                    }

                    if (cfg.enabled) {
                        Text("Sound (${cfg.soundPreset.label})", style = MaterialTheme.typography.labelMedium, color = c.sub)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SoundPreset.entries.forEach { preset ->
                                FilterChipPill(
                                    label = preset.label,
                                    selected = cfg.soundPreset == preset,
                                    onClick = {
                                        vm.updateAudioPrefs { it.withCategory(cat, cfg.copy(soundKey = preset.key)) }
                                    },
                                    testTag = "nc_sound_${cat.key}_${preset.key}",
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Volume: ${(cfg.volume * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium, color = c.text)
                            FilterChipPill(
                                label = if (cfg.vibrationEnabled) "Vibrate ON" else "Vibrate OFF",
                                selected = cfg.vibrationEnabled,
                                onClick = { vm.updateAudioPrefs { it.withCategory(cat, cfg.copy(vibrationEnabled = !cfg.vibrationEnabled)) } },
                                testTag = "nc_vibrate_${cat.key}",
                            )
                        }
                        Slider(
                            value = cfg.volume,
                            onValueChange = { v -> vm.updateAudioPrefs { it.withCategory(cat, cfg.copy(volume = v)) } },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent),
                        )

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("low" to "Low", "default" to "Normal", "high" to "High").forEach { (prio, lbl) ->
                                FilterChipPill(
                                    label = "Priority: $lbl",
                                    selected = cfg.priority == prio,
                                    onClick = { vm.updateAudioPrefs { it.withCategory(cat, cfg.copy(priority = prio)) } },
                                    testTag = "nc_prio_${cat.key}_$prio",
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SecondaryBtn(
                                label = "Test",
                                icon = Icons.Outlined.VolumeUp,
                                onClick = { SoundEngine.playPreset(context, cfg.soundPreset, cfg.customUri, cfg.volume) },
                                testTag = "nc_test_${cat.key}",
                            )
                            SecondaryBtn(
                                label = "Custom Tone",
                                icon = Icons.Outlined.MusicNote,
                                onClick = {
                                    pickingCategory = cat
                                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select ${cat.label} Sound")
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    }
                                    ringtonePicker.launch(intent)
                                },
                                testTag = "nc_custom_${cat.key}",
                            )
                            SecondaryBtn(
                                label = "OS Channel",
                                icon = Icons.Outlined.Settings,
                                onClick = { ReminderScheduler.openNotificationChannelSettings(context, cat.channelId) },
                                testTag = "nc_channel_${cat.key}",
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NcSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val c = LocalLifeosColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.text)
            MutedText(subtitle)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
            modifier = Modifier.testTag(testTag),
        )
    }
}
