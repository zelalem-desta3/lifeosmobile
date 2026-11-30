package com.example.lifeos.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.lifeos.MainActivity
import com.example.lifeos.R
import com.example.lifeos.audio.NotificationCategory
import com.example.lifeos.audio.SoundEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notifJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels(this)
        when (intent?.action) {
            ACTION_PAUSE -> FocusTimerManager.pause(this)
            ACTION_RESUME -> FocusTimerManager.startOrResume(this)
            ACTION_FINISH -> {
                FocusTimerManager.finishAndLogNow(this)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                FocusTimerManager.reset(this)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        FocusTimerManager.syncFromDisk(this)
        runCatching { startForeground(NOTIF_ID_ONGOING, buildOngoingNotification()) }

        notifJob?.cancel()
        notifJob = serviceScope.launch {
            while (true) {
                FocusTimerManager.syncFromDisk(this@FocusTimerService)
                val st = FocusTimerManager.state.value
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (!st.isRunning && !st.isPaused) {
                    stopSelf()
                    break
                }
                nm.notify(NOTIF_ID_ONGOING, buildOngoingNotification())
                delay(1000L)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        notifJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildOngoingNotification(): Notification {
        val st = FocusTimerManager.state.value
        val hrs = st.remainingSeconds / 3600
        val mins = (st.remainingSeconds % 3600) / 60
        val secs = st.remainingSeconds % 60
        val formattedTime = if (hrs > 0) {
            "%d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
        val statusLabel = if (st.isRunning) "Focusing" else "Paused"
        val title = st.intention.ifBlank { "Deep Work Session" }

        val openApp = PendingIntent.getActivity(
            this,
            901,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            902,
            Intent(this, FocusTimerService::class.java).setAction(if (st.isRunning) ACTION_PAUSE else ACTION_RESUME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val finishIntent = PendingIntent.getService(
            this,
            903,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_FINISH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.lifeos_icon_1796045136725)
            .setContentTitle("$formattedTime · $statusLabel")
            .setContentText(title)
            .setOngoing(st.isRunning)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp)
            .addAction(0, if (st.isRunning) "Pause" else "Resume", toggleActionIntent)
            .addAction(0, "Finish & Log", finishIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ONGOING = "lifeos_focus_ongoing"
        const val CHANNEL_DONE = "lifeos_focus_done"
        const val NOTIF_ID_ONGOING = 4201
        const val NOTIF_ID_DONE = 4202

        const val ACTION_START_OR_UPDATE = "com.example.lifeos.timer.START"
        const val ACTION_PAUSE = "com.example.lifeos.timer.PAUSE"
        const val ACTION_RESUME = "com.example.lifeos.timer.RESUME"
        const val ACTION_FINISH = "com.example.lifeos.timer.FINISH"
        const val ACTION_STOP = "com.example.lifeos.timer.STOP"

        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ONGOING) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ONGOING,
                        "Active Focus Timer",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply { description = "Live countdown while minimized" },
                )
            }
            if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_DONE,
                        "Focus Timer Alarms",
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply { description = "Sound and completion alerts when a focus sprint finishes" },
                )
            }
        }

        fun postFinishedNotification(context: Context, label: String, minutes: Int) {
            val cfg = SoundEngine.loadPrefs(context).configFor(NotificationCategory.FOCUS_COMPLETE)
            if (!cfg.enabled) return
            ensureChannels(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val openApp = PendingIntent.getActivity(
                context,
                904,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.lifeos_icon_1796045136725)
                .setContentTitle("Focus Sprint Complete! ($minutes min)")
                .setContentText("Logged \"$label\". Celebrate your win or take a short break.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
            nm.notify(NOTIF_ID_DONE, notif)
        }
    }
}
