package com.example.lifeos.domain.devops

import kotlinx.serialization.Serializable
import java.math.BigInteger
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

@Serializable
data class GitHubRepoRecord(
    val id: String,
    val fullName: String,
    val description: String = "",
    val defaultBranch: String = "main",
    val htmlUrl: String = "",
    val stars: Int = 0,
    val forks: Int = 0,
    val openIssuesCount: Int = 0,
    val openPrsCount: Int = 0,
    val branches: List<String> = emptyList(),
    val recentCommits: List<String> = emptyList(),
    val pullRequests: List<String> = emptyList(),
    val issues: List<String> = emptyList(),
    val releases: List<String> = emptyList(),
    val ciStatus: String = "UNKNOWN", // PASSED | FAILED | RUNNING | UNKNOWN
    val healthScore: Int = 0,
    val milestones: List<String> = emptyList(),
    val syncedAt: Long = 0L,
)

@Serializable
data class ApiRequestItem(
    val id: String,
    val name: String,
    val collection: String = "Default",
    val method: String = "GET", // GET | POST | PUT | PATCH | DELETE
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val queryParams: Map<String, String> = emptyMap(),
    val authType: String = "NONE", // NONE | BEARER | API_KEY | BASIC
    val authSecretScope: String = "",
    val body: String = "",
    val expectedStatus: Int = 200,
    val expectedBodyContains: String = "",
    val maxLatencyMs: Long = 5000L,
    val lastStatus: Int? = null,
    val lastLatencyMs: Long? = null,
    val lastResponsePretty: String = "",
    val lastResponseHeaders: Map<String, String> = emptyMap(),
    val lastAssertionsPassed: Boolean? = null,
    val lastAssertionDetail: String = "",
    val lastRunAt: Long = 0L,
)

@Serializable
data class ApiEnvVariable(
    val id: String,
    val envName: String = "default",
    val key: String,
    val value: String,
    val isSecret: Boolean = false,
)

@Serializable
data class VlanPlanRecord(
    val id: String,
    val vlanId: Int,
    val name: String,
    val subnetCidr: String,
    val gatewayIp: String,
    val purpose: String = "",
    val status: String = "PLANNED", // PLANNED | APPROVED | ACTIVE
)

@Serializable
data class NetworkAssetRecord(
    val id: String,
    val hostname: String,
    val ipAddress: String,
    val macOrInterface: String = "",
    val vlanId: Int? = null,
    val role: String = "Server",
    val routeNote: String = "",
    val linkedPeers: List<String> = emptyList(),
    val status: String = "READ_ONLY",
)

