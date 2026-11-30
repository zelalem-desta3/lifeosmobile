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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.data.security.BiometricHelper
import com.example.lifeos.domain.VaultSecret
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.LifeosTopBar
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
    val scope = rememberCoroutineScope()
    val items by vm.vaultIndex.collectAsStateWithLifecycle()

    val types = listOf("Account", "Recovery code", "API Key", "Other")
    var showCreate by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(types.first()) }
    var account by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val revealed = remember { mutableStateMapOf<String, VaultSecret>() }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "Secure Vault", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding)) {
            LifeosCard(accentBorder = c.accentDim) {
                Eyebrow("HARDWARE-ENCRYPTED STORE")
                MutedText(
                    "Secrets are encrypted on-device in Android EncryptedSharedPreferences (AES256-GCM) and excluded from JSON backups. Max ~1.8 KB per entry.",
                )
                PrimaryBtn(
                    label = if (showCreate) "Close form" else "Store new secret",
                    icon = Icons.Outlined.Lock,
                    onClick = { showCreate = !showCreate },
                    testTag = "vault_toggle_form_btn",
                )
            }

            if (showCreate) {
                LifeosCard {
                    Eyebrow("NEW VAULT ENTRY")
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
                        label = "Encrypt & Save",
                        onClick = {
                            if (title.trim().length < 2) {
                                errorMsg = "Enter a title for this entry."
                                return@PrimaryBtn
                            }
                            scope.launch {
                                val err = vm.createVaultItem(
                                    title = title,
                                    type = type,
                                    secret = VaultSecret(account.trim(), username.trim(), secret, note.trim()),
                                )
                                if (err != null) {
                                    errorMsg = err
                                } else {
                                    title = ""; account = ""; username = ""; secret = ""; note = ""; errorMsg = null
                                    showCreate = false
                                    vm.showMessage("Entry encrypted and stored.")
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
                    LifeosCard(testTag = "vault_item_${item.id}") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = c.text)
                                StatusPill(label = item.type, tone = "info")
                            }
                            Row {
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
                            SecondaryBtn(
                                label = "Lock entry",
                                onClick = { revealed.remove(item.id) },
                                testTag = "vault_hide_${item.id}",
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
