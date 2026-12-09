package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.TailGuardApplication
import com.example.service.OrchestratorState

/**
 * Alternative 1x1 Home Screen Status Widget (`AppWidgetProvider`).
 *
 * Displays the exact same dynamic icon, tint, and status text as [TailGuardAppWidgetProvider],
 * but tapping anywhere opens [MainActivity] directly instead of toggling VPN state.
 */
class TailGuardStatusWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? TailGuardApplication
        val state = app?.container?.controller?.state?.value ?: OrchestratorState()
        val views = buildRemoteViews(context, state)
        for (widgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        fun buildOpenAppPendingIntent(context: Context): PendingIntent {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                502,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun buildRemoteViews(context: Context, state: OrchestratorState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_tailguard_toggle)
            views.setOnClickPendingIntent(R.id.widget_root, buildOpenAppPendingIntent(context))
            TailGuardAppWidgetProvider.applyVisualState(context, views, state)
            return views
        }
    }
}
