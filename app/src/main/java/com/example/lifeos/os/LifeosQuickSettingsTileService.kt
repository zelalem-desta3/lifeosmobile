package com.example.lifeos.os

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.lifeos.MainActivity
import com.example.lifeos.notifications.ReminderReceiver
import com.example.lifeos.timer.FocusTimerManager

/**
 * Pure Android Quick Settings Tile allowing instant Focus Room launch or timer toggle
 * directly from the system Quick Settings shade (Huawei P40 Lite / Android 8+).
 */
@RequiresApi(Build.VERSION_CODES.N)
class LifeosQuickSettingsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        FocusTimerManager.syncFromDisk(this)
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val action = Runnable {
            FocusTimerManager.syncFromDisk(this)
            val current = FocusTimerManager.state.value
            if (current.isRunning) {
                FocusTimerManager.pause(this)
                updateTileState()
            } else if (current.isPaused) {
                // Safe toggle: open Focus Room directly so user has foreground UI + FGS context
                openFocusRoom()
            } else {
                openFocusRoom()
            }
        }
        if (isLocked) {
            unlockAndRun(action)
        } else {
            action.run()
        }
    }

    private fun openFocusRoom() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderReceiver.EXTRA_NAV_TARGET, "focus_room")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                410,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val st = FocusTimerManager.state.value
        val mins = st.remainingSeconds / 60
        tile.label = "lifeos Focus"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                st.isRunning -> "Running (${mins}m)"
                st.isPaused -> "Paused (${mins}m)"
                else -> "${st.totalMinutes}m Ready"
            }
        }
        tile.state = if (st.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
