package com.example.lifeos.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosScrollScreen
import com.example.lifeos.ui.components.LifeosTopBar
import com.example.lifeos.ui.components.MetricTile
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevOpsCenterScreen(
    vm: LifeosViewModel,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val c = LocalLifeosColors.current

    val repos by vm.devopsGithubRepos.collectAsStateWithLifecycle()
    val apiRequests by vm.devopsApiRequests.collectAsStateWithLifecycle()
    val apiEnvs by vm.devopsApiEnvs.collectAsStateWithLifecycle()
    val vlans by vm.devopsVlanPlans.collectAsStateWithLifecycle()
    val networkAssets by vm.devopsNetworkAssets.collectAsStateWithLifecycle()
    val networkChanges by vm.devopsNetworkChanges.collectAsStateWithLifecycle()
    val servers by vm.devopsServerHosts.collectAsStateWithLifecycle()
    val secOps by vm.devopsSecOpsItems.collectAsStateWithLifecycle()
    val deployments by vm.devopsDeployments.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("GitHub") }
    val tabs = listOf("GitHub", "API Lab", "Network", "Infra", "SecOps", "Deploy")

    LifeosScrollScreen(maxContentWidth = 900.dp) {
        LifeosTopBar(
            title = "Developer & IT Ops",
            subtitle = "Read-only default · explicit approval for mutations",
            onBack = onBack,
        )

        LifeosCard(stripeColor = c.accent, elevated = true) {
            Eyebrow("TECHNICAL COMMAND CENTER")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Repos", "${repos.size}", icon = Icons.Outlined.Code, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("APIs", "${apiRequests.size}", icon = Icons.Outlined.Api, accentColor = c.info, modifier = Modifier.weight(1f))
                MetricTile("Hosts", "${servers.size}", icon = Icons.Outlined.Dns, accentColor = c.accent, modifier = Modifier.weight(1f))
                MetricTile("SecOps", "${secOps.count { it.status == "OPEN" }}", icon = Icons.Outlined.Security, accentColor = c.warn, modifier = Modifier.weight(1f))
            }
            MutedText("Live connectors only: probes never fabricate CPU/RAM telemetry, and deployments/config changes require explicit confirmation.")
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEach { t ->
                FilterChipPill(
                    label = t,
                    selected = activeTab == t,
                    onClick = { activeTab = t },
                    testTag = "devops_tab_${t.lowercase().replace(" ", "_")}",
                )
            }
        }

        when (activeTab) {
            "GitHub" -> DevOpsGitHubTab(vm = vm, repos = repos)
            "API Lab" -> DevOpsApiTab(vm = vm, requests = apiRequests, envs = apiEnvs)
            "Network" -> DevOpsNetworkTab(vm = vm, vlans = vlans, assets = networkAssets, changes = networkChanges)
            "Infra" -> DevOpsInfraTab(vm = vm, servers = servers)
            "SecOps" -> DevOpsSecOpsTab(vm = vm, items = secOps)
            "Deploy" -> DevOpsDeployTab(vm = vm, deployments = deployments)
        }

        Spacer(Modifier.height(16.dp))
    }
}
