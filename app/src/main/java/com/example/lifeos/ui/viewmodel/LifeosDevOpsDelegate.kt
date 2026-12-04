package com.example.lifeos.ui.viewmodel

import com.example.lifeos.data.remote.DevOpsNetworkClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.devops.ApiEnvVariable
import com.example.lifeos.domain.devops.ApiRequestItem
import com.example.lifeos.domain.devops.DeploymentRecord
import com.example.lifeos.domain.devops.GitHubRepoRecord
import com.example.lifeos.domain.devops.NetworkAssetRecord
import com.example.lifeos.domain.devops.NetworkChangeRecord
import com.example.lifeos.domain.devops.SecurityOpsItem
import com.example.lifeos.domain.devops.ServerHostRecord
import com.example.lifeos.domain.devops.VlanPlanRecord
import java.util.UUID

class LifeosDevOpsDelegate(
    private val repo: LifeosRepository,
    val client: DevOpsNetworkClient = DevOpsNetworkClient(repo.secureStorage),
) {
    suspend fun syncGitHubRepo(fullName: String): Result<GitHubRepoRecord> {
        val res = client.fetchGitHubRepo(fullName)
        res.onSuccess { rec ->
            repo.store.put("devops_github_repos", rec.id, rec)
            repo.store.logAudit("devops", "info", "Synced GitHub repo ${rec.fullName} (CI=${rec.ciStatus}, health=${rec.healthScore})")
        }
        return res
    }

    suspend fun searchGitHubRepos(query: String): Result<List<GitHubRepoRecord>> =
        client.searchGitHubRepos(query)

    suspend fun saveApiRequest(item: ApiRequestItem): ApiRequestItem {
        val id = item.id.ifBlank { UUID.randomUUID().toString() }
        val clean = item.copy(id = id)
        repo.store.put("devops_api_requests", clean.id, clean)
        return clean
    }

    suspend fun runApiRequest(item: ApiRequestItem): Result<ApiRequestItem> {
        val envs = repo.store.list<ApiEnvVariable>("devops_api_envs")
        val res = client.executeApiRequest(item, envs)
        res.onSuccess { updated ->
            repo.store.put("devops_api_requests", updated.id, updated)
            repo.store.logAudit("devops", "info", "API ${updated.method} ${updated.url} -> HTTP ${updated.lastStatus}")
        }
        return res
    }

    suspend fun saveApiEnvVar(envName: String, key: String, value: String, isSecret: Boolean = false): Result<ApiEnvVariable> {
        val k = key.trim()
        if (k.isBlank()) return Result.failure(IllegalArgumentException("Environment variable key is required."))
        val finalVal = if (isSecret) {
            repo.secureStorage.saveDevOpsToken("env_$k", value).getOrElse { return Result.failure(it) }
            "•••• (stored in Vault/EncryptedPrefs)"
        } else {
            value
        }
        val rec = ApiEnvVariable(
            id = "env_${envName.trim().lowercase()}_${k.lowercase()}",
            envName = envName.trim().ifBlank { "default" },
            key = k,
            value = finalVal,
            isSecret = isSecret,
        )
        repo.store.put("devops_api_envs", rec.id, rec)
        return Result.success(rec)
    }

    suspend fun addVlanPlan(vlanId: Int, name: String, cidr: String, gateway: String, purpose: String): Result<VlanPlanRecord> {
        if (vlanId !in 1..4094) return Result.failure(IllegalArgumentException("VLAN ID must be between 1 and 4094."))
        if (name.isBlank() || cidr.isBlank()) return Result.failure(IllegalArgumentException("VLAN name and CIDR are required."))
        val rec = VlanPlanRecord(
            id = "vlan_$vlanId",
            vlanId = vlanId,
            name = name.trim(),
            subnetCidr = cidr.trim(),
            gatewayIp = gateway.trim(),
            purpose = purpose.trim(),
        )
        repo.store.put("devops_vlan_plans", rec.id, rec)
        return Result.success(rec)
    }

    suspend fun addNetworkAsset(hostname: String, ip: String, iface: String, vlanId: Int?, role: String, routeNote: String): Result<NetworkAssetRecord> {
        if (hostname.isBlank() || ip.isBlank()) return Result.failure(IllegalArgumentException("Hostname and IP address are required."))
        val rec = NetworkAssetRecord(
            id = UUID.randomUUID().toString(),
            hostname = hostname.trim(),
            ipAddress = ip.trim(),
            macOrInterface = iface.trim(),
            vlanId = vlanId,
            role = role.trim().ifBlank { "Device" },
            routeNote = routeNote.trim(),
        )
        repo.store.put("devops_network_assets", rec.id, rec)
        return Result.success(rec)
    }

    suspend fun proposeNetworkChange(title: String, targetDevice: String, diffNote: String, rollbackPlan: String): NetworkChangeRecord {
        val now = System.currentTimeMillis()
        val rec = NetworkChangeRecord(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            targetDevice = targetDevice.trim(),
            configDiffNote = diffNote.trim(),
            rollbackPlan = rollbackPlan.trim(),
            status = "PROPOSED",
            approvedByUser = false,
            createdAt = now,
            updatedAt = now,
        )
        repo.store.put("devops_network_changes", rec.id, rec)
        return rec
    }

    suspend fun approveAndApplyNetworkChange(change: NetworkChangeRecord, explicitApproval: Boolean): Result<NetworkChangeRecord> {
        if (!explicitApproval) return Result.failure(SecurityException("Explicit user approval is required before applying network changes."))
        val next = change.copy(status = "APPLIED", approvedByUser = true, updatedAt = System.currentTimeMillis())
        repo.store.put("devops_network_changes", next.id, next, change.createdAt.takeIf { it > 0L })
        repo.store.logAudit("devops", "warn", "Approved & applied network change: ${next.title} on ${next.targetDevice}")
        return Result.success(next)
    }

    suspend fun saveServerHost(
        name: String,
        hostOrIp: String,
        port: Int,
        probeType: String,
        gatewayUrl: String = "",
        osAndRole: String = "",
        maintenanceWindow: String = "",
    ): Result<ServerHostRecord> {
        if (name.isBlank() || hostOrIp.isBlank()) return Result.failure(IllegalArgumentException("Server name and host/IP are required."))
        val rec = ServerHostRecord(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            hostOrIp = hostOrIp.trim(),
            port = port.coerceIn(1, 65535),
            probeType = probeType,
            gatewayUrl = gatewayUrl.trim(),
            osAndRole = osAndRole.trim(),
            maintenanceWindow = maintenanceWindow.trim(),
            readOnlyDefault = true,
        )
        repo.store.put("devops_server_hosts", rec.id, rec)
        return Result.success(rec)
    }

    suspend fun probeHost(host: ServerHostRecord): ServerHostRecord {
        val updated = client.probeServerHost(host)
        repo.store.put("devops_server_hosts", updated.id, updated)
        return updated
    }

    suspend fun addSecurityOpsItem(
        title: String,
        category: String,
        severity: String,
        assetName: String,
        cveOrControlId: String,
        remediationPlan: String,
    ): Result<SecurityOpsItem> {
        if (title.isBlank()) return Result.failure(IllegalArgumentException("Security finding title is required."))
        val now = System.currentTimeMillis()
        val rec = SecurityOpsItem(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            category = category,
            severity = severity,
            assetName = assetName.trim(),
            cveOrControlId = cveOrControlId.trim(),
            status = "OPEN",
            remediationPlan = remediationPlan.trim(),
            createdAt = now,
            updatedAt = now,
        )
        repo.store.put("devops_secops_items", rec.id, rec)
        return Result.success(rec)
    }

    suspend fun advanceSecOpsStatus(item: SecurityOpsItem, nextStatus: String) {
        val updated = item.copy(status = nextStatus, updatedAt = System.currentTimeMillis())
        repo.store.put("devops_secops_items", updated.id, updated, item.createdAt.takeIf { it > 0L })
    }

    suspend fun createDeploymentProposal(
        serviceName: String,
        versionTag: String,
        environment: String,
        commitSha: String,
        rollbackVersion: String,
    ): Result<DeploymentRecord> {
        if (serviceName.isBlank() || versionTag.isBlank()) {
            return Result.failure(IllegalArgumentException("Service name and version tag are required."))
        }
        val now = System.currentTimeMillis()
        val rec = DeploymentRecord(
            id = UUID.randomUUID().toString(),
            serviceName = serviceName.trim(),
            versionTag = versionTag.trim(),
            environment = environment.trim().ifBlank { "staging" },
            commitSha = commitSha.trim(),
            status = "PENDING_APPROVAL",
            rollbackVersion = rollbackVersion.trim(),
            createdAt = now,
            updatedAt = now,
        )
        repo.store.put("devops_deployments", rec.id, rec)
        return Result.success(rec)
    }

    suspend fun transitionDeployment(
        dep: DeploymentRecord,
        nextStatus: String,
        explicitApproval: Boolean,
        note: String = "",
    ): Result<DeploymentRecord> {
        if (!explicitApproval) {
            return Result.failure(SecurityException("Explicit user approval is required before deployment or rollback."))
        }
        val updated = dep.copy(
            status = nextStatus,
            approvalNote = note.ifBlank { dep.approvalNote },
            updatedAt = System.currentTimeMillis(),
        )
        repo.store.put("devops_deployments", updated.id, updated, dep.createdAt.takeIf { it > 0L })
        repo.store.logAudit("devops", "warn", "Deployment ${dep.serviceName}@${dep.versionTag} -> $nextStatus")
        return Result.success(updated)
    }

    suspend fun removeRecord(id: String) = repo.store.remove(id)
}
