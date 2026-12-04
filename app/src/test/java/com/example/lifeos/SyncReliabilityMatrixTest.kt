package com.example.lifeos

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.lifeos.data.db.ConflictStrategy
import com.example.lifeos.data.db.LifeosDatabase
import com.example.lifeos.data.db.LifeosStore
import com.example.lifeos.data.db.RecordEntity
import com.example.lifeos.data.remote.LifeosApiClient
import com.example.lifeos.data.security.SecureStorage
import com.example.lifeos.domain.Goal
import com.example.lifeos.domain.TaskItem
import com.example.lifeos.domain.VaultIndexItem
import com.example.lifeos.sync.SyncEngine
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SyncReliabilityMatrixTest {

    private lateinit var app: Application
    private lateinit var dbA: LifeosDatabase
    private lateinit var storeA: LifeosStore
    private lateinit var secureA: SecureStorage
    private lateinit var apiA: LifeosApiClient
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val servers = mutableListOf<HttpServer>()

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        dbA = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        storeA = LifeosStore(dbA.lifeosDao())
        secureA = SecureStorage(app)
        secureA.wipeAllSecrets()
        apiA = LifeosApiClient(app, secureA)
    }

    @After
    fun teardown() {
        servers.forEach { runCatching { it.stop(0) } }
        servers.clear()
        secureA.wipeAllSecrets()
        dbA.close()
    }

    private fun startServer(configure: (HttpServer) -> Unit): Int {
        val srv = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        configure(srv)
        srv.start()
        servers += srv
        return srv.address.port
    }

    private fun authenticateClient(api: LifeosApiClient, secure: SecureStorage, port: Int, email: String = "sync@lifeos.app") {
        assertTrue(api.configureBaseUrl("http://127.0.0.1:$port/api/v1").isSuccess)
        secure.saveSessionTokens("access-token-$email", "refresh-token-$email", email)
    }

    // Scenarios 1, 2, 12, 14:
    // 1. Local-only pushed to empty server
    // 2. Server-only pulled into fresh local DB
    // 12. Repeated idempotent sync runs produce zero duplicates
    // 14. Strict exclusion of "vault" collection and SecureStorage secrets
    @Test
    fun scenario01_02_12_14_pushPullIdempotentAndVaultExcluded(): Unit = runBlocking {
        val cloudRecords = ConcurrentHashMap<String, JsonObject>()
        val pushedVaultSeen = AtomicInteger(0)

        val port = startServer { s ->
            s.createContext("/health") { ex ->
                val b = """{"ok":true}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/sync/pull") { ex ->
                val arr = JsonArray(cloudRecords.values.toList())
                val b = JsonObject(mapOf("records" to arr)).toString().toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/sync/push") { ex ->
                val body = ex.requestBody.bufferedReader().readText()
                val obj = json.parseToJsonElement(body).jsonObject
                val col = obj["collection"]?.jsonPrimitive?.content.orEmpty()
                if (col == "vault") pushedVaultSeen.incrementAndGet()
                val id = obj["id"]?.jsonPrimitive?.content.orEmpty()
                cloudRecords[id] = obj
                val b = """{"rev":"r-${cloudRecords.size}"}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
        }
        authenticateClient(apiA, secureA, port)

        // Seed local-only goal + device-local vault entry + sensitive API secret
        storeA.put("goals", "g_local_only", Goal(id = "g_local_only", title = "Local-Only Ship Goal"))
        storeA.put("vault", "v_secret_1", VaultIndexItem(id = "v_secret_1", title = "Master Recovery Seed", type = "note"))
        secureA.saveGeminiApiKey("AIzaFakeSecretKeyShouldNeverSync1234")
        secureA.saveIntegrationTokens("gmail_acc_1", "ya29.oauth-secret-token")

        val run1 = SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA)
        assertTrue(run1.reachable)
        assertTrue(run1.pullSucceeded)
        assertEquals(1, run1.pushed) // Only g_local_only pushed; vault excluded
        assertEquals(0, pushedVaultSeen.get())
        assertTrue(cloudRecords.containsKey("g_local_only"))
        assertFalse(cloudRecords.containsKey("v_secret_1"))
        val cloudDump = cloudRecords.values.toString()
        assertFalse(cloudDump.contains("AIzaFakeSecretKeyShouldNeverSync1234"))
        assertFalse(cloudDump.contains("ya29.oauth-secret-token"))

        // Add server-only task directly to cloud store & run second + third idempotent syncs
        cloudRecords["t_server_only"] = json.parseToJsonElement(
            """{"id":"t_server_only","collection":"tasks","createdAt":1000,"updatedAt":${System.currentTimeMillis() + 5000},"data":{"id":"t_server_only","title":"Server-Only Task","priority":"high","status":"not_started"}}""",
        ).jsonObject

        val run2 = SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA)
        val run3 = SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA)
        assertTrue(run2.pulled >= 1)
        assertEquals(0, run3.pushed)
        assertEquals(1, storeA.list<Goal>("goals").count { it.id == "g_local_only" })
        assertEquals(1, storeA.list<TaskItem>("tasks").count { it.id == "t_server_only" })
    }

    // Scenarios 3, 5, 13:
    // 3. Simultaneous conflicting edits resolved across strategies + non-destructive merge
    // 5. Soft-delete propagation without resurrecting deleted rows
    // 13. Multi-device timestamp convergence
    @Test
    fun scenario03_05_13_conflictsSoftDeleteAndMultiDeviceConvergence(): Unit = runBlocking {
        val cloudRecords = ConcurrentHashMap<String, JsonObject>()
        val port = startServer { s ->
            s.createContext("/health") { ex ->
                val b = """{"ok":true}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/sync/pull") { ex ->
                val b = JsonObject(mapOf("records" to JsonArray(cloudRecords.values.toList()))).toString().toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/sync/push") { ex ->
                val obj = json.parseToJsonElement(ex.requestBody.bufferedReader().readText()).jsonObject
                val id = obj["id"]?.jsonPrimitive?.content.orEmpty()
                val existing = cloudRecords[id]
                val existingTs = existing?.get("updatedAt")?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                val incomingTs = obj["updatedAt"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                if (existing == null || incomingTs >= existingTs) {
                    cloudRecords[id] = obj
                }
                val b = """{"rev":"r-conv"}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
        }
        authenticateClient(apiA, secureA, port)

        val dbB = Room.inMemoryDatabaseBuilder(app, LifeosDatabase::class.java).allowMainThreadQueries().build()
        try {
            val storeB = LifeosStore(dbB.lifeosDao())

            // Device A creates task t1 (notes populated) and task t_del
            dbA.lifeosDao().upsertRecord(
                RecordEntity(
                    id = "t_conv",
                    collection = "tasks",
                    dataJson = """{"id":"t_conv","title":"Device A Older","notes":"Keep these notes","priority":"medium","status":"not_started"}""",
                    createdAt = 1000L,
                    updatedAt = 2000L,
                    dirty = 1,
                ),
            )
            dbA.lifeosDao().upsertRecord(
                RecordEntity(
                    id = "t_del",
                    collection = "tasks",
                    dataJson = """{"id":"t_del","title":"Ephemeral Task","priority":"low","status":"not_started"}""",
                    createdAt = 1000L,
                    updatedAt = 2000L,
                    dirty = 1,
                ),
            )
            // Initial push from Device A
            SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA)
            assertEquals(2, cloudRecords.size)

            // Device B pulls t_conv & t_del
            SyncEngine.runSyncCycle(dbB.lifeosDao(), apiA)
            assertNotNull(storeB.get<TaskItem>("t_conv"))
            assertNotNull(storeB.get<TaskItem>("t_del"))

            // Simultaneous edits: Device B updates t_conv with newer timestamp (missing notes), Device A keeps older
            dbB.lifeosDao().upsertRecord(
                RecordEntity(
                    id = "t_conv",
                    collection = "tasks",
                    dataJson = """{"id":"t_conv","title":"Device B Newer Title","priority":"high","status":"in_progress"}""",
                    createdAt = 1000L,
                    updatedAt = 90_000L,
                    dirty = 1,
                ),
            )
            // Device B pushes newer t_conv; Device A soft-deletes t_del at t=95_000
            SyncEngine.runSyncCycle(dbB.lifeosDao(), apiA)
            dbA.lifeosDao().softDeleteRecord("t_del", 95_000L)
            SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA, forceFullPull = true)

            // Convergence check on Device A & Device B:
            // Device A merged Device B's newer title AND kept "Keep these notes" non-destructively!
            val aTask = storeA.get<TaskItem>("t_conv")!!
            assertEquals("Device B Newer Title", aTask.title)
            assertEquals("Keep these notes", aTask.notes)

            // Device B pulls soft-delete and never resurrects t_del
            SyncEngine.runSyncCycle(dbB.lifeosDao(), apiA, forceFullPull = true)
            assertNull(storeA.get<TaskItem>("t_del"))
            assertNull(storeB.get<TaskItem>("t_del"))

            // KEEP_LOCAL check on dirty local override
            dbA.lifeosDao().upsertRecord(
                RecordEntity(
                    id = "t_keep",
                    collection = "tasks",
                    dataJson = """{"id":"t_keep","title":"Local Wins Title","priority":"low","status":"not_started"}""",
                    createdAt = 1000L,
                    updatedAt = 3000L,
                    dirty = 1,
                ),
            )
            cloudRecords["t_keep"] = json.parseToJsonElement(
                """{"id":"t_keep","collection":"tasks","createdAt":1000,"updatedAt":99999,"data":{"id":"t_keep","title":"Remote Should Lose","priority":"high","status":"not_started"}}""",
            ).jsonObject
            SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA, strategyOverride = ConflictStrategy.KEEP_LOCAL, forceFullPull = true)
            assertEquals("Local Wins Title", storeA.get<TaskItem>("t_keep")?.title)
        } finally {
            dbB.close()
        }
    }

    // Scenarios 4, 6, 7, 8, 9:
    // 4. Duplicate fingerprint detection/dedup
    // 6. Empty HTTP 200 {} & 204 No Content
    // 7. Top-level JSON array response parsing
    // 8. Missing optional 404 endpoints failing safely without aborting core sync
    // 9. Partial per-collection failure isolation
    @Test
    fun scenario04_06_07_08_09_restEdgeResponsesPartialFailuresAndFingerprintDedup(): Unit = runBlocking {
        val postedGoalTitles = mutableListOf<String>()
        val port = startServer { s ->
            s.createContext("/health") { ex -> ex.sendResponseHeaders(204, -1); ex.close() }
            s.createContext("/api/v1/sync/pull") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
            s.createContext("/api/v1/sync") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
            // Top-level JSON array on /goals + fingerprint match against existing local goal
            s.createContext("/api/v1/goals") { ex ->
                if (ex.requestMethod == "GET") {
                    val b = """[{"_id":"srv_g_dup","title":"Ship Universal App","status":"active","updatedAt":50000}]""".toByteArray()
                    ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
                } else {
                    val obj = json.parseToJsonElement(ex.requestBody.bufferedReader().readText()).jsonObject
                    postedGoalTitles += obj["title"]?.jsonPrimitive?.content.orEmpty()
                    ex.sendResponseHeaders(200, 2); ex.responseBody.use { it.write("{}".toByteArray()) }
                }
            }
            // /planner/tasks fails with 500 -> partial failure must NOT abort /goals or /habits
            s.createContext("/api/v1/planner/tasks") { ex ->
                val b = """{"error":{"message":"Simulated tasks outage"}}""".toByteArray()
                ex.sendResponseHeaders(500, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            // /habits returns HTTP 204 No Content on GET cleanly
            s.createContext("/api/v1/habits") { ex ->
                ex.sendResponseHeaders(204, -1); ex.close()
            }
            // /decisions, /questionnaires/submissions, /coach/history missing (404)
            s.createContext("/api/v1/decisions") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
            s.createContext("/api/v1/questionnaires/submissions") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
            s.createContext("/api/v1/coach/history") { ex -> ex.sendResponseHeaders(404, -1); ex.close() }
        }
        authenticateClient(apiA, secureA, port)

        // Seed local goal with same title ("Ship Universal App") already synced previously
        dbA.lifeosDao().upsertRecord(
            RecordEntity(
                id = "local_g_dup",
                collection = "goals",
                dataJson = """{"id":"local_g_dup","title":"Ship Universal App","status":"active"}""",
                createdAt = 1000L,
                updatedAt = 2000L,
                dirty = 1,
                syncedAt = 1500L,
            ),
        )
        storeA.put("goals", "local_g_new", Goal(id = "local_g_new", title = "Brand New Local Goal"))

        val summary = SyncEngine.runSyncCycle(dbA.lifeosDao(), apiA)
        assertTrue(summary.reachable)
        assertTrue(summary.pullSucceeded)
        // Only "Brand New Local Goal" pushed; fingerprint-matched "Ship Universal App" was merged & deduped!
        assertEquals(listOf("Brand New Local Goal"), postedGoalTitles)
        assertEquals(1, storeA.list<Goal>("goals").count { it.title == "Ship Universal App" })
        assertTrue(storeA.list<Goal>("goals").any { it.title == "Brand New Local Goal" })
    }

    // Scenarios 10, 11:
    // 10. IOException network interruption & recovery on retry
    // 11. Simulated app restart across disk-backed Room + SecureStorage + offline queue continuity
    @Test
    fun scenario10_11_networkInterruptionRecoveryAndRestartContinuity(): Unit = runBlocking {
        // 1. Offline / unreachable server -> fails gracefully and preserves dirty state + offline queue
        assertTrue(apiA.configureBaseUrl("http://127.0.0.1:1/api/v1").isSuccess)
        secureA.saveSessionTokens("tok1", "ref1", "restart@lifeos.app")

        val dbFile = File(app.filesDir, "sync-matrix-restart-test.db")
        if (dbFile.exists()) dbFile.delete()
        val diskDb1 = Room.databaseBuilder(app, LifeosDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        val diskStore1 = LifeosStore(diskDb1.lifeosDao())
        diskStore1.put("tasks", "t_restart_1", TaskItem(id = "t_restart_1", title = "Survives Outage & Restart"))
        apiA.enqueueOfflineOperation("POST", "/planner/tasks", """{"id":"q1","title":"Queued Op"}""")

        val failedSummary = SyncEngine.runSyncCycle(diskDb1.lifeosDao(), apiA)
        assertFalse(failedSummary.reachable)
        assertFalse(failedSummary.pullSucceeded)
        assertEquals(1, apiA.pendingQueueSize())
        diskDb1.close()

        // 2. Server comes online + simulated app restart (fresh Room + SecureStorage + ApiClient instances)
        val pushedIds = mutableListOf<String>()
        val flushedPaths = mutableListOf<String>()
        val port = startServer { s ->
            s.createContext("/health") { ex ->
                val b = """{"status":"healthy"}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/planner/tasks") { ex ->
                flushedPaths += ex.requestURI.path
                val b = """{"id":"q1"}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/sync/pull") { ex ->
                val b = """{"records":[]}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
            s.createContext("/api/v1/sync/push") { ex ->
                val obj = json.parseToJsonElement(ex.requestBody.bufferedReader().readText()).jsonObject
                pushedIds += obj["id"]?.jsonPrimitive?.content.orEmpty()
                val b = """{"rev":"r-ok"}""".toByteArray()
                ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
            }
        }

        val secureRestart = SecureStorage(app)
        val apiRestart = LifeosApiClient(app, secureRestart)
        assertTrue(apiRestart.configureBaseUrl("http://127.0.0.1:$port/api/v1").isSuccess)
        val diskDb2 = Room.databaseBuilder(app, LifeosDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val recoveredSummary = SyncEngine.runSyncCycle(diskDb2.lifeosDao(), apiRestart)
            assertTrue(recoveredSummary.reachable)
            assertTrue(recoveredSummary.pullSucceeded)
            assertEquals(1, recoveredSummary.offlineOpsFlushed)
            assertEquals(0, apiRestart.pendingQueueSize())
            assertTrue("t_restart_1" in pushedIds)
            assertTrue("/api/v1/planner/tasks" in flushedPaths)
        } finally {
            diskDb2.close()
            dbFile.delete()
        }
    }
}
