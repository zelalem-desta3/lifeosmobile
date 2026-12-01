package com.example.lifeos.os

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.lifeos.MainActivity
import com.example.lifeos.R
import com.example.lifeos.notifications.ReminderReceiver
import com.example.lifeos.timer.FocusTimerManager

/**
 * Lightweight, Google-Services-free Home Screen Widget displaying today's OS Score,
 * Next Priority Mission, and live Focus Timer status.
 * Uses PendingIntent.getActivity only (zero background foreground-service violations).
 */
class LifeosMissionWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val sp = context.applicationContext.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val score = sp.getInt(KEY_SCORE, 0)
        val mission = sp.getString(KEY_MISSION, "Open lifeos to plan today's top mission") ?: "Open lifeos"
        val focusSummary = sp.getString(KEY_FOCUS_STATUS, null) ?: computeTimerLabel(context)

        for (appWidgetId in appWidgetIds) {
            val views = buildRemoteViews(context, score, mission, focusSummary)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        const val WIDGET_PREFS = "lifeos_widget_prefs"
        private const val KEY_SCORE = "os_score"
        private const val KEY_MISSION = "top_mission"
        private const val KEY_FOCUS_STATUS = "focus_status"

        fun syncSnapshot(
            context: Context,
            scorePercent: Int,
            topMissionTitle: String,
            focusStatus: String = computeTimerLabel(context),
        ) {
            val app = context.applicationContext
            app.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_SCORE, scorePercent.coerceIn(0, 100))
                .putString(KEY_MISSION, topMissionTitle.take(80))
                .putString(KEY_FOCUS_STATUS, focusStatus)
                .apply()

            runCatching {
                val mgr = AppWidgetManager.getInstance(app) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(app, LifeosMissionWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(app, scorePercent.coerceIn(0, 100), topMissionTitle, focusStatus)
                    mgr.updateAppWidget(ids, views)
                }
            }
        }

        private fun computeTimerLabel(context: Context): String {
            FocusTimerManager.syncFromDisk(context)
            val st = FocusTimerManager.state.value
            val mins = st.remainingSeconds / 60
            return when {
                st.isRunning -> "Focus running · ${mins}m left"
                st.isPaused -> "Focus paused · ${mins}m left"
                else -> "Focus ready · ${st.totalMinutes}m"
            }
        }

        private fun buildRemoteViews(
            context: Context,
            scorePercent: Int,
            topMissionTitle: String,
            focusSummary: String,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_lifeos_mission)
            views.setTextViewText(R.id.widget_score_badge, "OS $scorePercent%")
            views.setTextViewText(R.id.widget_mission_title, topMissionTitle)
            views.setTextViewText(R.id.widget_focus_status, focusSummary)

            views.setOnClickPendingIntent(
                R.id.widget_root,
                activityIntent(context, "today", 101),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_focus,
                activityIntent(context, "focus_room", 102),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_universe,
                activityIntent(context, "universe", 103),
            )
            return views
        }

        private fun activityIntent(context: Context, target: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ReminderReceiver.EXTRA_NAV_TARGET, target)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
