package com.example.lifeos.domain.diagnostics

import android.content.Context
import com.example.lifeos.data.db.LifeosReliability
import java.io.File

object CrashDiagnosticsRecorder {
    private const val CRASH_FILE = "lifeos_last_crash.txt"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val safeMsg = LifeosReliability.redactSensitive("${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()}")
                val stack = LifeosReliability.redactSensitive(throwable.stackTraceToString().take(900))
                val file = File(app.filesDir, CRASH_FILE)
                file.writeText("${System.currentTimeMillis()}|${thread.name}|$safeMsg\n$stack", Charsets.UTF_8)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrash(context: Context): String? {
        val file = File(context.applicationContext.filesDir, CRASH_FILE)
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8).lines().firstOrNull() }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        runCatching { File(context.applicationContext.filesDir, CRASH_FILE).delete() }
    }
}
