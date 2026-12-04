package com.example.lifeos.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lifeos.domain.devops.ApiEnvVariable
import com.example.lifeos.domain.devops.ApiRequestItem
import com.example.lifeos.domain.devops.DeploymentRecord
import com.example.lifeos.domain.devops.GitHubRepoRecord
import com.example.lifeos.domain.devops.Ipv4SubnetInfo
import com.example.lifeos.domain.devops.Ipv6SubnetInfo
import com.example.lifeos.domain.devops.NetworkAssetRecord
import com.example.lifeos.domain.devops.NetworkChangeRecord
import com.example.lifeos.domain.devops.NetworkToolkitEngine
import com.example.lifeos.domain.devops.SecurityOpsItem
import com.example.lifeos.domain.devops.ServerHostRecord
import com.example.lifeos.domain.devops.VlanPlanRecord
import com.example.lifeos.ui.components.EmptyState
import com.example.lifeos.ui.components.Eyebrow
import com.example.lifeos.ui.components.FilterChipPill
import com.example.lifeos.ui.components.LifeosCard
import com.example.lifeos.ui.components.LifeosTextField
import com.example.lifeos.ui.components.MutedText
import com.example.lifeos.ui.components.PrimaryBtn
import com.example.lifeos.ui.components.QuietBtn
import com.example.lifeos.ui.components.SecondaryBtn
import com.example.lifeos.ui.components.StatusPill
import com.example.lifeos.ui.theme.LocalLifeosColors
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevOpsGitHubTab(
    vm: LifeosViewModel,
    repos: List<GitHubRepoRecord>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var repoSlug by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var patInput by remember { mutableStateOf("") }
    var discovered by remember { mutableStateOf<List<GitHubRepoRecord>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    LifeosCard(stripeColor = c.accent) {
        Eyebrow("GITHUB INTELLIGENCE")
        LifeosTextField(repoSlug, { repoSlug = it }, "Repository (owner/repo)", placeholder = "zelalem-desta3/lifeosmobile", testTag = "gh_repo_input")
        LifeosTextField(patInput, { patInput = it }, "Optional GitHub PAT (stored in EncryptedPrefs)", isPassword = true, testTag = "gh_pat_input")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryBtn(
                label = if (busy) "Syncing…" else "Connect & Sync Repo",
                icon = Icons.Outlined.Sync,
                enabled = !busy && repoSlug.contains("/"),
                onClick = {
                    scope.launch {
                        busy = true
                        if (patInput.isNotBlank()) vm.saveDevOpsSecret("github_pat", patInput)
                        vm.syncDevOpsGitHubRepo(repoSlug)
                        busy = false
                    }
                },
                testTag = "gh_sync_btn",
            )
            SecondaryBtn(
                label = "Save PAT",
                enabled = patInput.length >= 4,
                onClick = {
                    vm.saveDevOpsSecret("github_pat", patInput)
                    patInput = ""
                },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LifeosTextField(searchQuery, { searchQuery = it }, "Discover GitHub repos", modifier = Modifier.weight(1f), testTag = "gh_search_input")
            SecondaryBtn("Search", enabled = searchQuery.length >= 2, onClick = {
                scope.launch { discovered = vm.searchDevOpsGitHubRepos(searchQuery).getOrDefault(emptyList()) }
            }, testTag = "gh_search_btn")
        }
        discovered.forEach { d ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.fullName, style = MaterialTheme.typography.titleSmall, color = c.text)
                    MutedText("${d.stars}★ · ${d.description.take(80)}")
                }
                QuietBtn("Sync", onClick = { scope.launch { vm.syncDevOpsGitHubRepo(d.fullName) } })
            }
        }
    }

    if (repos.isEmpty()) {
        EmptyState("No repositories connected", "Enter an owner/repo slug above to inspect branches, commits, PRs, issues, releases, CI status, and health score.")
    } else {
        repos.forEach { r ->
            LifeosCard(stripeColor = if (r.ciStatus == "PASSED") c.accent else if (r.ciStatus == "FAILED") c.bad else c.info) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.fullName, style = MaterialTheme.typography.titleMedium, color = c.text)
                        MutedText("Branch: ${r.defaultBranch} · ★${r.stars} · Forks ${r.forks} · Health ${r.healthScore}/100")
                    }
                    StatusPill("CI ${r.ciStatus}", tone = if (r.ciStatus == "PASSED") "accent" else if (r.ciStatus == "FAILED") "bad" else "neutral")
                }
                if (r.description.isNotBlank()) Text(r.description, style = MaterialTheme.typography.bodySmall, color = c.sub)
                if (r.branches.isNotEmpty()) MutedText("Branches: ${r.branches.take(5).joinToString(", ")}")
                if (r.pullRequests.isNotEmpty()) MutedText("Open PRs: ${r.pullRequests.take(3).joinToString(" | ")}")
                if (r.issues.isNotEmpty()) MutedText("Open Issues: ${r.issues.take(3).joinToString(" | ")}")
                if (r.recentCommits.isNotEmpty()) MutedText("Recent Commits: ${r.recentCommits.take(2).joinToString(" · ")}")
                if (r.releases.isNotEmpty()) MutedText("Releases: ${r.releases.take(2).joinToString(", ")}")
                if (r.milestones.isNotEmpty()) MutedText("Milestones: ${r.milestones.joinToString(", ")}")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryBtn("Refresh", icon = Icons.Outlined.Refresh, onClick = { scope.launch { vm.syncDevOpsGitHubRepo(r.fullName) } })
                    QuietBtn("Remove", icon = Icons.Outlined.DeleteOutline, onClick = { scope.launch { vm.deleteDevOpsRecord(r.id) } })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevOpsApiTab(
    vm: LifeosViewModel,
    requests: List<ApiRequestItem>,
    envs: List<ApiEnvVariable>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("Health Check") }
    var method by remember { mutableStateOf("GET") }
    var url by remember { mutableStateOf("https://httpbin.org/get") }
    var headersRaw by remember { mutableStateOf("Accept: application/json") }
    var body by remember { mutableStateOf("") }
    var authType by remember { mutableStateOf("NONE") }
    var expectedStatus by remember { mutableStateOf("200") }
    var envKey by remember { mutableStateOf("") }
    var envVal by remember { mutableStateOf("") }

    LifeosCard(stripeColor = c.info) {
        Eyebrow("REST API WORKSPACE & TEST RUNNER")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("GET", "POST", "PUT", "PATCH", "DELETE").forEach { m ->
                FilterChipPill(m, method == m, { method = m }, testTag = "api_method_$m")
            }
        }
        LifeosTextField(name, { name = it }, "Request Name", testTag = "api_name_input")
        LifeosTextField(url, { url = it }, "URL (supports {{env_vars}})", testTag = "api_url_input")
        LifeosTextField(headersRaw, { headersRaw = it }, "Headers (Key: Value per line)", singleLine = false)
        if (method in setOf("POST", "PUT", "PATCH", "DELETE")) {
            LifeosTextField(body, { body = it }, "JSON Body", singleLine = false, testTag = "api_body_input")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("NONE", "BEARER", "API_KEY", "BASIC").forEach { a ->
                FilterChipPill(a, authType == a, { authType = a })
            }
        }
        LifeosTextField(expectedStatus, { expectedStatus = it.filter(Char::isDigit) }, "Expected HTTP status")
        PrimaryBtn(
            label = "Save & Execute Request",
            icon = Icons.Outlined.PlayArrow,
            enabled = url.isNotBlank(),
            onClick = {
                scope.launch {
                    val hdrMap = headersRaw.lines()
                        .mapNotNull { line ->
                            val idx = line.indexOf(":")
                            if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
                        }.toMap()
                    val saved = vm.saveDevOpsApiRequest(
                        ApiRequestItem(
                            id = "",
                            name = name.ifBlank { "$method Request" },
                            method = method,
                            url = url,
                            headers = hdrMap,
                            authType = authType,
                            body = body,
                            expectedStatus = expectedStatus.toIntOrNull() ?: 200,
                        ),
                    )
                    vm.runDevOpsApiRequest(saved)
                }
            },
            testTag = "api_run_btn",
        )
        Eyebrow("ENVIRONMENT VARIABLES (${envs.size})")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(envKey, { envKey = it }, "Key", modifier = Modifier.weight(1f), testTag = "api_env_key")
            LifeosTextField(envVal, { envVal = it }, "Value", modifier = Modifier.weight(1f), testTag = "api_env_val")
        }
        SecondaryBtn("Add Env Var", enabled = envKey.isNotBlank(), onClick = {
            scope.launch {
                vm.saveDevOpsApiEnvVar("default", envKey, envVal, false)
                envKey = ""; envVal = ""
            }
        }, testTag = "api_env_add_btn")
    }

    requests.forEach { req ->
        val passTone = when (req.lastAssertionsPassed) {
            true -> "accent"
            false -> "bad"
            null -> "neutral"
        }
        LifeosCard(stripeColor = if (req.lastAssertionsPassed == false) c.bad else c.info) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${req.method} · ${req.name}", style = MaterialTheme.typography.titleSmall, color = c.text)
                    MutedText(req.url)
                }
                StatusPill(req.lastStatus?.let { "HTTP $it" } ?: "Saved", tone = passTone)
            }
            if (req.lastAssertionDetail.isNotBlank()) MutedText(req.lastAssertionDetail)
            if (req.lastResponsePretty.isNotBlank()) {
                Text(req.lastResponsePretty.take(500), style = MaterialTheme.typography.bodySmall, color = c.sub)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryBtn("Re-Run", icon = Icons.Outlined.PlayArrow, onClick = { scope.launch { vm.runDevOpsApiRequest(req) } })
                QuietBtn("Delete", onClick = { scope.launch { vm.deleteDevOpsRecord(req.id) } })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevOpsNetworkTab(
    vm: LifeosViewModel,
    vlans: List<VlanPlanRecord>,
    assets: List<NetworkAssetRecord>,
    changes: List<NetworkChangeRecord>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var cidrV4 by remember { mutableStateOf("192.168.10.0/24") }
    var splitCount by remember { mutableStateOf("4") }
    var v4Info by remember { mutableStateOf<Ipv4SubnetInfo?>(NetworkToolkitEngine.calculateIpv4("192.168.10.0/24").getOrNull()) }
    var v4Splits by remember { mutableStateOf<List<Ipv4SubnetInfo>>(emptyList()) }

    var cidrV6 by remember { mutableStateOf("2001:db8:acad::/48") }
    var v6Info by remember { mutableStateOf<Ipv6SubnetInfo?>(NetworkToolkitEngine.calculateIpv6("2001:db8:acad::/48").getOrNull()) }

    var vlanNum by remember { mutableStateOf("20") }
    var vlanName by remember { mutableStateOf("Core-Services") }
    var vlanCidr by remember { mutableStateOf("10.20.0.0/24") }
    var vlanGw by remember { mutableStateOf("10.20.0.1") }

    var assetHost by remember { mutableStateOf("") }
    var assetIp by remember { mutableStateOf("") }
    var assetRoute by remember { mutableStateOf("") }

    var pendingChangeApprove by remember { mutableStateOf<NetworkChangeRecord?>(null) }

    LifeosCard(stripeColor = c.accent) {
        Eyebrow("IPV4 / IPV6 & VLSM SUBNET CALCULATOR")
        LifeosTextField(cidrV4, { cidrV4 = it }, "IPv4 CIDR", testTag = "net_v4_input")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LifeosTextField(splitCount, { splitCount = it.filter(Char::isDigit) }, "Split count", modifier = Modifier.weight(1f))
            PrimaryBtn("Calculate IPv4", icon = Icons.Outlined.Calculate, onClick = {
                v4Info = NetworkToolkitEngine.calculateIpv4(cidrV4).getOrNull()
                v4Splits = NetworkToolkitEngine.splitIpv4IntoEqualSubnets(cidrV4, splitCount.toIntOrNull() ?: 4).getOrDefault(emptyList())
            }, testTag = "net_v4_calc_btn")
        }
        v4Info?.let { info ->
            Text("Network: ${info.networkAddress} · Broadcast: ${info.broadcastAddress} · Mask: ${info.netmask}", style = MaterialTheme.typography.bodySmall, color = c.text)
            MutedText("Usable: ${info.firstUsableHost} – ${info.lastUsableHost} (${info.usableHosts} hosts) · ${info.addressClass}")
        }
        v4Splits.forEachIndexed { idx, s ->
            MutedText("Subnet #${idx + 1}: ${s.cidr} (${s.firstUsableHost}..${s.lastUsableHost})")
        }

        LifeosTextField(cidrV6, { cidrV6 = it }, "IPv6 CIDR", testTag = "net_v6_input")
        SecondaryBtn("Calculate IPv6", onClick = {
            v6Info = NetworkToolkitEngine.calculateIpv6(cidrV6).getOrNull()
        }, testTag = "net_v6_calc_btn")
        v6Info?.let { info ->
            Text("Prefix: ${info.cidr} · ${info.addressScope}", style = MaterialTheme.typography.bodySmall, color = c.text)
            MutedText("Range: ${info.networkPrefix} .. ${info.rangeEnd} · /64 subnets: ${info.slash64SubnetsCount}")
        }
    }

    LifeosCard(stripeColor = c.info) {
        Eyebrow("VLAN PLANNER & IPAM INVENTORY")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(vlanNum, { vlanNum = it.filter(Char::isDigit) }, "VLAN ID", modifier = Modifier.weight(0.8f), testTag = "vlan_id_input")
            LifeosTextField(vlanName, { vlanName = it }, "Name", modifier = Modifier.weight(1.2f), testTag = "vlan_name_input")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(vlanCidr, { vlanCidr = it }, "Subnet CIDR", modifier = Modifier.weight(1f))
            LifeosTextField(vlanGw, { vlanGw = it }, "Gateway IP", modifier = Modifier.weight(1f))
        }
        SecondaryBtn("Add VLAN Plan", icon = Icons.Outlined.Add, onClick = {
            scope.launch { vm.addDevOpsVlanPlan(vlanNum.toIntOrNull() ?: 10, vlanName, vlanCidr, vlanGw, "Segmented VLAN") }
        }, testTag = "vlan_add_btn")
        vlans.forEach { v ->
            MutedText("VLAN ${v.vlanId} (${v.name}): ${v.subnetCidr} · GW ${v.gatewayIp}")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(assetHost, { assetHost = it }, "Device Hostname", modifier = Modifier.weight(1f))
            LifeosTextField(assetIp, { assetIp = it }, "IP Address", modifier = Modifier.weight(1f))
        }
        LifeosTextField(assetRoute, { assetRoute = it }, "Routing / Topology Note")
        SecondaryBtn("Add IPAM Asset", enabled = assetHost.isNotBlank() && assetIp.isNotBlank(), onClick = {
            scope.launch {
                vm.addDevOpsNetworkAsset(assetHost, assetIp, "", vlanNum.toIntOrNull(), "Router/Host", assetRoute)
                assetHost = ""; assetIp = ""; assetRoute = ""
            }
        })
        assets.forEach { a ->
            MutedText("${a.hostname} (${a.ipAddress}) · ${a.routeNote.ifBlank { a.role }}")
        }
        changes.forEach { ch ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                MutedText("${ch.title} [${ch.targetDevice}] — ${ch.status}")
                if (ch.status != "APPLIED") {
                    QuietBtn("Approve", onClick = { pendingChangeApprove = ch })
                }
            }
        }
    }

    pendingChangeApprove?.let { ch ->
        AlertDialog(
            onDismissRequest = { pendingChangeApprove = null },
            containerColor = c.surface,
            title = { Text("Approve Network Change", color = c.text) },
            text = { Text("Apply '${ch.title}' on ${ch.targetDevice}? Rollback plan: ${ch.rollbackPlan.ifBlank { "Manual revert" }}", color = c.sub) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { vm.approveDevOpsNetworkChange(ch); pendingChangeApprove = null }
                }) { Text("Approve Change", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { pendingChangeApprove = null }) { Text("Cancel", color = c.muted) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevOpsInfraTab(
    vm: LifeosViewModel,
    servers: List<ServerHostRecord>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("443") }
    var probeType by remember { mutableStateOf("TCP") }
    var gatewayUrl by remember { mutableStateOf("") }
    var maintWindow by remember { mutableStateOf("Sun 02:00 UTC") }

    LifeosCard(stripeColor = c.accent) {
        Eyebrow("INFRASTRUCTURE INVENTORY & LIVE REACHABILITY")
        LifeosTextField(name, { name = it }, "Host / Service Name", testTag = "infra_name_input")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(host, { host = it }, "Host / IP / URL", modifier = Modifier.weight(1.4f), testTag = "infra_host_input")
            LifeosTextField(port, { port = it.filter(Char::isDigit) }, "Port", modifier = Modifier.weight(0.6f))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("TCP", "HTTP", "GATEWAY_SNMP_SSH").forEach { pt ->
                FilterChipPill(pt, probeType == pt, { probeType = pt })
            }
        }
        if (probeType == "GATEWAY_SNMP_SSH") {
            LifeosTextField(gatewayUrl, { gatewayUrl = it }, "Authorized SNMP/SSH Metrics Gateway URL")
        }
        LifeosTextField(maintWindow, { maintWindow = it }, "Maintenance Window")
        PrimaryBtn("Add Host (Read-Only Default)", icon = Icons.Outlined.Add, enabled = name.isNotBlank() && host.isNotBlank(), onClick = {
            scope.launch {
                vm.saveDevOpsServerHost(name, host, port.toIntOrNull() ?: 443, probeType, gatewayUrl, "Managed Host", maintWindow)
                name = ""; host = ""
            }
        }, testTag = "infra_add_btn")
    }

    servers.forEach { s ->
        val tone = when (s.lastReachable) {
            true -> "accent"
            false -> "bad"
            null -> "neutral"
        }
        LifeosCard(stripeColor = if (s.lastReachable == false) c.bad else c.info) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${s.name} (${s.hostOrIp}:${s.port})", style = MaterialTheme.typography.titleSmall, color = c.text)
                    MutedText("${s.probeType} · Window: ${s.maintenanceWindow}")
                }
                StatusPill(if (s.lastReachable == true) "UP" else if (s.lastReachable == false) "DOWN" else "IDLE", tone = tone)
            }
            Text(s.lastDetail, style = MaterialTheme.typography.bodySmall, color = c.sub)
            if (s.cpuPct != null || s.memoryPct != null) {
                MutedText("Gateway Telemetry · CPU ${s.cpuPct ?: "--"}% · Mem ${s.memoryPct ?: "--"}% · IfErr ${s.interfaceErrors ?: 0}")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryBtn("Probe Now", icon = Icons.Outlined.PlayArrow, onClick = { scope.launch { vm.probeDevOpsServerHost(s) } }, testTag = "infra_probe_${s.id}")
                QuietBtn("Remove", onClick = { scope.launch { vm.deleteDevOpsRecord(s.id) } })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevOpsSecOpsTab(
    vm: LifeosViewModel,
    items: List<SecurityOpsItem>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("VULNERABILITY") }
    var severity by remember { mutableStateOf("HIGH") }
    var asset by remember { mutableStateOf("") }
    var cve by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf("") }

    LifeosCard(stripeColor = c.warn) {
        Eyebrow("SECURITY OPERATIONS & REMEDIATION")
        LifeosTextField(title, { title = it }, "Finding / Incident Title", testTag = "secops_title_input")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("VULNERABILITY", "INCIDENT", "COMPLIANCE", "AUDIT").forEach { cat ->
                FilterChipPill(cat, category == cat, { category = cat })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("LOW", "MEDIUM", "HIGH", "CRITICAL").forEach { sev ->
                FilterChipPill(sev, severity == sev, { severity = sev })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(asset, { asset = it }, "Asset", modifier = Modifier.weight(1f))
            LifeosTextField(cve, { cve = it }, "CVE / Control ID", modifier = Modifier.weight(1f))
        }
        LifeosTextField(plan, { plan = it }, "Remediation Plan")
        PrimaryBtn("Log Security Item", icon = Icons.Outlined.Security, enabled = title.isNotBlank(), onClick = {
            scope.launch {
                vm.addDevOpsSecOpsItem(title, category, severity, asset, cve, plan)
                title = ""; asset = ""; cve = ""; plan = ""
            }
        }, testTag = "secops_add_btn")
    }

    items.forEach { item ->
        LifeosCard(stripeColor = if (item.status == "VERIFIED_CLOSED") c.accent else c.warn) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                StatusPill("${item.severity} · ${item.status}", tone = if (item.status == "VERIFIED_CLOSED") "accent" else "warn")
            }
            MutedText("${item.category} · ${item.assetName.ifBlank { "General" }} ${item.cveOrControlId}")
            if (item.remediationPlan.isNotBlank()) Text(item.remediationPlan, style = MaterialTheme.typography.bodySmall, color = c.sub)
            if (item.status != "VERIFIED_CLOSED") {
                SecondaryBtn("Mark Remediated", icon = Icons.Outlined.CheckCircle, onClick = {
                    scope.launch { vm.advanceDevOpsSecOpsStatus(item, "VERIFIED_CLOSED") }
                })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DevOpsDeployTab(
    vm: LifeosViewModel,
    deployments: List<DeploymentRecord>,
) {
    val c = LocalLifeosColors.current
    val scope = rememberCoroutineScope()
    var service by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("v2.1.0") }
    var env by remember { mutableStateOf("staging") }
    var rollbackTag by remember { mutableStateOf("v2.0.4") }
    var approvalTarget by remember { mutableStateOf<Pair<DeploymentRecord, String>?>(null) }

    LifeosCard(stripeColor = c.info) {
        Eyebrow("DEPLOYMENT APPROVALS, ROLLBACK & BACKUPS")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(service, { service = it }, "Service", modifier = Modifier.weight(1f), testTag = "deploy_service_input")
            LifeosTextField(version, { version = it }, "Version Tag", modifier = Modifier.weight(1f), testTag = "deploy_version_input")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeosTextField(env, { env = it }, "Environment", modifier = Modifier.weight(1f))
            LifeosTextField(rollbackTag, { rollbackTag = it }, "Rollback Version", modifier = Modifier.weight(1f))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryBtn("Queue Release Proposal", enabled = service.isNotBlank() && version.isNotBlank(), onClick = {
                scope.launch {
                    vm.createDevOpsDeployment(service, version, env, "", rollbackTag)
                    service = ""
                }
            }, testTag = "deploy_create_btn")
            SecondaryBtn("Verify Local Backup Integrity", onClick = {
                scope.launch {
                    val dash = vm.runSystemHealthCheck(probeRemote = false)
                    vm.showMessage("Health check: ${dash.overallStatus.name} (${dash.checks.size} checks).")
                }
            })
        }
    }

    deployments.forEach { d ->
        LifeosCard(stripeColor = if (d.status == "DEPLOYED") c.accent else if (d.status == "ROLLED_BACK") c.bad else c.warn) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${d.serviceName} ${d.versionTag} (${d.environment})", style = MaterialTheme.typography.titleSmall, color = c.text)
                StatusPill(d.status, tone = if (d.status == "DEPLOYED") "accent" else if (d.status == "ROLLED_BACK") "bad" else "warn")
            }
            MutedText("Rollback target: ${d.rollbackVersion.ifBlank { "none" }}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (d.status == "PENDING_APPROVAL") {
                    PrimaryBtn("Approve Deploy", onClick = { approvalTarget = d to "DEPLOYED" }, testTag = "deploy_approve_${d.id}")
                }
                if (d.status == "DEPLOYED") {
                    SecondaryBtn("Rollback", onClick = { approvalTarget = d to "ROLLED_BACK" }, testTag = "deploy_rollback_${d.id}")
                }
            }
        }
    }

    approvalTarget?.let { (dep, targetStatus) ->
        AlertDialog(
            onDismissRequest = { approvalTarget = null },
            containerColor = c.surface,
            title = { Text("Confirm ${if (targetStatus == "ROLLED_BACK") "Rollback" else "Deployment"}", color = c.text) },
            text = { Text("Explicitly authorize changing ${dep.serviceName} ${dep.versionTag} (${dep.environment}) to $targetStatus?", color = c.sub) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            vm.transitionDevOpsDeployment(dep, targetStatus, explicitApproval = true)
                            approvalTarget = null
                        }
                    },
                    modifier = Modifier.testTag("deploy_confirm_modal_btn"),
                ) { Text("Confirm", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { approvalTarget = null }) { Text("Cancel", color = c.muted) } },
        )
    }
}
