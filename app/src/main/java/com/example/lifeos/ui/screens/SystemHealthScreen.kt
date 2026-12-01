package com.example.lifeos.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ReportProblem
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
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.ModuleIconBadge
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.SectionHeader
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
    val telemetry by vm.performanceTelemetry.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.runSystemHealthCheck(false) }

    val active = dashboard
    val healthyCount = active?.checks?.count { it.status == HealthCheckStatus.HEALTHY } ?: 0
    val totalChecks = active?.checks?.size ?: 0
    val unresolvedCount = active?.unresolvedErrorCount ?: 0

    Scaffold(
        containerColor = c.bg,
        topBar = {
            LifeosTopBar(
                title = "System Health & Diagnostics",
                subtitle = "$healthyCount/$totalChecks subsystems healthy",
                onBack = onBack,
            )
        },
    ) { padding ->
        LifeosScrollScreen(modifier = Modifier.fillMaxSize().padding(padding), maxContentWidth = 840.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "Subsystems",
                    value = "$totalChecks",
                    icon = Icons.Outlined.MonitorHeart,
                    accentColor = c.info,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Healthy",
                    value = "$healthyCount",
                    icon = Icons.Outlined.CheckCircleOutline,
                    accentColor = c.accent,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Open Logs",
                    value = "$unresolvedCount",
                    icon = Icons.Outlined.ReportProblem,
                    accentColor = if (unresolvedCount == 0) c.accent else c.warn,
                    modifier = Modifier.weight(1f),
                )
            }

            LifeosCard(
                accentBorder = when (active?.overallStatus) {
                    HealthCheckStatus.FAILING -> c.bad
                    HealthCheckStatus.DEGRADED -> c.warnLine
                    else -> c.accentDim
                },
                stripeColor = when (active?.overallStatus) {
                    HealthCheckStatus.FAILING -> c.bad
                    HealthCheckStatus.DEGRADED -> c.warn
                    else -> c.accent
                },
                elevated = true,
                testTag = "health_summary_card",
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModuleIconBadge(
                        icon = Icons.Outlined.MonitorHeart,
                        tint = when (active?.overallStatus) {
                            HealthCheckStatus.FAILING -> c.bad
                            HealthCheckStatus.DEGRADED -> c.warn
                            else -> c.accent
                        },
                    )
                    Column(Modifier.weight(1f)) {
                        Eyebrow("SELF-DIAGNOSTICS MONITOR")
                        Text(
                            "$totalChecks diagnostic subsystems · $unresolvedCount unresolved logs",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.text,
                        )
                    }
                    val tone = when (active?.overallStatus) {
                        HealthCheckStatus.FAILING -> "bad"
                        HealthCheckStatus.DEGRADED -> "warn"
                        else -> "accent"
                    }
                    StatusPill(active?.overallStatus?.name ?: "CHECKING", tone)
                }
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

            if (!active?.checks.isNullOrEmpty()) {
                SectionHeader(title = "Subsystem Checks", subtitle = "${active?.checks?.size ?: 0} probes")
            }
            active?.checks?.forEach { chk ->
                val tone = when (chk.status) {
                    HealthCheckStatus.HEALTHY -> "accent"
                    HealthCheckStatus.DEGRADED -> "warn"
                    HealthCheckStatus.FAILING -> "bad"
                }
                val stripe = when (chk.status) {
                    HealthCheckStatus.HEALTHY -> c.accent
                    HealthCheckStatus.DEGRADED -> c.warn
                    HealthCheckStatus.FAILING -> c.bad
                }
                LifeosCard(stripeColor = stripe, testTag = "health_check_${chk.id}") {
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

            telemetry?.let { tel ->
                SectionHeader(title = "Performance Telemetry & Self-Improvement", subtitle = "${tel.recommendations.size} insight(s)")
                LifeosCard(accentBorder = c.info, testTag = "health_telemetry_card") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("AI Latency", "${tel.avgAiLatencyMs}ms", accentColor = c.info, modifier = Modifier.weight(1f))
                        MetricTile("Auto Fail", "${tel.automationFailureRatePct}%", accentColor = if (tel.automationFailureRatePct > 15) c.warn else c.accent, modifier = Modifier.weight(1f))
                        MetricTile("Sync Queue", "${tel.dirtySyncBacklog}", accentColor = if (tel.dirtySyncBacklog > 20) c.warn else c.accent, modifier = Modifier.weight(1f))
                    }
                    MutedText("Slow AI calls: ${tel.slowAiCallsCount} · Active records: ${tel.activeRecordsCount}")
                    tel.recommendations.forEach { rec ->
                        val recTone = when (rec.severity) {
                            HealthCheckStatus.HEALTHY -> "accent"
                            HealthCheckStatus.DEGRADED -> "warn"
                            HealthCheckStatus.FAILING -> "bad"
                        }
                        LifeosCard(backgroundColor = c.surface2, testTag = "health_rec_${rec.id}") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(rec.subsystem, style = MaterialTheme.typography.titleSmall, color = c.text)
                                StatusPill(rec.severity.name, recTone)
                            }
                            Text(rec.finding, style = MaterialTheme.typography.bodySmall, color = c.text)
                            MutedText("Advisory: ${rec.recommendedAction}")
                        }
                    }
                }
            }

            SectionHeader(title = "Diagnostic Events", subtitle = "${diagnostics.size} recorded")
            if (diagnostics.isEmpty()) {
                MutedText("No runtime errors or diagnostic incidents recorded.")
            } else {
                diagnostics.take(20).forEach { diag ->
                    LifeosCard(stripeColor = if (diag.resolved) c.accent else c.warn) {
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
