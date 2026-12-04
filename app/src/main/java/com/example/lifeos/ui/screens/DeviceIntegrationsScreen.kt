package com.example.lifeos.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.R
import com.example.lifeos.domain.LocationReminderRule
import com.example.lifeos.os.LifeosQuickSettingsTileService
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun DeviceIntegrationsScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val snapshot by vm.deviceSnapshot.collectAsStateWithLifecycle()
    val locationRules by vm.locationReminderRules.collectAsStateWithLifecycle()
    val devicePrefs by vm.deviceIntegrationPrefs.collectAsStateWithLifecycle()
    val healthStatus by vm.healthConnectStatus.collectAsStateWithLifecycle()

    var newLocLabel by remember { mutableStateOf("") }
    var sleepInput by remember { mutableStateOf("7.5") }
    var activityInput by remember { mutableStateOf("40") }
    var exerciseInput by remember { mutableStateOf("Strength & Mobility") }
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        vm.refreshDeviceIntegrations()
    }

    LaunchedEffect(Unit) { vm.refreshDeviceIntegrations() }

    val connectedCount = snapshot.statuses.count { it.userEnabled && it.permissionGranted && it.availableOnDevice }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Device Integrations",
                subtitle = "$connectedCount/${snapshot.statuses.size} hardware adapters connected",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModuleIconBadge(icon = Icons.Outlined.Devices)
                    Column(Modifier.weight(1f)) {
                        Eyebrow("OPTIONAL SYSTEM & HARDWARE ADAPTERS")
                        Text("On-Device Permissions", style = MaterialTheme.typography.titleSmall, color = c.text)
                    }
                    SecondaryBtn("Refresh", icon = Icons.Outlined.Refresh, onClick = { vm.refreshDeviceIntegrations() }, testTag = "device_refresh_btn")
                }
                Text(
                    "Permissions are requested only when you enable an integration. Denied or unavailable features degrade cleanly offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.text,
                )
            }

            LifeosCard(accentBorder = c.info, stripeColor = c.info, testTag = "device_os_capabilities_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModuleIconBadge(icon = Icons.Outlined.Widgets, tint = c.info, containerColor = c.info.copy(alpha = 0.14f))
                    Column(Modifier.weight(1f)) {
                        Eyebrow("ANDROID OS INTEGRATIONS (ZERO PLAY SERVICES)")
                        Text("Home Widget, Quick Settings Tile & App Shortcuts", style = MaterialTheme.typography.titleSmall, color = c.text)
                    }
                }
                MutedText("Pin the lifeos Mission Widget to your launcher, long-press the app icon for 4 instant shortcuts, or add the 'lifeos Focus' Quick Settings tile.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "Refresh Home Widget",
                        onClick = {
                            vm.syncHomeWidgetSnapshot()
                            vm.showMessage("Synced today's score & mission to Home Widget.")
                        },
                        testTag = "device_sync_widget_btn",
                    )
                    SecondaryBtn(
                        label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Pin Quick Tile" else "QS Tile Info",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                runCatching {
                                    val sbm = context.getSystemService(StatusBarManager::class.java)
                                    sbm?.requestAddTileService(
                                        ComponentName(context, LifeosQuickSettingsTileService::class.java),
                                        "lifeos Focus",
                                        AndroidIcon.createWithResource(context, R.drawable.ic_launcher_foreground),
                                        context.mainExecutor,
                                    ) { code ->
                                        vm.showMessage(if (code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) "lifeos Focus tile added!" else "Swipe notification shade -> Edit tiles -> drag 'lifeos Focus'.")
                                    }
                                }.onFailure { vm.showMessage("Open Quick Settings -> Edit -> add 'lifeos Focus'.") }
                            } else {
                                vm.showMessage("Swipe down twice -> Edit Quick Settings -> drag 'lifeos Focus' tile into your shade.")
                            }
                        },
                        testTag = "device_pin_qs_tile_btn",
                    )
                }
            }

            snapshot.statuses.forEach { st ->
                val enabled = st.userEnabled && devicePrefs.isEnabled(st.id)
                val tone = when {
                    !enabled -> "neutral"
                    st.permissionGranted && st.availableOnDevice -> "accent"
                    !st.availableOnDevice -> "neutral"
                    else -> "warn"
                }
                val stripe = when {
                    !enabled -> c.muted
                    st.permissionGranted && st.availableOnDevice -> c.accent
                    !st.availableOnDevice -> c.muted
                    else -> c.warn
                }
                val label = when {
                    !enabled -> "Revoked"
                    !st.availableOnDevice -> "Unavailable"
                    st.permissionGranted -> "Connected"
                    else -> "Permission Needed"
                }
                LifeosCard(stripeColor = stripe, testTag = "device_status_${st.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(st.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                            StatusPill(label, tone)
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { vm.setDeviceAdapterEnabled(st.id, it) },
                            modifier = Modifier.testTag("device_toggle_${st.id}"),
                        )
                    }
                    Text(
                        text = if (enabled) st.summary else "Adapter revoked by user preference. Local-only fallback active.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.text,
                    )
                    MutedText("Fallback: ${st.degradedFallback}")
                    if (enabled && !st.permissionGranted && st.permissionName != null) {
                        PrimaryBtn(
                            label = "Grant Permission",
                            icon = Icons.Outlined.Security,
                            onClick = { permLauncher.launch(st.permissionName) },
                            testTag = "device_grant_${st.id}",
                        )
                    } else if (enabled && st.id == "usage_stats" && !st.permissionGranted) {
                        SecondaryBtn("Open Usage Access", onClick = { vm.deviceService.openUsageAccessSettings() }, testTag = "device_usage_settings_btn")
                    }
                }
            }

            if (snapshot.calendarEvents.isNotEmpty()) {
                Eyebrow("SYNCED ANDROID CALENDAR (${snapshot.calendarEvents.size})")
                snapshot.calendarEvents.take(8).forEach { ev ->
                    LifeosCard {
                        Text(ev.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                        MutedText("${fmt.format(Date(ev.startMs))}${if (ev.location.isNotBlank()) " · ${ev.location}" else ""}")
                    }
                }
            }

            if (snapshot.usageSummary.available) {
                Eyebrow("TODAY'S USAGE BALANCE")
                LifeosCard {
                    Text("${snapshot.usageSummary.totalForegroundMinutesToday}m total foreground time", style = MaterialTheme.typography.titleMedium, color = c.text)
                    snapshot.usageSummary.topPackages.forEach { (pkg, mins) ->
                        MutedText("• $pkg: ${mins}m")
                    }
                }
            }

            Eyebrow("FOREGROUND COARSE LOCATION REMINDER ZONES")
            LifeosCard {
                LifeosTextField(newLocLabel, { newLocLabel = it }, "Place label (e.g. Library, Office, Gym)", testTag = "device_loc_input")
                SecondaryBtn(
                    label = "Add Location Zone",
                    icon = Icons.Outlined.Add,
                    enabled = newLocLabel.isNotBlank(),
                    onClick = {
                        val next = locationRules + LocationReminderRule(UUID.randomUUID().toString(), newLocLabel.trim())
                        vm.saveLocationReminderRules(next)
                        newLocLabel = ""
                    },
                    testTag = "device_add_loc_btn",
                )
                locationRules.forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.label, style = MaterialTheme.typography.bodyMedium, color = c.text)
                            MutedText("Radius ${r.radiusMeters}m (foreground check)")
                        }
                        Switch(checked = r.enabled, onCheckedChange = { on ->
                            vm.saveLocationReminderRules(locationRules.map { if (it.id == r.id) it.copy(enabled = on) else it })
                        })
                    }
                }
            }

            Eyebrow("HEALTH & WELLNESS CONNECT (PRIVACY-GATED)")
            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, testTag = "device_health_connect_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(healthStatus.availability.label, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                    StatusPill(if (healthStatus.availableOnDevice) "Available" else "Manual Fallback", if (healthStatus.availableOnDevice) "accent" else "info")
                }
                MutedText(healthStatus.summary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include health metrics in AI prompts (opt-in)", style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                    Switch(
                        checked = healthStatus.privacyAiOptIn,
                        onCheckedChange = { vm.setHealthAiOptIn(it) },
                        modifier = Modifier.testTag("device_health_ai_switch"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeosTextField(sleepInput, { sleepInput = it }, "Sleep (hrs)", modifier = Modifier.weight(1f))
                    LifeosTextField(activityInput, { activityInput = it }, "Activity (min)", modifier = Modifier.weight(1f))
                }
                LifeosTextField(exerciseInput, { exerciseInput = it }, "Exercise / Nutrition note")
                PrimaryBtn(
                    label = "Log Health Check-In Locally",
                    onClick = {
                        vm.logLocalHealthCheckin(
                            sleepHours = sleepInput.toDoubleOrNull(),
                            activityMinutes = activityInput.toIntOrNull(),
                            exerciseNote = exerciseInput,
                        )
                    },
                    testTag = "device_health_log_btn",
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
