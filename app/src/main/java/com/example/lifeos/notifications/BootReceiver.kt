package com.example.lifeos.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.lifeos.timer.FocusTimerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val app = context.applicationContext
                ReminderScheduler.restoreAllAlarms(app)
                FocusTimerManager.syncFromDisk(app)
            }
            pending?.finish()
        }
    }
}
