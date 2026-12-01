package com.example.lifeos.ui.screens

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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.security.BiometricHelper
import com.example.lifeos.domain.VaultIndexItem
import com.example.lifeos.domain.VaultSecret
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
import com.example.lifeos.ui.theme.JetBrainsMonoFamily
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun VaultScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val activity = LocalContext.current as? FragmentActivity
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val items by vm.vaultIndex.collectAsStateWithLifecycle()

    val types = listOf("Account", "Recovery code", "API Key", "Other")
    var showCreate by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<VaultIndexItem?>(null) }
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(types.first()) }
    var account by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val revealed = remember { mutableStateMapOf<String, VaultSecret>() }
    val deviceSecurityReady = remember(activity) { activity?.let { BiometricHelper.canAuthenticate(it) } ?: false }

    fun openEditorFor(item: VaultIndexItem, sec: VaultSecret) {
        editingItem = item
        title = item.title
        type = if (item.type in types) item.type else types.first()
        account = sec.account
        username = sec.username
        secret = sec.secret
        note = sec.note
        errorMsg = null
        showCreate = true
    }

    fun resetForm() {
        editingItem = null
        title = ""; account = ""; username = ""; secret = ""; note = ""; errorMsg = null
        type = types.first()
    }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Secure Vault", subtitle = "Hardware-backed AES256-GCM", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            LifeosCard(
                accentBorder = if (deviceSecurityReady) c.accentDim else c.warnLine,
                stripeColor = if (deviceSecurityReady) c.accent else c.warn,
                elevated = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(
                        icon = Icons.Outlined.Shield,
                        tint = if (deviceSecurityReady) c.accent else c.warn,
                        containerColor = if (deviceSecurityReady) c.accentSoft else c.warnBg,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Eyebrow("HARDWARE-ENCRYPTED STORE")
                        StatusPill(
                            label = if (deviceSecurityReady) "Biometric Gate Active" else "No OS Lock (Fallback)",
                            tone = if (deviceSecurityReady) "accent" else "warn",
                            modifier = Modifier.testTag("vault_security_status"),
                        )
                    }
                }
                MutedText(
                    "Secrets are encrypted on-device in Android EncryptedSharedPreferences (AES256-GCM) and excluded from JSON backups. Max ~1.8 KB per entry.",
                )
                PrimaryBtn(
                    label = if (showCreate) "Close form" else "Store new secret",
                    icon = Icons.Outlined.Lock,
                    onClick = {
                        if (showCreate) {
                            showCreate = false
                            resetForm()
                        } else {
                            resetForm()
                            showCreate = true
                        }
                    },
                    testTag = "vault_toggle_form_btn",
                )
            }

            if (showCreate) {
                LifeosCard {
                    Eyebrow(if (editingItem != null) "EDIT VAULT ENTRY" else "NEW VAULT ENTRY")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        types.forEach { t ->
                            FilterChipPill(label = t, selected = type == t, onClick = { type = t }, testTag = "vault_type_$t")
                        }
                    }
                    LifeosTextField(title, { title = it }, "Title *", placeholder = "e.g. GitHub recovery codes", testTag = "vault_title_input")
                    LifeosTextField(account, { account = it }, "Account / Service", placeholder = "Optional URL or service", testTag = "vault_account_input")
                    LifeosTextField(username, { username = it }, "Username / Email", testTag = "vault_username_input")
                    LifeosTextField(secret, { secret = it }, "Secret / Token / Code *", singleLine = false, minLines = 2, isPassword = true, testTag = "vault_secret_input")
                    LifeosTextField(note, { note = it }, "Private note", singleLine = false, minLines = 2, testTag = "vault_note_input")

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = c.badText, style = MaterialTheme.typography.bodyMedium)
                    }

                    PrimaryBtn(
                        label = if (editingItem != null) "Update & Encrypt" else "Encrypt & Save",
                        onClick = {
                            if (title.trim().length < 2) {
                                errorMsg = "Enter a title for this entry."
                                return@PrimaryBtn
                            }
                            val payload = VaultSecret(account.trim(), username.trim(), secret, note.trim())
                            val targetEdit = editingItem
                            scope.launch {
                                val err = if (targetEdit != null) {
                                    vm.updateVaultItem(targetEdit, title, type, payload)
                                } else {
                                    vm.createVaultItem(title = title, type = type, secret = payload)
                                }
                                if (err != null) {
                                    errorMsg = err
                                } else {
                                    if (targetEdit != null && revealed.containsKey(targetEdit.id)) {
                                        revealed[targetEdit.id] = payload
                                    }
                                    resetForm()
                                    showCreate = false
                                    vm.showMessage(if (targetEdit != null) "Entry updated and encrypted." else "Entry encrypted and stored.")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "vault_save_btn",
                    )
                }
            }

            Eyebrow("STORED ENTRIES (${items.size})")
            if (items.isEmpty()) {
                EmptyState(
                    title = "Vault is empty",
                    hint = "Store recovery keys, PINs, or private tokens behind biometric verification.",
                    icon = Icons.Outlined.Lock,
                )
            } else {
                items.sortedByDescending { it.createdAt }.forEach { item ->
                    val unlockedSecret = revealed[item.id]
                    LifeosCard(
                        stripeColor = if (unlockedSecret != null) c.accent else c.info,
                        testTag = "vault_item_${item.id}",
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(label = item.type, tone = "info")
                                    MutedText("v${item.version}")
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        if (unlockedSecret != null) {
                                            openEditorFor(item, unlockedSecret)
                                        } else if (activity != null && BiometricHelper.canAuthenticate(activity)) {
                                            BiometricHelper.authenticate(
                                                activity = activity,
                                                title = "Authenticate to Edit",
                                                subtitle = "Verify your identity to edit \"${item.title}\"",
                                                onSuccess = {
                                                    vm.secureStorage.getVaultSecret(item.id)?.let { sec ->
                                                        revealed[item.id] = sec
                                                        openEditorFor(item, sec)
                                                    } ?: vm.showMessage("Secret payload not found.")
                                                },
                                                onError = { msg -> vm.showMessage(msg) },
                                            )
                                        } else {
                                            vm.secureStorage.getVaultSecret(item.id)?.let { sec ->
                                                revealed[item.id] = sec
                                                openEditorFor(item, sec)
                                            } ?: vm.showMessage("Secret payload not found.")
                                        }
                                    },
                                    modifier = Modifier.testTag("vault_edit_${item.id}"),
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit secret", tint = c.sub)
                                }
                                IconButton(
                                    onClick = {
                                        if (unlockedSecret != null) {
                                            revealed.remove(item.id)
                                        } else if (activity != null && BiometricHelper.canAuthenticate(activity)) {
                                            BiometricHelper.authenticate(
                                                activity = activity,
                                                title = "Reveal Vault Secret",
                                                subtitle = "Verify your identity to view \"${item.title}\"",
                                                onSuccess = {
                                                    vm.secureStorage.getVaultSecret(item.id)?.let { revealed[item.id] = it }
                                                        ?: vm.showMessage("Secret payload not found.")
                                                },
                                                onError = { msg -> vm.showMessage(msg) },
                                            )
                                        } else {
                                            vm.secureStorage.getVaultSecret(item.id)?.let { revealed[item.id] = it }
                                                ?: vm.showMessage("Secret payload not found.")
                                        }
                                    },
                                    modifier = Modifier.testTag("vault_reveal_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (unlockedSecret != null) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (unlockedSecret != null) "Hide secret" else "Reveal secret",
                                        tint = c.accent,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        revealed.remove(item.id)
                                        if (editingItem?.id == item.id) {
                                            showCreate = false
                                            resetForm()
                                        }
                                        scope.launch { vm.deleteVaultItem(item.id) }
                                    },
                                    modifier = Modifier.testTag("vault_delete_${item.id}"),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete secret", tint = c.muted)
                                }
                            }
                        }

                        if (unlockedSecret != null) {
                            if (unlockedSecret.account.isNotBlank()) MutedText("Account: ${unlockedSecret.account}")
                            if (unlockedSecret.username.isNotBlank()) MutedText("Username: ${unlockedSecret.username}")
                            Text(
                                text = unlockedSecret.secret,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.accent,
                            )
                            if (unlockedSecret.note.isNotBlank()) MutedText("Note: ${unlockedSecret.note}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SecondaryBtn(
                                    label = "Copy secret",
                                    icon = Icons.Outlined.ContentCopy,
                                    onClick = {
                                        clipboard.setText(AnnotatedString(unlockedSecret.secret))
                                        vm.showMessage("Secret copied to clipboard.")
                                    },
                                    testTag = "vault_copy_${item.id}",
                                )
                                SecondaryBtn(
                                    label = "Lock entry",
                                    onClick = { revealed.remove(item.id) },
                                    testTag = "vault_hide_${item.id}",
                                )
                            }
                        } else {
                            Text(
                                text = "•••• •••• •••• · Tap eye to authenticate & reveal",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.muted,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
