package com.example.lifeos.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.db.BackupValidationReport
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.DatabaseIntegrityReport
import com.example.lifeos.data.remote.GeminiClient
import com.example.lifeos.data.security.BiometricHelper
import com.example.lifeos.domain.LifeXFeatureFlag
import com.example.lifeos.domain.dateKeyFromMillis
import com.example.lifeos.domain.todayDateKey
import com.example.lifeos.ui.components.DangerBtn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.AccentTheme
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val accentTheme by vm.accentTheme.collectAsStateWithLifecycle()
    val reducedMotion by vm.reducedMotion.collectAsStateWithLifecycle()
    val appLockEnabled by vm.appLockEnabled.collectAsStateWithLifecycle()
    val geminiModel by vm.geminiModel.collectAsStateWithLifecycle()
    val geminiKeyMasked by vm.geminiKeyMasked.collectAsStateWithLifecycle()
    val hasGeminiKey by vm.hasGeminiKey.collectAsStateWithLifecycle()
    val serverUrl by vm.serverUrl.collectAsStateWithLifecycle()
    val sessionEmail by vm.sessionEmail.collectAsStateWithLifecycle()
    val pendingCount by vm.pendingCount.collectAsStateWithLifecycle()
    val audioPrefs by vm.audioPrefs.collectAsStateWithLifecycle()
    val celebrationPrefs by vm.celebrationPrefs.collectAsStateWithLifecycle()
    val privacy by vm.intelligencePrivacy.collectAsStateWithLifecycle()
    val snapshots by vm.autoBackupSnapshots.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val syncStrategy by vm.syncConflictStrategy.collectAsStateWithLifecycle()
    val offlineQueueCount by vm.offlineQueueCount.collectAsStateWithLifecycle()
    val syncInProgress by vm.syncInProgress.collectAsStateWithLifecycle()
    val lastSyncSummary by vm.lastSyncSummary.collectAsStateWithLifecycle()
    val featureFlags by vm.featureFlagsX.collectAsStateWithLifecycle()
    val rollbackCheckpoints by vm.rollbackCheckpoints.collectAsStateWithLifecycle()

    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeyError by remember { mutableStateOf<String?>(null) }
    var serverUrlInput by remember(serverUrl) { mutableStateOf(serverUrl) }
    var serverTestStatus by remember { mutableStateOf<String?>(null) }
    var testingServer by remember { mutableStateOf(false) }

    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingRestorePassphrase by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedRawToDecrypt by remember { mutableStateOf<String?>(null) }
    var showEncryptedExportDialog by remember { mutableStateOf(false) }
    var exportPassphraseForSave by remember { mutableStateOf<String?>(null) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreReport by remember { mutableStateOf<BackupValidationReport?>(null) }
    var integrityReport by remember { mutableStateOf<DatabaseIntegrityReport?>(null) }
    var showAuditDialog by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val payload = vm.exportJsonBackup()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                }.onSuccess { vm.showMessage("JSON backup exported (Vault secrets excluded).") }
                    .onFailure { err -> vm.showMessage(err.message ?: "Backup write failed.") }
            }
        }
    }

    val exportEncryptedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val pass = exportPassphraseForSave
        exportPassphraseForSave = null
        if (uri != null && !pass.isNullOrBlank()) {
            scope.launch {
                vm.exportEncryptedBackup(pass)
                    .onSuccess { cipherPayload ->
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { it.write(cipherPayload.toByteArray(Charsets.UTF_8)) }
                        }.onSuccess { vm.showMessage("AES-256-GCM encrypted backup exported.") }
                            .onFailure { err -> vm.showMessage(err.message ?: "Encrypted backup write failed.") }
                    }
                    .onFailure { err -> vm.showMessage(err.message ?: "Encryption failed.") }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: "" }.getOrNull()
                if (raw.isNullOrBlank()) {
                    vm.showMessage("Could not read selected backup file.")
                } else if (vm.isEncryptedBackupPayload(raw)) {
                    pendingEncryptedRawToDecrypt = raw
                } else {
                    pendingRestorePassphrase = null
                    pendingRestoreJson = raw
                    pendingRestoreReport = vm.validateJsonBackup(raw)
                }
            }
        }
    }

    val importPortableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: "" }.getOrNull().orEmpty()
                val hint = uri.lastPathSegment ?: "import.txt"
                vm.importPortableFile(raw, hint)
            }
        }
    }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Settings", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Notification & Sound Center Shortcut + Quick Toggles
            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("NOTIFICATIONS, SOUND & RITUALS")
                SettingToggleRow("Master Sound Alerts", "Chimes, timer audio & alarms", audioPrefs.masterSoundEnabled, { v -> vm.updateAudioPrefs { it.copy(masterSoundEnabled = v) } }, "settings_master_sound_switch")
                SettingToggleRow("Haptic Vibration", "Vibrate alongside timer & alarms", audioPrefs.vibrationEnabled, { v -> vm.updateAudioPrefs { it.copy(vibrationEnabled = v) } }, "settings_vibration_switch")
                PrimaryBtn(
                    label = "Open Notification & Sound Center",
                    icon = Icons.Outlined.NotificationsActive,
                    onClick = { onNavigate(Route.NotificationCenter) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_open_notification_center",
                )
            }

            // Daily Celebration Engine Controls
            LifeosCard {
                Eyebrow("CELEBRATION ENGINE")
                SettingToggleRow("Daily Celebrations", "Celebrate milestones, streaks & targets once per event", celebrationPrefs.enabled, { vm.setCelebrationPrefs(celebrationPrefs.copy(enabled = it)) }, "settings_celebration_enabled")
                SettingToggleRow("Visual Confetti Effects", "Turn off for reduced-motion mode", celebrationPrefs.visualEffectsEnabled, { vm.setCelebrationPrefs(celebrationPrefs.copy(visualEffectsEnabled = it)) }, "settings_celebration_visuals")
                SettingToggleRow("Celebration Sound", "Play chime during victories", celebrationPrefs.soundEnabled, { vm.setCelebrationPrefs(celebrationPrefs.copy(soundEnabled = it)) }, "settings_celebration_sound_switch")
                SettingToggleRow("Task & Daily Targets", "Trigger on task completions & daily targets", celebrationPrefs.celebrateTasks && celebrationPrefs.celebrateDailyTargets, {
                    vm.setCelebrationPrefs(celebrationPrefs.copy(celebrateTasks = it, celebrateDailyTargets = it))
                })
                SettingToggleRow("Habit, Goal & Weekly Wins", "Trigger on streaks, milestones & 85%+ weeks", celebrationPrefs.celebrateHabitMilestones && celebrationPrefs.celebrateGoalMilestones, {
                    vm.setCelebrationPrefs(celebrationPrefs.copy(celebrateHabitMilestones = it, celebrateGoalMilestones = it, celebrateWeeklyAchievements = it))
                })
            }

            LifeosCard(elevated = true) {
                Eyebrow("APPEARANCE & MOTION")
                MutedText("Surface theme")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).testTag("settings_theme_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChipPill(mode.label, themeMode == mode, { vm.setThemeMode(mode) }, testTag = "settings_theme_${mode.key}")
                    }
                }
                MutedText("Accent signature")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).testTag("settings_accent_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccentTheme.entries.forEach { accent ->
                        val selected = accentTheme == accent
                        val swatchColor = if (c.isDark) accent.darkAccent else accent.lightAccent
                        androidx.compose.material3.Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { vm.setAccentTheme(accent) }
                                .testTag("settings_accent_${accent.key}"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) c.accentSoft else c.surface2,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) c.accent else c.line),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, c.text.copy(alpha = 0.25f), CircleShape),
                                )
                                Text(
                                    text = accent.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) c.accent else c.sub,
                                )
                            }
                        }
                    }
                }
                SettingToggleRow(
                    title = "Reduced Motion",
                    subtitle = "Disable chart sweeps, screen fades, and pulse animations",
                    checked = reducedMotion,
                    onCheckedChange = { vm.setReducedMotion(it) },
                    testTag = "settings_reduced_motion_switch",
                )
            }

            LifeosCard {
                Eyebrow("SECURITY")
                SettingToggleRow(
                    title = "App Lock",
                    subtitle = "Require biometric or device credential after 30s in background.",
                    checked = appLockEnabled,
                    onCheckedChange = { enable ->
                        if (enable && activity != null) {
                            BiometricHelper.authenticate(
                                activity, "Enable LIFEOS App Lock", "Confirm device authentication",
                                onSuccess = { vm.setAppLockEnabled(true) },
                                onError = { msg -> vm.showMessage(msg) },
                            )
                        } else vm.setAppLockEnabled(false)
                    },
                    testTag = "settings_applock_switch",
                )
            }

            LifeosCard {
                Eyebrow("GEMINI KEY & INTELLIGENCE PRIVACY (9 MODULES)")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Stored key", style = MaterialTheme.typography.titleMedium, color = c.text)
                    StatusPill(geminiKeyMasked, if (hasGeminiKey) "accent" else "warn")
                }
                MutedText("API key stays encrypted in EncryptedSharedPreferences. Toggle exactly which LIFEOS modules AI & Intelligence read.")
                LifeosTextField(apiKeyInput, { apiKeyInput = it; apiKeyError = null }, "Paste Gemini API key", isPassword = true, testTag = "settings_gemini_key_input")
                if (apiKeyError != null) Text(apiKeyError!!, color = c.badText, style = MaterialTheme.typography.bodyMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn("Save key", {
                        vm.saveGeminiKey(apiKeyInput)
                            .onSuccess { apiKeyInput = ""; apiKeyError = null; vm.showMessage("Gemini API key saved securely.") }
                            .onFailure { apiKeyError = it.message }
                    }, modifier = Modifier.weight(1f), testTag = "settings_gemini_save_btn")
                    if (hasGeminiKey) DangerBtn("Clear key", { vm.clearGeminiKey() }, testTag = "settings_gemini_clear_btn")
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GeminiClient.MODELS.forEach { m ->
                        FilterChipPill(m, geminiModel == m, { vm.setGeminiModel(m) }, testTag = "settings_model_$m")
                    }
                }

                SettingToggleRow("Goals & Milestones", "Include active goals & deadlines", privacy.allowGoals, { vm.setIntelligencePrivacy(privacy.copy(allowGoals = it)) })
                SettingToggleRow("Tasks & Planner", "Include open & overdue tasks", privacy.allowTasks, { vm.setIntelligencePrivacy(privacy.copy(allowTasks = it)) })
                SettingToggleRow("Habits & Streaks", "Include habits & consistency", privacy.allowHabits, { vm.setIntelligencePrivacy(privacy.copy(allowHabits = it)) })
                SettingToggleRow("Focus Sessions", "Include 7d focus duration", privacy.allowFocus, { vm.setIntelligencePrivacy(privacy.copy(allowFocus = it)) })
                SettingToggleRow("Wellbeing Check-ins", "Energy, stress & sleep averages", privacy.allowWellbeing, { vm.setIntelligencePrivacy(privacy.copy(allowWellbeing = it)) }, "settings_privacy_wellbeing")
                SettingToggleRow("Finance Totals", "Aggregated cash flow (never Vault secrets)", privacy.allowFinance, { vm.setIntelligencePrivacy(privacy.copy(allowFinance = it)) }, "settings_privacy_finance")
                SettingToggleRow("Questionnaires", "Completed assessment summaries", privacy.allowQuestionnaires, { vm.setIntelligencePrivacy(privacy.copy(allowQuestionnaires = it)) })
                SettingToggleRow("Second Brain Notes", "Recent note titles & tags", privacy.allowSecondBrain, { vm.setIntelligencePrivacy(privacy.copy(allowSecondBrain = it)) }, "settings_privacy_notes")
                SettingToggleRow("Wisdom & Reflections", "Daily review wins & fear worksheets", privacy.allowWisdomReflections, { vm.setIntelligencePrivacy(privacy.copy(allowWisdomReflections = it)) })
            }

            LifeosCard {
                Eyebrow("SELF-HOSTED SERVER CONNECTION & SYNC CONFLICT POLICY")
                MutedText(
                    (if (sessionEmail.isNotBlank()) "Signed in as $sessionEmail" else "Optional companion server for sync.") +
                        " · $offlineQueueCount queued offline request(s)",
                )
                LifeosTextField(serverUrlInput, { serverUrlInput = it; serverTestStatus = null }, "API base URL", placeholder = "http://192.168.1.20:4000/api/v1", testTag = "settings_server_url_input")
                if (serverTestStatus != null) Text(serverTestStatus!!, style = MaterialTheme.typography.bodyMedium, color = c.sub)
                lastSyncSummary?.let { sum ->
                    Text(
                        sum.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (sum.errorMessage != null) c.warn else c.accent,
                    )
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn("Save URL", { vm.updateServerUrl(serverUrlInput).onSuccess { serverTestStatus = "Saved URL: $it" }.onFailure { serverTestStatus = it.message } }, testTag = "settings_server_save_btn")
                    SecondaryBtn(if (testingServer) "Testing…" else "Test", enabled = !testingServer, onClick = {
                        testingServer = true
                        scope.launch { serverTestStatus = vm.testServerConnection(serverUrlInput).second; testingServer = false }
                    }, testTag = "settings_server_test_btn")
                    SecondaryBtn(if (syncInProgress) "Syncing…" else "Sync Now", icon = Icons.Outlined.CloudSync, enabled = !syncInProgress, onClick = { vm.triggerImmediateSync() }, testTag = "settings_sync_now_btn")
                    SecondaryBtn("Account", { onNavigate(Route.Account) }, testTag = "settings_account_btn")
                }
                Eyebrow("SYNC CONFLICT RESOLUTION STRATEGY")
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .testTag("settings_sync_strategy_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConflictStrategy.entries.forEach { st ->
                        FilterChipPill(
                            label = when (st) {
                                ConflictStrategy.NEWEST_WINS -> "Newest Wins"
                                ConflictStrategy.KEEP_LOCAL -> "Keep Local"
                                ConflictStrategy.OVERWRITE_LOCAL -> "Overwrite Local"
                            },
                            selected = syncStrategy == st,
                            onClick = { vm.setSyncConflictStrategy(st) },
                            testTag = "settings_sync_strategy_${st.name.lowercase()}",
                        )
                    }
                }
            }

            LifeosCard {
                Eyebrow("DATA, ENCRYPTED BACKUPS & INTEGRITY")
                MutedText("Local Room store · $pendingCount pending sync · ${snapshots.size} local auto-backup(s)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn("Export JSON", icon = Icons.Outlined.Backup, onClick = { exportJsonLauncher.launch("lifeos-backup-${todayDateKey()}.json") }, modifier = Modifier.weight(1f), testTag = "settings_export_json_btn")
                    SecondaryBtn("Restore File", icon = Icons.Outlined.Restore, onClick = { importJsonLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) }, modifier = Modifier.weight(1f), testTag = "settings_import_json_btn")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn("Encrypted Export", icon = Icons.Outlined.Backup, onClick = { showEncryptedExportDialog = true }, modifier = Modifier.weight(1f), testTag = "settings_export_encrypted_btn")
                    SecondaryBtn("Snapshot Now", onClick = {
                        scope.launch {
                            vm.createAutoBackupNow()
                                .onSuccess { snap -> vm.showMessage("Saved ${snap.fileName}") }
                                .onFailure { vm.showMessage(it.message ?: "Snapshot failed") }
                        }
                    }, modifier = Modifier.weight(1f), testTag = "settings_snapshot_now_btn")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn("Share CSV", icon = Icons.Outlined.Share, onClick = {
                        vm.shareCsvExport()?.let { context.startActivity(android.content.Intent.createChooser(it, "Share LIFEOS CSV")) }
                    }, modifier = Modifier.weight(1f), testTag = "settings_export_csv_btn")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuietBtn("Integrity Check", icon = Icons.Outlined.FactCheck, onClick = {
                        scope.launch { integrityReport = vm.checkDatabaseIntegrity() }
                    }, testTag = "settings_integrity_btn")
                    QuietBtn("Audit Logs (${auditLogs.size})", icon = Icons.Outlined.History, onClick = { showAuditDialog = true }, testTag = "settings_audit_btn")
                }
                if (snapshots.isNotEmpty()) {
                    snapshots.take(3).forEach { snap ->
                        LifeosCard(backgroundColor = c.surface2, onClick = {
                            val raw = vm.readAutoBackupSnapshot(snap.fileName)
                            if (raw != null) {
                                pendingRestorePassphrase = null
                                pendingRestoreJson = raw
                                pendingRestoreReport = vm.validateJsonBackup(raw)
                            }
                        }) {
                            Text("${snap.fileName} · ${dateKeyFromMillis(snap.timestampMs)}", style = MaterialTheme.typography.titleSmall, color = c.text)
                            MutedText("${snap.sizeBytes} bytes · Tap to inspect & restore")
                        }
                    }
                }
            }

            LifeosCard(accentBorder = c.info, stripeColor = c.info, testTag = "settings_portable_import_card") {
                Eyebrow("PORTABLE PERSONAL DATA IMPORT (.ICS / .MD / .JSON)")
                MutedText("Permission-free offline import via Android Document Picker. Imports calendar events into Planner and Markdown notes + checklists into Second Brain.")
                SecondaryBtn(
                    label = "Import .ics, .md, or .json",
                    icon = Icons.Outlined.Restore,
                    onClick = { importPortableLauncher.launch(arrayOf("text/calendar", "text/markdown", "text/plain", "application/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_import_portable_btn",
                )
            }

            LifeosCard(accentBorder = c.accentDim, stripeColor = c.accent, testTag = "settings_feature_flags_card") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("LIFEOS X FEATURE FLAGS & ROLLBACK")
                    StatusPill("${LifeXFeatureFlag.entries.count { featureFlags.isEnabled(it) }}/${LifeXFeatureFlag.entries.size} On", "accent")
                }
                MutedText("Disable any module without breaking core Tasks, Goals, Habits, or Backups. Toggle changes save an automatic rollback checkpoint.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn(
                        label = "Save Checkpoint",
                        onClick = { scope.launch { vm.saveRollbackCheckpoint("Manual checkpoint (${todayDateKey()})") } },
                        modifier = Modifier.weight(1f),
                        testTag = "settings_save_checkpoint_btn",
                    )
                    SecondaryBtn(
                        label = "Rollback (${rollbackCheckpoints.size})",
                        enabled = rollbackCheckpoints.isNotEmpty(),
                        onClick = { scope.launch { vm.restoreLatestRollbackCheckpoint() } },
                        modifier = Modifier.weight(1f),
                        testTag = "settings_rollback_btn",
                    )
                }
                LifeXFeatureFlag.entries.forEach { flag ->
                    SettingToggleRow(
                        title = flag.title,
                        subtitle = "${flag.phaseGroup} · ${flag.description}",
                        checked = featureFlags.isEnabled(flag),
                        onCheckedChange = { on -> scope.launch { vm.toggleFeatureFlag(flag, on) } },
                        testTag = "flag_switch_${flag.key}",
                    )
                }
            }

            LifeosCard(accentBorder = c.bad, backgroundColor = c.badBg) {
                Eyebrow("DANGER ZONE — SECURE DATA WIPE", color = c.badText)
                MutedText("Permanently erase all Room tables, encrypted Vault secrets, API keys, and local backup snapshots.")
                DangerBtn(
                    label = "Secure Wipe All Local Data",
                    onClick = { showWipeConfirmDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_wipe_all_btn",
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showEncryptedExportDialog) {
        EncryptedBackupPassphraseDialog(
            title = "Encrypt Backup (AES-256-GCM)",
            subtitle = "Enter a passphrase to encrypt your backup with PBKDF2-HMAC-SHA256 + AES-256-GCM.",
            confirmLabel = "Encrypt & Save",
            inputTestTag = "backup_encrypt_passphrase_input",
            confirmTestTag = "backup_encrypt_confirm_btn",
            onConfirm = { pass ->
                showEncryptedExportDialog = false
                exportPassphraseForSave = pass
                exportEncryptedLauncher.launch("lifeos-backup-${todayDateKey()}.lifeosenc")
            },
            onDismiss = { showEncryptedExportDialog = false },
        )
    }

    pendingEncryptedRawToDecrypt?.let { encryptedRaw ->
        EncryptedBackupPassphraseDialog(
            title = "Decrypt Backup File",
            subtitle = "Enter the passphrase used when exporting this encrypted LIFEOS backup.",
            confirmLabel = "Decrypt & Inspect",
            inputTestTag = "backup_decrypt_passphrase_input",
            confirmTestTag = "backup_decrypt_confirm_btn",
            onConfirm = { pass ->
                val (plain, report) = vm.decryptAndValidateBackup(encryptedRaw, pass)
                if (plain != null) {
                    pendingEncryptedRawToDecrypt = null
                    pendingRestorePassphrase = pass
                    pendingRestoreJson = encryptedRaw
                    pendingRestoreReport = report
                } else {
                    vm.showMessage(report.errors.firstOrNull() ?: "Decryption failed.")
                }
            },
            onDismiss = { pendingEncryptedRawToDecrypt = null },
        )
    }

    if (showWipeConfirmDialog) {
        SecureWipeConfirmDialog(
            onConfirmWipe = {
                showWipeConfirmDialog = false
                scope.launch { vm.secureWipeAllData() }
            },
            onDismiss = { showWipeConfirmDialog = false },
        )
    }

    pendingRestoreReport?.let { report ->
        BackupPreviewRestoreDialog(
            report = report,
            onConfirmRestore = { strategy ->
                val raw = pendingRestoreJson
                val pass = pendingRestorePassphrase
                pendingRestoreJson = null
                pendingRestorePassphrase = null
                pendingRestoreReport = null
                if (raw != null) {
                    scope.launch {
                        vm.importMaybeEncryptedBackup(raw, pass, strategy)
                            .onSuccess { count -> vm.showMessage("Restored $count records ($strategy).") }
                            .onFailure { err -> vm.showMessage(err.message ?: "Restore failed.") }
                    }
                }
            },
            onDismiss = { pendingRestoreJson = null; pendingRestorePassphrase = null; pendingRestoreReport = null },
        )
    }

    integrityReport?.let { rep ->
        IntegrityReportDialog(report = rep, onDismiss = { integrityReport = null })
    }

    if (showAuditDialog) {
        AuditLogsDialog(logs = auditLogs, onDismiss = { showAuditDialog = false })
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    val c = LocalLifeosColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.text)
            MutedText(subtitle)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

