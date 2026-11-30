package com.example.lifeos.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.domain.HealthCheckStatus
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@Composable
fun SystemHealthScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    val c = LocalLifeosColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dashboard by vm.healthDashboard.collectAsStateWithLifecycle()
    val diagnostics by vm.systemDiagnostics.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.runSystemHealthCheck(false) }

    Scaffold(
        containerColor = c.bg,
        topBar = { LifeosTopBar(title = "System Health & Diagnostics", onBack = onBack) },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding)) {
            val active = dashboard
            LifeosCard(
                accentBorder = when (active?.overallStatus) {
                    HealthCheckStatus.FAILING -> c.bad
                    HealthCheckStatus.DEGRADED -> c.warnLine
                    else -> c.accentDim
                },
                testTag = "health_summary_card",
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("SELF-DIAGNOSTICS MONITOR")
                    val tone = when (active?.overallStatus) {
                        HealthCheckStatus.FAILING -> "bad"
                        HealthCheckStatus.DEGRADED -> "warn"
                        else -> "accent"
                    }
                    StatusPill(active?.overallStatus?.name ?: "CHECKING", tone)
                }
                Text(
                    "${active?.checks?.size ?: 0} diagnostic subsystems evaluated · ${active?.unresolvedErrorCount ?: 0} unresolved diagnostic logs",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryBtn(
                        label = "Run Full Check",
                        icon = Icons.Outlined.Refresh,
                        onClick = { scope.launch { vm.runSystemHealthCheck(probeRemote = true) } },
                        testTag = "health_run_btn",
                    )
                    SecondaryBtn(
                        label = "Export Redacted JSON",
                        icon = Icons.Outlined.Share,
                        onClick = {
                            val payload = vm.exportDiagnosticsJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TEXT, payload)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Export Redacted Diagnostics")) }
                            vm.showMessage("Prepared redacted diagnostics export.")
                        },
                        testTag = "health_export_btn",
                    )
                }
            }

            active?.checks?.forEach { chk ->
                val tone = when (chk.status) {
                    HealthCheckStatus.HEALTHY -> "accent"
                    HealthCheckStatus.DEGRADED -> "warn"
                    HealthCheckStatus.FAILING -> "bad"
                }
                LifeosCard(testTag = "health_check_${chk.id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(chk.title, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                        StatusPill(chk.status.name, tone)
                    }
                    MutedText(chk.detail)
                    if (chk.recoveryActionLabel != null) {
                        SecondaryBtn(
                            label = chk.recoveryActionLabel,
                            icon = Icons.Outlined.Build,
                            onClick = { scope.launch { vm.runHealthRecovery(chk.id) } },
                            testTag = "health_recover_${chk.id}",
                        )
                    }
                }
            }

            Eyebrow("STRUCTURED DIAGNOSTIC EVENTS (${diagnostics.size})")
            if (diagnostics.isEmpty()) {
                MutedText("No runtime errors or diagnostic incidents recorded.")
            } else {
                diagnostics.take(20).forEach { diag ->
                    LifeosCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${diag.category} · ${diag.errorClass}", style = MaterialTheme.typography.labelLarge, color = c.text)
                            StatusPill(if (diag.resolved) "RESOLVED" else diag.severity, if (diag.resolved) "accent" else "warn")
                        }
                        MutedText(diag.message)
                        if (diag.recoverySuggestion.isNotBlank()) MutedText("Recovery: ${diag.recoverySuggestion}")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
