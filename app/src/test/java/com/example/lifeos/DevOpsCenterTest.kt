package com.example.lifeos

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.remote.DevOpsNetworkClient
import com.example.lifeos.data.repository.LifeosRepository
import com.example.lifeos.domain.devops.ApiRequestItem
import com.example.lifeos.domain.devops.NetworkToolkitEngine
import com.example.lifeos.domain.devops.ServerHostRecord
import com.example.lifeos.ui.screens.DevOpsCenterScreen
import com.example.lifeos.ui.theme.LifeosTheme
import com.example.lifeos.ui.theme.ThemeMode
import com.example.lifeos.ui.viewmodel.LifeosDevOpsDelegate
import com.example.lifeos.ui.viewmodel.LifeosViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevOpsCenterTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: LifeosDatabase
    private lateinit var repo: LifeosRepository
    private var server: HttpServer? = null

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        repo = LifeosRepository(app, db)
    }

    @After
    fun teardown() {
        server?.stop(0)
        repo.secureStorage.wipeAllSecrets()
        db.close()
    }

    private fun waitUntilIdle(timeoutMillis: Long = 8000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Condition not met within $timeoutMillis ms")
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
            runBlocking { kotlinx.coroutines.delay(25L) }
        }
    }

    @Test
    fun githubSyncApiRunnerProbesAndApprovalGatesWorkEndToEnd(): Unit = runBlocking {
        var sawBearerHeader = false
        var sawPatHeader = false
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        localServer.createContext("/repos/acme/lifeos") { ex ->
            sawPatHeader = ex.requestHeaders.getFirst("Authorization") == "Bearer ghp_secret_test"
            val bytes = """{"full_name":"acme/lifeos","description":"Personal OS","default_branch":"main","stargazers_count":42,"forks_count":5,"open_issues_count":3,"html_url":"https://github.com/acme/lifeos"}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/branches") { ex ->
            val bytes = """[{"name":"main"},{"name":"develop"}]""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/commits") { ex ->
            val bytes = """[{"sha":"abcdef123456","commit":{"message":"feat: add devops center"}}]""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/pulls") { ex ->
            val bytes = """[{"number":12,"title":"Upgrade sync engine"}]""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/issues") { ex ->
            val bytes = """[{"number":19,"title":"Audit SNMP gateway"}]""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/releases") { ex ->
            val bytes = """[{"tag_name":"v2.0.0","name":"Universal Release"}]""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/actions/runs") { ex ->
            val bytes = """{"workflow_runs":[{"status":"completed","conclusion":"success"}]}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/repos/acme/lifeos/milestones") { ex ->
            val bytes = """[{"title":"Phase 2","open_issues":1,"closed_issues":4}]""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/search/repositories") { ex ->
            val bytes = """{"items":[{"full_name":"acme/lifeos","description":"Found repo","stargazers_count":42,"forks_count":5,"open_issues_count":3}]}""".toByteArray()
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/api/items") { ex ->
            sawBearerHeader = ex.requestHeaders.getFirst("Authorization") == "Bearer api_bearer_999"
            val reqBody = ex.requestBody.bufferedReader().readText()
            val bytes = """{"ok":true,"method":"${ex.requestMethod}","echo":${reqBody.ifBlank { "{}" }}}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(201, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.createContext("/gateway/metrics") { ex ->
            val bytes = """{"cpuPct":23.4,"memoryPct":61.8,"interfaceErrors":0}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        localServer.start()
        server = localServer
        val port = localServer.address.port

        repo.secureStorage.saveDevOpsToken("github_pat", "ghp_secret_test").getOrThrow()
        repo.secureStorage.saveDevOpsToken("api_prod", "api_bearer_999").getOrThrow()
        val client = DevOpsNetworkClient(repo.secureStorage, githubApiBase = "http://127.0.0.1:$port")
        val delegate = LifeosDevOpsDelegate(repo, client)

        // 1. GitHub Sync & Search
        val synced = delegate.syncGitHubRepo("acme/lifeos").getOrThrow()
        assertTrue(sawPatHeader)
        assertEquals("PASSED", synced.ciStatus)
        assertEquals(2, synced.branches.size)
        assertEquals(1, synced.pullRequests.size)
        assertEquals(1, synced.issues.size)
        assertTrue(synced.healthScore >= 85)
        assertEquals(1, delegate.searchGitHubRepos("lifeos").getOrThrow().size)

        // 2. REST API Runner with {{baseUrl}} env var, BEARER secret, POST body & Markdown docs
        delegate.saveApiEnvVar("default", "baseUrl", "http://127.0.0.1:$port", false).getOrThrow()
        val savedReq = delegate.saveApiRequest(
            ApiRequestItem(
                id = "",
                name = "Create Item",
                method = "POST",
                url = "{{baseUrl}}/api/items",
                authType = "BEARER",
                authSecretScope = "api_prod",
                body = """{"name":"core-router"}""",
                expectedStatus = 201,
                expectedBodyContains = "core-router",
            ),
        )
        val ranReq = delegate.runApiRequest(savedReq).getOrThrow()
        assertTrue(sawBearerHeader)
        assertEquals(201, ranReq.lastStatus)
        assertEquals(true, ranReq.lastAssertionsPassed)
        val docs = client.generateApiDocumentationMarkdown(listOf(ranReq))
        assertTrue(docs.contains("Create Item") && docs.contains("HTTP 201"))

        // 3. Real TCP probe + unconfigured gateway probe (no fabricated CPU/RAM)
        ServerSocket(0).use { tcpSock ->
            val tcpHost = delegate.saveServerHost("Edge Switch", "127.0.0.1", tcpSock.localPort, "TCP").getOrThrow()
            val tcpRes = delegate.probeHost(tcpHost)
            assertEquals(true, tcpRes.lastReachable)
            assertNull(tcpRes.cpuPct)
            assertNull(tcpRes.memoryPct)
        }
        val missingGw = delegate.saveServerHost("Core Router", "10.0.0.1", 161, "GATEWAY_SNMP_SSH", gatewayUrl = "").getOrThrow()
        val missingGwRes = delegate.probeHost(missingGw)
        assertEquals(false, missingGwRes.lastReachable)
        assertNull(missingGwRes.cpuPct)

        val liveGw = delegate.saveServerHost("Core GW", "127.0.0.1", port, "GATEWAY_SNMP_SSH", gatewayUrl = "http://127.0.0.1:$port/gateway/metrics").getOrThrow()
        val liveGwRes = delegate.probeHost(liveGw)
        assertEquals(true, liveGwRes.lastReachable)
        assertEquals(23.4, liveGwRes.cpuPct!!, 0.01)
        assertEquals(61.8, liveGwRes.memoryPct!!, 0.01)

        // 4. Explicit approval gates for Network Changes & Deployments
        val netChange = delegate.proposeNetworkChange("Enable VLAN 20 trunk", "sw-core-01", "+switchport trunk allowed vlan 20", "no switchport trunk allowed vlan 20")
        assertTrue(delegate.approveAndApplyNetworkChange(netChange, explicitApproval = false).isFailure)
        val appliedNet = delegate.approveAndApplyNetworkChange(netChange, explicitApproval = true).getOrThrow()
        assertEquals("APPLIED", appliedNet.status)

        val dep = delegate.createDeploymentProposal("lifeos-api", "v2.5.0", "production", "abc123", "v2.4.9").getOrThrow()
        assertTrue(delegate.transitionDeployment(dep, "DEPLOYED", explicitApproval = false).isFailure)
        val deployed = delegate.transitionDeployment(dep, "DEPLOYED", explicitApproval = true, "Verified green").getOrThrow()
        assertEquals("DEPLOYED", deployed.status)
        val rolledBack = delegate.transitionDeployment(deployed, "ROLLED_BACK", explicitApproval = true, "Canary error").getOrThrow()
        assertEquals("ROLLED_BACK", rolledBack.status)
    }

    @Test
    fun networkToolkitIpv4Ipv6AndVlsmMathAreAccurate() {
        val v4 = NetworkToolkitEngine.calculateIpv4("192.168.10.42/24").getOrThrow()
        assertEquals("192.168.10.0", v4.networkAddress)
        assertEquals("192.168.10.255", v4.broadcastAddress)
        assertEquals("255.255.255.0", v4.netmask)
        assertEquals("192.168.10.1", v4.firstUsableHost)
        assertEquals("192.168.10.254", v4.lastUsableHost)
        assertEquals(254L, v4.usableHosts)
        assertEquals("RFC1918 Private", v4.addressClass)

        val splits = NetworkToolkitEngine.splitIpv4IntoEqualSubnets("192.168.10.0/24", 4).getOrThrow()
        assertEquals(4, splits.size)
        assertEquals("192.168.10.0/26", splits[0].cidr)
        assertEquals("192.168.10.192/26", splits[3].cidr)
        assertEquals(62L, splits[0].usableHosts)

        val v6 = NetworkToolkitEngine.calculateIpv6("2001:db8:acad:1::42/48").getOrThrow()
        assertEquals("2001:db8:acad:0:0:0:0:0/48", v6.cidr)
        assertEquals("65536", v6.slash64SubnetsCount)
        assertTrue(v6.addressScope.contains("Global Unicast"))
    }

    @Test
    fun devOpsCenterUiTabsNetworkCalculationAndDeploymentApprovalWork() {
        val vm = LifeosViewModel(app)
        composeRule.setContent {
            LifeosTheme(mode = ThemeMode.DARK) {
                DevOpsCenterScreen(vm = vm, onBack = {})
            }
        }
        composeRule.waitForIdle()

        // Switch to Network tab and calculate a /26 subnet
        composeRule.onNodeWithTag("devops_tab_network").performScrollTo().performClick()
        composeRule.onNodeWithTag("net_v4_input").performScrollTo().performTextReplacement("10.50.0.0/26")
        composeRule.onNodeWithTag("net_v4_calc_btn").performScrollTo().performClick()
        composeRule.onNodeWithText("Network: 10.50.0.0", substring = true).performScrollTo().assertIsDisplayed()

        // Switch to Deploy tab, create proposal, approve via confirmation dialog
        composeRule.onNodeWithTag("devops_tab_deploy").performScrollTo().performClick()
        composeRule.onNodeWithTag("deploy_service_input").performScrollTo().performTextReplacement("edge-gateway")
        composeRule.onNodeWithTag("deploy_create_btn").performScrollTo().performClick()
        waitUntilIdle { vm.devopsDeployments.value.any { it.serviceName == "edge-gateway" } }

        val dep = vm.devopsDeployments.value.first { it.serviceName == "edge-gateway" }
        composeRule.onNodeWithTag("deploy_approve_${dep.id}").performScrollTo().performClick()
        composeRule.onNodeWithTag("deploy_confirm_modal_btn").performClick()
        waitUntilIdle { vm.devopsDeployments.value.firstOrNull { it.id == dep.id }?.status == "DEPLOYED" }
    }
}
