package com.example.lifeos.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.remote.CloudSessionInfo
import com.example.lifeos.data.remote.OAuthProviderInfo
import com.example.lifeos.ui.components.DangerBtn
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.navigation.Route
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

@Composable
fun AccountScreen(
    vm: LifeosViewModel,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val sessionEmail by vm.sessionEmail.collectAsStateWithLifecycle()
    val serverUrl by vm.serverUrl.collectAsStateWithLifecycle()
    val syncInProgress by vm.syncInProgress.collectAsStateWithLifecycle()
    val lastSyncSummary by vm.lastSyncSummary.collectAsStateWithLifecycle()
    val pendingCount by vm.pendingCount.collectAsStateWithLifecycle()

    var isRegister by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var requiresMfa by remember { mutableStateOf(false) }
    var mfaCode by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var providers by remember { mutableStateOf<List<OAuthProviderInfo>>(emptyList()) }
    var activeSessions by remember { mutableStateOf<List<CloudSessionInfo>>(emptyList()) }
    var sessionsError by remember { mutableStateOf<String?>(null) }
    var loadingSessions by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(serverUrl) {
        providers = vm.fetchOauthProviders()
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "Cloud Account",
                subtitle = if (sessionEmail.isNotBlank()) "Signed in as $sessionEmail" else "Optional self-hosted sync",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(
                accentBorder = c.accentDim,
                stripeColor = if (sessionEmail.isNotBlank()) c.accent else c.info,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(
                        icon = if (sessionEmail.isNotBlank()) Icons.Outlined.CloudDone else Icons.Outlined.AccountCircle,
                        tint = if (sessionEmail.isNotBlank()) c.accent else c.info,
                    )
                    Column(Modifier.weight(1f)) {
                        Eyebrow("SERVER ENDPOINT")
                        Text(serverUrl, style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                }
                if (sessionEmail.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Signed in: $sessionEmail", style = MaterialTheme.typography.titleMedium, color = c.accent)
                        StatusPill("Connected", "accent")
                    }
                    DangerBtn(
                        label = "Sign out",
                        onClick = { scope.launch { vm.logoutServer() } },
                        testTag = "account_logout_btn",
                    )
                } else {
                    MutedText("Optional self-hosted LIFEOS backend account. All offline features work without an account.")
                    SecondaryBtn("Configure Server URL", { onNavigate(Route.Settings) }, testTag = "account_settings_btn")
                }
            }

            if (sessionEmail.isNotBlank()) {
                LifeosCard(elevated = true, testTag = "account_sync_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("SQLITE CLOUD MERGE & SYNC")
                        val tone = when {
                            syncInProgress -> "info"
                            lastSyncSummary?.errorMessage != null -> "warn"
                            lastSyncSummary != null -> "accent"
                            else -> "info"
                        }
                        val pillLabel = when {
                            syncInProgress -> "Syncing…"
                            lastSyncSummary?.errorMessage != null -> "Attention"
                            lastSyncSummary != null -> "Merged"
                            else -> "Ready"
                        }
                        StatusPill(pillLabel, tone)
                    }
                    MutedText("$pendingCount local item(s) waiting to sync · Mode: Two-Way Auto-Merge (both places stay synced)")
                    lastSyncSummary?.let { sum ->
                        Text(sum.message, style = MaterialTheme.typography.bodyMedium, color = if (sum.errorMessage != null) c.warn else c.text)
                    } ?: MutedText("Existing offline SQLite records automatically merge and copy both ways with your cloud account.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryBtn(
                            label = if (syncInProgress) "Syncing…" else "Sync & Merge Now",
                            icon = Icons.Outlined.CloudSync,
                            enabled = !syncInProgress,
                            onClick = { vm.triggerImmediateSync() },
                            modifier = Modifier.weight(1f),
                            testTag = "account_sync_now_btn",
                        )
                        SecondaryBtn(
                            label = "Server Setup",
                            onClick = { onNavigate(Route.Settings) },
                            testTag = "account_sync_policy_btn",
                        )
                    }
                }

                LifeosCard(stripeColor = c.info, testTag = "account_sessions_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(Icons.Outlined.Security, contentDescription = "Active Sessions", tint = c.info)
                            Eyebrow("ACTIVE CLOUD SESSIONS")
                        }
                        SecondaryBtn(
                            label = if (loadingSessions) "Loading…" else "Refresh Sessions",
                            icon = Icons.Outlined.Refresh,
                            enabled = !loadingSessions,
                            onClick = {
                                loadingSessions = true
                                sessionsError = null
                                scope.launch {
                                    vm.fetchCloudSessions()
                                        .onSuccess { activeSessions = it }
                                        .onFailure { sessionsError = it.message ?: "Sessions endpoint unavailable." }
                                    loadingSessions = false
                                }
                            },
                            testTag = "account_sessions_refresh_btn",
                        )
                    }
                    sessionsError?.let { err -> MutedText(err) }
                    if (activeSessions.isEmpty() && sessionsError == null) {
                        MutedText("Tap Refresh Sessions to inspect active signed-in devices or revoke tokens remotely.")
                    } else {
                        activeSessions.forEach { sess ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = sess.device + if (sess.current) " (This Device)" else "",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.text,
                                    )
                                    MutedText(listOfNotNull(sess.ip.takeIf { it.isNotBlank() }, sess.lastUsedAt.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { sess.id })
                                }
                                if (!sess.current) {
                                    DangerBtn(
                                        label = "Revoke",
                                        onClick = {
                                            scope.launch {
                                                vm.revokeCloudSession(sess.id)
                                                    .onSuccess { activeSessions = activeSessions.filterNot { it.id == sess.id } }
                                                    .onFailure { sessionsError = it.message }
                                            }
                                        },
                                        testTag = "account_revoke_session_${sess.id}",
                                    )
                                } else {
                                    StatusPill("Current", "accent")
                                }
                            }
                        }
                    }
                }

                LifeosCard(accentBorder = c.bad, stripeColor = c.bad, testTag = "account_delete_card") {
                    Eyebrow("CLOUD ACCOUNT SECURITY", color = c.badText)
                    MutedText("Permanently delete your remote cloud account and server tokens. Your local SQLite records stay intact unless you wipe them in Settings.")
                    DangerBtn(
                        label = "Delete Cloud Account",
                        onClick = { showDeleteAccountConfirm = true },
                        testTag = "account_delete_btn",
                    )
                }
            }

            if (showDeleteAccountConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteAccountConfirm = false },
                    containerColor = c.surface,
                    title = { Text("Delete Cloud Account?", color = c.text) },
                    text = {
                        Text(
                            "This removes your account and synced cloud data from $serverUrl. Local SQLite data on this device will be preserved.",
                            color = c.sub,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteAccountConfirm = false
                                scope.launch {
                                    vm.deleteCloudAccount()
                                        .onFailure { vm.showMessage(it.message ?: "Cloud account deletion failed.") }
                                }
                            },
                            modifier = Modifier.testTag("account_delete_confirm_btn"),
                        ) { Text("Delete Account", color = c.badText) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteAccountConfirm = false }) { Text("Cancel", color = c.muted) }
                    },
                )
            }

            if (sessionEmail.isBlank()) {
                LifeosCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChipPill("Sign in", !isRegister, { isRegister = false; requiresMfa = false; statusMsg = null; statusIsError = false }, testTag = "account_tab_login")
                        FilterChipPill("Create account", isRegister, { isRegister = true; requiresMfa = false; statusMsg = null; statusIsError = false }, testTag = "account_tab_register")
                    }

                    if (requiresMfa) {
                        LifeosTextField(mfaCode, { mfaCode = it }, "6-digit MFA code", keyboardType = KeyboardType.Number, testTag = "account_mfa_input")
                        if (statusMsg != null) Text(statusMsg!!, color = if (statusIsError) c.badText else c.accent, style = MaterialTheme.typography.bodyMedium)
                        PrimaryBtn(
                            label = if (busy) "Verifying…" else "Verify MFA",
                            enabled = !busy && mfaCode.isNotBlank(),
                            onClick = {
                                busy = true
                                scope.launch {
                                    vm.verifyMfa(mfaCode)
                                        .onSuccess {
                                            requiresMfa = false
                                            statusIsError = false
                                            statusMsg = vm.lastSyncSummary.value?.message ?: "Signed in & merged."
                                        }
                                        .onFailure {
                                            statusIsError = true
                                            statusMsg = it.message
                                        }
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "account_mfa_btn",
                        )
                    } else {
                        if (isRegister) {
                            LifeosTextField(displayName, { displayName = it }, "Display name", testTag = "account_name_input")
                        }
                        LifeosTextField(email, { email = it }, "Email", keyboardType = KeyboardType.Email, testTag = "account_email_input")
                        LifeosTextField(password, { password = it }, "Password", isPassword = true, testTag = "account_pass_input")
                        if (statusMsg != null) Text(statusMsg!!, color = if (statusIsError) c.badText else c.accent, style = MaterialTheme.typography.bodyMedium)

                        PrimaryBtn(
                            label = if (busy) "Signing in & merging…" else if (isRegister) "Register & Merge" else "Sign in & Merge",
                            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                            onClick = {
                                busy = true; statusMsg = null; statusIsError = false
                                scope.launch {
                                    val res = if (isRegister) vm.registerServer(email, password, displayName)
                                    else vm.loginServer(email, password)
                                    res.onSuccess { auth ->
                                        if (auth.requiresMfa) {
                                            requiresMfa = true
                                            statusIsError = false
                                            statusMsg = "Enter your MFA verification code."
                                        } else {
                                            statusIsError = false
                                            statusMsg = vm.lastSyncSummary.value?.message ?: "Signed in & synced."
                                        }
                                    }.onFailure {
                                        statusIsError = true
                                        statusMsg = it.message
                                    }
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "account_submit_btn",
                        )
                    }
                }

                if (providers.isNotEmpty()) {
                    LifeosCard {
                        Eyebrow("OAUTH PROVIDERS")
                        providers.forEach { p ->
                            SecondaryBtn(
                                label = "Continue with ${p.label}",
                                icon = Icons.Outlined.OpenInBrowser,
                                onClick = {
                                    val url = vm.apiClient.oauthStartUrl(p.id)
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "oauth_provider_${p.id}",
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
fun ServerEndpointScreen(
    vm: LifeosViewModel,
    title: String,
    eyebrow: String,
    endpointPath: String,
    emptyHint: String,
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    val sessionEmail by vm.sessionEmail.collectAsStateWithLifecycle()

    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var payload by remember { mutableStateOf<JsonElement?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newNotes by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }

    fun refresh() {
        if (sessionEmail.isBlank()) return
        loading = true
        errorMsg = null
        scope.launch {
            vm.apiClient.requestJson("GET", endpointPath)
                .onSuccess { payload = it }
                .onFailure { errorMsg = it.message }
            loading = false
        }
    }

    LaunchedEffect(sessionEmail, endpointPath) {
        if (sessionEmail.isNotBlank()) refresh()
    }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = title,
                subtitle = if (sessionEmail.isNotBlank()) endpointPath else "Offline — sign in to sync",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            if (sessionEmail.isBlank()) {
                EmptyState(
                    title = "Cloud sign-in required",
                    hint = "$emptyHint Sign in to your optional self-hosted LIFEOS server to load live records.",
                    icon = Icons.Outlined.AccountCircle,
                    actionLabel = "Open Account & Sync",
                    onAction = { onNavigate(Route.Account) },
                )
            } else {
                LifeosCard {
                    Eyebrow(eyebrow)
                    MutedText("Connected as $sessionEmail · $endpointPath")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(
                            label = if (loading) "Loading…" else "Refresh",
                            icon = Icons.Outlined.Refresh,
                            enabled = !loading,
                            onClick = { refresh() },
                            testTag = "server_refresh_btn",
                        )
                        PrimaryBtn(
                            label = if (showCreate) "Close" else "+ Push New",
                            onClick = { showCreate = !showCreate },
                            testTag = "server_toggle_post_btn",
                        )
                    }
                    if (showCreate) {
                        LifeosTextField(newTitle, { newTitle = it }, "Title / Prompt *", testTag = "server_post_title")
                        LifeosTextField(newNotes, { newNotes = it }, "Details / Notes (optional)", singleLine = false, minLines = 2, testTag = "server_post_notes")
                        PrimaryBtn(
                            label = if (posting) "Sending…" else "Submit to Server",
                            enabled = !posting && newTitle.isNotBlank(),
                            onClick = {
                                posting = true
                                scope.launch {
                                    val body = JsonObject(
                                        buildMap {
                                            put("title", JsonPrimitive(newTitle.trim()))
                                            put("prompt", JsonPrimitive(newTitle.trim()))
                                            if (newNotes.isNotBlank()) put("description", JsonPrimitive(newNotes.trim()))
                                        },
                                    ).toString()
                                    vm.apiClient.requestJson("POST", endpointPath, body)
                                        .onSuccess {
                                            newTitle = ""; newNotes = ""; showCreate = false
                                            vm.showMessage("Created on server.")
                                            refresh()
                                        }
                                        .onFailure { vm.showMessage(it.message ?: "POST failed.") }
                                    posting = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "server_post_submit_btn",
                        )
                    }
                }

                if (errorMsg != null) {
                    EmptyState(
                        title = "Server request failed",
                        hint = errorMsg!!,
                        icon = Icons.Outlined.CloudOff,
                        actionLabel = "Retry",
                        onAction = { refresh() },
                    )
                } else {
                    val items = when (val p = payload) {
                        is JsonArray -> p.toList()
                        is JsonObject -> {
                            val listKey = listOf("items", "goals", "tasks", "decisions", "events", "submissions", "messages")
                                .firstOrNull { p[it] is JsonArray }
                            if (listKey != null) (p[listKey] as JsonArray).toList() else listOf(p)
                        }
                        else -> emptyList()
                    }
                    if (items.isEmpty() && !loading) {
                        EmptyState("No cloud records yet", emptyHint)
                    } else {
                        items.forEach { el ->
                            val obj = el as? JsonObject
                            val headline = obj?.let { o ->
                                listOf("title", "name", "prompt", "status", "summary", "email")
                                    .firstNotNullOfOrNull { k -> (o[k] as? JsonPrimitive)?.content }
                            } ?: el.toString().take(120)
                            LifeosCard {
                                Text(headline, style = MaterialTheme.typography.titleMedium, color = c.text)
                                obj?.entries?.filter { it.key !in setOf("title", "name") }?.take(6)?.forEach { (k, v) ->
                                    val txt = (v as? JsonPrimitive)?.content ?: v.toString()
                                    if (txt.isNotBlank() && txt != "null") MutedText("$k: $txt")
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