@Serializable
data class NetworkChangeRecord(
    val id: String,
    val title: String,
    val targetDevice: String,
    val configDiffNote: String,
    val rollbackPlan: String,
    val status: String = "PROPOSED", // PROPOSED | APPROVED | APPLIED | ROLLED_BACK
    val approvedByUser: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class ServerHostRecord(
    val id: String,
    val name: String,
    val hostOrIp: String,
    val port: Int = 443,
    val probeType: String = "TCP", // TCP | HTTP | GATEWAY_SNMP_SSH
    val gatewayUrl: String = "",
    val osAndRole: String = "",
    val maintenanceWindow: String = "",
    val readOnlyDefault: Boolean = true,
    val lastReachable: Boolean? = null,
    val lastLatencyMs: Long? = null,
    val lastDetail: String = "Not probed yet",
    val cpuPct: Double? = null,
    val memoryPct: Double? = null,
    val interfaceErrors: Int? = null,
    val lastCheckedAt: Long = 0L,
)

@Serializable
data class SecurityOpsItem(
    val id: String,
    val title: String,
    val category: String = "VULNERABILITY", // VULNERABILITY | INCIDENT | COMPLIANCE | AUDIT
    val severity: String = "MEDIUM", // LOW | MEDIUM | HIGH | CRITICAL
    val assetName: String = "",
    val cveOrControlId: String = "",
    val status: String = "OPEN", // OPEN | IN_REMEDIATION | VERIFIED_CLOSED
    val remediationPlan: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class DeploymentRecord(
    val id: String,
    val serviceName: String,
    val versionTag: String,
    val environment: String = "staging", // staging | production
    val commitSha: String = "",
    val status: String = "PENDING_APPROVAL", // PENDING_APPROVAL | APPROVED | DEPLOYED | ROLLED_BACK
    val approvalNote: String = "",
    val rollbackVersion: String = "",
    val ciRunUrl: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class Ipv4SubnetInfo(
    val cidr: String,
    val networkAddress: String,
    val broadcastAddress: String,
    val netmask: String,
    val wildcardMask: String,
    val firstUsableHost: String,
    val lastUsableHost: String,
    val totalAddresses: Long,
    val usableHosts: Long,
    val addressClass: String,
)

data class Ipv6SubnetInfo(
    val cidr: String,
    val expandedInput: String,
    val networkPrefix: String,
    val rangeEnd: String,
    val slash64SubnetsCount: String,
    val addressScope: String,
)

object NetworkToolkitEngine {

    fun calculateIpv4(cidrInput: String): Result<Ipv4SubnetInfo> = runCatching {
        val parts = cidrInput.trim().split("/")
        require(parts.size == 2) { "Enter IPv4 CIDR in x.x.x.x/prefix format." }
        val prefix = parts[1].toIntOrNull() ?: error("Invalid IPv4 prefix length.")
        require(prefix in 0..32) { "IPv4 prefix must be 0..32." }
        val octets = parts[0].split(".").map { it.toIntOrNull() ?: error("Invalid IPv4 octet.") }
        require(octets.size == 4 && octets.all { it in 0..255 }) { "Invalid IPv4 address." }

        val ipInt = ((octets[0].toLong() shl 24) or
            (octets[1].toLong() shl 16) or
            (octets[2].toLong() shl 8) or
            octets[3].toLong()) and 0xFFFF_FFFFL

        val mask = if (prefix == 0) 0L else (0xFFFF_FFFFL shl (32 - prefix)) and 0xFFFF_FFFFL
        val wildcard = mask xor 0xFFFF_FFFFL
        val network = ipInt and mask
        val broadcast = network or wildcard
        val total = 1L shl (32 - prefix)
        val usable = when {
            prefix == 32 -> 1L
            prefix == 31 -> 2L
            else -> (total - 2L).coerceAtLeast(0L)
        }
        val firstUsable = if (prefix >= 31) network else network + 1L
        val lastUsable = if (prefix >= 31) broadcast else broadcast - 1L

        val firstOctet = octets[0]
        val secondOctet = octets[1]
        val addrClass = when {
            firstOctet == 10 || (firstOctet == 172 && secondOctet in 16..31) || (firstOctet == 192 && secondOctet == 168) -> "RFC1918 Private"
            firstOctet == 127 -> "Loopback"
            firstOctet == 169 && secondOctet == 254 -> "Link-Local"
            firstOctet in 224..239 -> "Multicast"
            else -> "Public / Routable"
        }

        Ipv4SubnetInfo(
            cidr = "${formatIpv4(network)}/$prefix",
            networkAddress = formatIpv4(network),
            broadcastAddress = formatIpv4(broadcast),
            netmask = formatIpv4(mask),
            wildcardMask = formatIpv4(wildcard),
            firstUsableHost = formatIpv4(firstUsable),
            lastUsableHost = formatIpv4(lastUsable),
            totalAddresses = total,
            usableHosts = usable,
            addressClass = addrClass,
        )
    }

    fun splitIpv4IntoEqualSubnets(cidrInput: String, count: Int): Result<List<Ipv4SubnetInfo>> = runCatching {
        val base = calculateIpv4(cidrInput).getOrThrow()
        require(count in 2..64) { "Subnet split count must be between 2 and 64." }
        val basePrefix = base.cidr.substringAfter("/").toInt()
        var extraBits = 0
        while ((1 shl extraBits) < count) extraBits++
        val newPrefix = basePrefix + extraBits
        require(newPrefix <= 32) { "Cannot split /$basePrefix into $count subnets (exceeds /32)." }
        val step = 1L shl (32 - newPrefix)
        val baseNet = parseIpv4Int(base.networkAddress)
        (0 until count).map { idx ->
            val subNet = baseNet + idx * step
            calculateIpv4("${formatIpv4(subNet)}/$newPrefix").getOrThrow()
        }
    }

    fun calculateIpv6(cidrInput: String): Result<Ipv6SubnetInfo> = runCatching {
        val parts = cidrInput.trim().split("/")
        require(parts.size == 2) { "Enter IPv6 CIDR in addr/prefix format." }
        val prefix = parts[1].toIntOrNull() ?: error("Invalid IPv6 prefix.")
        require(prefix in 0..128) { "IPv6 prefix must be 0..128." }
        val addr = InetAddress.getByName(parts[0]) as? Inet6Address
            ?: error("Not a valid IPv6 address.")
        val bytes = addr.address
        val value = BigInteger(1, bytes)
        val allOnes = BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE)
        val hostBits = 128 - prefix
        val mask = if (prefix == 0) BigInteger.ZERO else allOnes.shiftRight(hostBits).shiftLeft(hostBits)
        val net = value.and(mask)
        val end = net.or(allOnes.xor(mask))

        val slash64Count = if (prefix >= 64) "1 (/64 or smaller)" else BigInteger.ONE.shiftLeft(64 - prefix).toString()
        val scope = when {
            addr.isLoopbackAddress -> "Loopback (::1)"
            addr.isLinkLocalAddress -> "Link-Local (fe80::/10)"
            addr.isMulticastAddress -> "Multicast (ff00::/8)"
            (bytes[0].toInt() and 0xFE) == 0xFC -> "Unique Local (fc00::/7)"
            (bytes[0].toInt() and 0xE0) == 0x20 -> "Global Unicast (2000::/3)"
            else -> "Reserved / Special"
        }

        Ipv6SubnetInfo(
            cidr = "${formatIpv6(net)}/$prefix",
            expandedInput = formatIpv6Expanded(value),
            networkPrefix = formatIpv6(net),
            rangeEnd = formatIpv6(end),
            slash64SubnetsCount = slash64Count,
            addressScope = scope,
        )
    }

    private fun parseIpv4Int(ip: String): Long {
        val o = ip.split(".").map { it.toLong() }
        return (o[0] shl 24) or (o[1] shl 16) or (o[2] shl 8) or o[3]
    }

    private fun formatIpv4(ip: Long): String =
        "${(ip ushr 24) and 0xFF}.${(ip ushr 16) and 0xFF}.${(ip ushr 8) and 0xFF}.${ip and 0xFF}"

    private fun formatIpv6(v: BigInteger): String {
        val raw = v.toByteArray()
        val fixed = ByteArray(16)
        val srcStart = (raw.size - 16).coerceAtLeast(0)
        val len = (raw.size - srcStart).coerceAtMost(16)
        System.arraycopy(raw, srcStart, fixed, 16 - len, len)
        return InetAddress.getByAddress(fixed).hostAddress ?: formatIpv6Expanded(v)
    }

    private fun formatIpv6Expanded(v: BigInteger): String {
        val raw = v.toByteArray()
        val fixed = ByteArray(16)
        val srcStart = (raw.size - 16).coerceAtLeast(0)
        val len = (raw.size - srcStart).coerceAtMost(16)
        System.arraycopy(raw, srcStart, fixed, 16 - len, len)
        return (0 until 8).joinToString(":") { i ->
            val hi = fixed[i * 2].toInt() and 0xFF
            val lo = fixed[i * 2 + 1].toInt() and 0xFF
            "%04x".format((hi shl 8) or lo)
        }
    }
}
